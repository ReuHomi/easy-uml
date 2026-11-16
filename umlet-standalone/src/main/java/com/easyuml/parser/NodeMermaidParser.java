package com.easyuml.parser;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import com.easyuml.parser.model.ParseResult;

/**
 * Node 보조 프로그램(mermaid-bridge/src/main.mjs)을 띄워 해석한다. 형식은 docs/parser/bridge-protocol.md.
 * 다른 영역은 MermaidParser 타입으로만 받는다.
 *
 * <p>프로그램은 첫 parse 때 띄우고, 시간 초과나 종료 뒤에는 다음 parse 때 다시 띄운다. 다 쓰면 close()한다.</p>
 *
 * Contract: docs/parser/bridge-protocol.md
 */
public final class NodeMermaidParser implements MermaidParser, Closeable {

	/** 프로그램 시작과 hello 응답까지의 시간 제한(밀리초). */
	public static final long DEFAULT_START_TIMEOUT_MS = 15000;

	/** parse 요청 하나의 시간 제한(밀리초). */
	public static final long DEFAULT_REQUEST_TIMEOUT_MS = 3000;

	static final String START_FAILED = "파서를 시작하지 못했다: ";
	static final String STOPPED = "파서가 멈췄다. 다음 해석 때 다시 시작한다";
	static final String TIMED_OUT = "파서 응답 시간 초과. 다음 해석 때 다시 시작한다";
	static final String BAD_RESPONSE = "파서 응답 형식 오류";
	static final String INTERRUPTED = "파서 호출이 중단되었다";
	static final String BRIDGE_ERROR = "파서 오류: ";

	private static final int SCHEMA = 1;
	private static final long STOP_WAIT_MS = 1000;
	private static final long STDERR_JOIN_MS = 500;

	/** 응답을 기다린 결과 중 응답이 아닌 것. */
	private enum WaitOutcome {
		TIMEOUT, ENDED, BAD_FORMAT
	}

	private final String nodeCommand;
	private final Path bridgeDir;
	private final long startTimeoutMs;
	private final long requestTimeoutMs;

	private long lastId;
	private int starts;
	private Bridge bridge;

	/**
	 * Purpose:  인자를 저장만 한다. 프로그램은 첫 parse 때 띄운다.
	 * Requires: nodeCommand != null && bridgeDir != null && startTimeoutMs > 0 && requestTimeoutMs > 0
	 *           (어기면 IllegalArgumentException)
	 * Effects:  없음
	 */
	public NodeMermaidParser(String nodeCommand, Path bridgeDir, long startTimeoutMs, long requestTimeoutMs) {
		if (nodeCommand == null || bridgeDir == null) {
			throw new IllegalArgumentException("nodeCommand와 bridgeDir은 null이 아니어야 한다");
		}
		if (startTimeoutMs <= 0 || requestTimeoutMs <= 0) {
			throw new IllegalArgumentException("시간 제한은 0보다 커야 한다: " + startTimeoutMs + ", " + requestTimeoutMs);
		}
		this.nodeCommand = nodeCommand;
		this.bridgeDir = bridgeDir;
		this.startTimeoutMs = startTimeoutMs;
		this.requestTimeoutMs = requestTimeoutMs;
	}

	/**
	 * Purpose:  작업 폴더가 모듈 폴더이든 저장소 루트이든 브리지 폴더를 찾는다.
	 * Ensures:  result는 user.dir 또는 그 조상 폴더 아래의 mermaid-bridge 폴더 중
	 *           src/main.mjs 파일이 있는 가장 가까운 것.
	 *           그런 폴더가 없으면 IllegalStateException을 던진다.
	 * Effects:  시스템 속성 user.dir과 파일 시스템을 읽는다.
	 */
	static Path locateBridgeDirectory() {
		Path start = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
		for (Path dir = start; dir != null; dir = dir.getParent()) {
			Path candidate = dir.resolve("mermaid-bridge");
			if (Files.isRegularFile(candidate.resolve("src").resolve("main.mjs"))) {
				return candidate;
			}
		}
		throw new IllegalStateException("mermaid-bridge/src/main.mjs를 찾지 못했다: " + start);
	}

	/**
	 * Purpose:  저장소 안의 브리지를 쓰는 파서를 만든다.
	 * Ensures:  nodeCommand == 시스템 속성 easyuml.node (없으면 "node")
	 *           && bridgeDir == 시스템 속성 easyuml.bridge.dir의 경로 (없으면 locateBridgeDirectory())
	 *           && 시간 제한은 DEFAULT_START_TIMEOUT_MS, DEFAULT_REQUEST_TIMEOUT_MS
	 * Effects:  시스템 속성과 파일 시스템을 읽는다. 프로그램은 띄우지 않는다.
	 */
	public static NodeMermaidParser fromRepository() {
		String node = System.getProperty("easyuml.node", "node");
		String dir = System.getProperty("easyuml.bridge.dir");
		Path bridgeDir = dir != null ? Paths.get(dir) : locateBridgeDirectory();
		return new NodeMermaidParser(node, bridgeDir, DEFAULT_START_TIMEOUT_MS, DEFAULT_REQUEST_TIMEOUT_MS);
	}

	/**
	 * Purpose:  코드창 글 전체를 브리지로 해석한다. 브리지 문제는 예외가 아니라 실패 결과로 돌려준다.
	 * Requires: text != null (null이면 NullPointerException). 줄바꿈은 \n만 쓴다
	 * Ensures:  결과 != null && 예외를 던지지 않는다(null 인자 제외)
	 *           브리지가 응답하면 결과는 응답의 result
	 *           시작 실패, 시간 초과, 프로그램 종료, op error이면 ok == false 결과(ParseResult.failure)
	 * Effects:  필요하면 보조 프로그램을 띄우거나 끝낸다. 표준 입출력으로 한 줄씩 주고받는다
	 * Contract: docs/contracts/model-json.md, docs/parser/bridge-protocol.md
	 */
	@Override
	public synchronized ParseResult parse(String text) {
		if (text == null) {
			throw new NullPointerException("text");
		}
		try {
			if (bridge == null || !bridge.process.isAlive()) {
				stop();
				String reason = start();
				if (reason != null) {
					return ParseResult.failure(START_FAILED + reason);
				}
			}
			long id = ++lastId;
			Bridge current = bridge;
			try {
				current.send(ModelJson.parseRequest(id, text));
			} catch (IOException e) {
				stop();
				return ParseResult.failure(STOPPED);
			}
			Object outcome = awaitResponse(current.lines, id, requestTimeoutMs);
			if (outcome instanceof BridgeResponse) {
				BridgeResponse response = (BridgeResponse) outcome;
				if ("parse".equals(response.getOp())) {
					return response.getResult();
				}
				if ("error".equals(response.getOp())) {
					return ParseResult.failure(BRIDGE_ERROR + response.getMessage());
				}
				stop();
				return ParseResult.failure(BAD_RESPONSE);
			}
			stop();
			if (outcome == WaitOutcome.BAD_FORMAT) {
				return ParseResult.failure(BAD_RESPONSE);
			}
			if (outcome == WaitOutcome.ENDED) {
				return ParseResult.failure(STOPPED);
			}
			return ParseResult.failure(TIMED_OUT);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			stop();
			return ParseResult.failure(INTERRUPTED);
		}
	}

	/**
	 * Purpose:  [정지]를 한다. 여러 번 불러도 된다. close 뒤에 parse를 부르면 다시 띄운다.
	 * Effects:  보조 프로그램을 끝내고 프로그램 필드를 비운다.
	 */
	@Override
	public synchronized void close() {
		stop();
	}

	/** 테스트 전용. 성공한 시작 횟수. */
	synchronized int startCount() {
		return starts;
	}

	/** 테스트 전용. 프로그램을 강제로 끝내고 끝날 때까지 기다린다. 필드는 비우지 않는다. */
	synchronized void killForTest() throws InterruptedException {
		if (bridge != null) {
			bridge.process.destroyForcibly().waitFor();
		}
	}

	/**
	 * Purpose:  [시작]: 프로그램을 띄우고 hello로 schema를 확인한다.
	 * Requires: bridge == null
	 * Ensures:  result == null ==> bridge != null && starts가 1 늘었다
	 *           result != null ==> result는 실패 이유 && bridge == null
	 * Effects:  프로그램을 띄운다. 실패하면 [정지]를 한다. lastId를 1 늘린다.
	 */
	private String start() throws InterruptedException {
		Process process;
		try {
			ProcessBuilder builder = new ProcessBuilder(nodeCommand, bridgeDir.resolve("src").resolve("main.mjs").toString());
			builder.directory(bridgeDir.toFile());
			process = builder.start();
		} catch (IOException e) {
			return "프로그램을 띄우지 못했다 (" + e.getMessage() + ")";
		}
		Bridge started = Bridge.attach(process);
		bridge = started;
		long id = ++lastId;
		Object outcome;
		try {
			started.send(ModelJson.helloRequest(id));
			outcome = awaitResponse(started.lines, id, startTimeoutMs);
		} catch (IOException e) {
			outcome = WaitOutcome.ENDED;
		}
		if (outcome instanceof BridgeResponse && "hello".equals(((BridgeResponse) outcome).getOp())) {
			int schema = ((BridgeResponse) outcome).getSchema();
			if (schema != SCHEMA) {
				stop();
				return "브리지 schema " + schema;
			}
			starts++;
			return null;
		}
		stop();
		String reason;
		if (outcome == WaitOutcome.TIMEOUT) {
			reason = "hello 응답 시간 초과";
		} else if (outcome == WaitOutcome.ENDED) {
			reason = "프로그램이 끝났다";
		} else {
			reason = "hello 응답 형식 오류";
		}
		return reason + started.stderrSuffix();
	}

	/**
	 * Purpose:  [정지]: 표준 입력을 닫고 1초 기다린 뒤, 끝나지 않았으면 강제로 끝낸다.
	 * Ensures:  bridge == null. 예외를 던지지 않는다.
	 * Effects:  프로그램을 끝낸다. 인터럽트 상태는 그대로 둔다.
	 */
	private void stop() {
		Bridge current = bridge;
		bridge = null;
		if (current != null) {
			current.shutdown();
		}
	}

	/**
	 * Purpose:  보낸 id의 응답 줄을 시간 제한 안에서 기다린다. 다른 id의 응답은 버린다.
	 * Requires: lines != null && timeoutMs > 0
	 * Ensures:  result는 id가 같은 BridgeResponse이거나 WaitOutcome
	 *           (TIMEOUT: 시간 초과, ENDED: 출력 끝, BAD_FORMAT: 읽을 수 없는 줄)
	 * Effects:  lines에서 꺼낸다.
	 */
	private static Object awaitResponse(BlockingQueue<Object> lines, long id, long timeoutMs) throws InterruptedException {
		long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs);
		while (true) {
			long left = deadline - System.nanoTime();
			if (left <= 0) {
				return WaitOutcome.TIMEOUT;
			}
			Object item = lines.poll(left, TimeUnit.NANOSECONDS);
			if (item == null) {
				return WaitOutcome.TIMEOUT;
			}
			if (item == Bridge.END) {
				return WaitOutcome.ENDED;
			}
			BridgeResponse response;
			try {
				response = ModelJson.parseResponse((String) item);
			} catch (ModelJsonException e) {
				return WaitOutcome.BAD_FORMAT;
			}
			if (response.getId() != null && response.getId().longValue() == id) {
				return response;
			}
		}
	}

	/** 띄운 프로그램 하나의 상태. 프로그램마다 새로 만든다. */
	private static final class Bridge {

		/** 표준 출력이 끝났음을 알리는 표시. */
		static final Object END = new Object();

		private static final int STDERR_LINES = 20;

		final Process process;
		final BlockingQueue<Object> lines = new LinkedBlockingQueue<Object>();
		private final Writer input;
		private final ArrayDeque<String> stderrTail = new ArrayDeque<String>();
		private Thread stderrReader;

		private Bridge(Process process) {
			this.process = process;
			this.input = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
		}

		static Bridge attach(Process process) {
			final Bridge bridge = new Bridge(process);
			final InputStream out = process.getInputStream();
			final InputStream err = process.getErrorStream();
			Thread outReader = new Thread(new Runnable() {
				@Override
				public void run() {
					bridge.readOutput(out);
				}
			}, "easyuml-bridge-out");
			outReader.setDaemon(true);
			outReader.start();
			Thread errReader = new Thread(new Runnable() {
				@Override
				public void run() {
					bridge.readErrors(err);
				}
			}, "easyuml-bridge-err");
			errReader.setDaemon(true);
			errReader.start();
			bridge.stderrReader = errReader;
			return bridge;
		}

		void send(String line) throws IOException {
			input.write(line);
			input.write('\n');
			input.flush();
		}

		private void readOutput(InputStream out) {
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(out, StandardCharsets.UTF_8))) {
				String line;
				while ((line = reader.readLine()) != null) {
					lines.add(line);
				}
			} catch (IOException e) {
				// 출력을 더 읽을 수 없으면 끝난 것으로 본다.
			} finally {
				lines.add(END);
			}
		}

		private void readErrors(InputStream err) {
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(err, StandardCharsets.UTF_8))) {
				String line;
				while ((line = reader.readLine()) != null) {
					synchronized (stderrTail) {
						if (stderrTail.size() == STDERR_LINES) {
							stderrTail.removeFirst();
						}
						stderrTail.addLast(line);
					}
				}
			} catch (IOException e) {
				// 표준 오류는 로그일 뿐이다. 읽기를 멈춘다.
			}
		}

		/** 실패 이유 뒤에 붙일 표준 오류의 마지막 줄들. 없으면 빈 글. */
		String stderrSuffix() {
			Thread reader = stderrReader;
			if (reader != null) {
				try {
					reader.join(STDERR_JOIN_MS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
			List<String> tail;
			synchronized (stderrTail) {
				tail = new ArrayList<String>(stderrTail);
			}
			return tail.isEmpty() ? "" : " / 표준 오류: " + String.join(" | ", tail);
		}

		void shutdown() {
			try {
				input.close();
			} catch (IOException e) {
				// 이미 닫혔거나 프로그램이 끝났다. 아래에서 끝낸다.
			}
			try {
				if (!process.waitFor(STOP_WAIT_MS, TimeUnit.MILLISECONDS)) {
					process.destroyForcibly();
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				process.destroyForcibly();
			}
		}
	}
}
