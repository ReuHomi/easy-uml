package com.easyuml.parser;

import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import com.easyuml.parser.model.ParseResult;

/**
 * 코드창용 파서 호출 도우미. 글을 넘기면 작업 스레드에서 해석하고, 가장 최신 글의 결과만 듣는 쪽에 넘긴다.
 * 사용법은 docs/contracts/parser-invocation.md.
 *
 * Contract: docs/contracts/parser-invocation.md
 */
public final class ParseService implements Closeable {

	/** 해석 결과를 받는 쪽. callbackExecutor에서 불린다. */
	public interface Listener {
		void onResult(String text, ParseResult result);
	}

	/** 마지막 submit 뒤 해석을 시작하기까지 기다리는 시간(밀리초). 약속 문서 2절. */
	public static final long DEFAULT_QUIET_MS = 300;

	static final String INTERNAL_ERROR = "파서 내부 오류: ";

	private static final String WARM_UP_TEXT = "classDiagram\n";
	private static final long CLOSE_WAIT_MS = 2000;

	private final MermaidParser parser;
	private final long quietMs;
	private final Executor callbackExecutor;
	private final Listener listener;
	private final ScheduledExecutorService worker;
	private final AtomicLong generation = new AtomicLong();
	private final AtomicBoolean closed = new AtomicBoolean();

	/**
	 * Purpose:  인자를 저장하고 작업 스레드("easyuml-parse", 데몬) 하나를 준비한다. 파서는 부르지 않는다.
	 * Requires: parser != null && callbackExecutor != null && listener != null && quietMs >= 0
	 *           && callbackExecutor는 작업을 한 번에 하나씩 순서대로 실행한다(EDT 등)
	 *           (어기면 IllegalArgumentException)
	 * Effects:  작업 스레드 풀을 만든다.
	 */
	public ParseService(MermaidParser parser, long quietMs, Executor callbackExecutor, Listener listener) {
		if (parser == null || callbackExecutor == null || listener == null) {
			throw new IllegalArgumentException("parser, callbackExecutor, listener는 null이 아니어야 한다");
		}
		if (quietMs < 0) {
			throw new IllegalArgumentException("quietMs는 0 이상이어야 한다: " + quietMs);
		}
		this.parser = parser;
		this.quietMs = quietMs;
		this.callbackExecutor = callbackExecutor;
		this.listener = listener;
		this.worker = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
			@Override
			public Thread newThread(Runnable task) {
				Thread thread = new Thread(task, "easyuml-parse");
				thread.setDaemon(true);
				return thread;
			}
		});
	}

	/**
	 * Purpose:  저장소 안의 브리지(NodeMermaidParser)를 쓰는 서비스를 만든다.
	 * Ensures:  result == new ParseService(NodeMermaidParser.fromRepository(), DEFAULT_QUIET_MS, callbackExecutor, listener)
	 * Effects:  시스템 속성과 파일 시스템을 읽는다(NodeMermaidParser.fromRepository). 보조 프로그램은 띄우지 않는다.
	 * Contract: docs/contracts/parser-invocation.md
	 */
	public static ParseService forRepository(Executor callbackExecutor, Listener listener) {
		return new ParseService(NodeMermaidParser.fromRepository(), DEFAULT_QUIET_MS, callbackExecutor, listener);
	}

	/**
	 * Purpose:  코드창 글을 해석해 달라고 요청한다. 연속 요청은 마지막 것만 해석한다.
	 * Requires: text != null (null이면 NullPointerException). 줄바꿈은 \n만 쓴다
	 * Ensures:  이 호출 뒤 quietMs 동안 새 submit이 없으면, parser.parse(text)를 작업 스레드에서 한 번 부르고
	 *           그 결과를 callbackExecutor를 통해 listener.onResult(text, 결과)로 한 번 넘긴다
	 *           그 사이에 새 submit이 있으면, 이 글은 해석하지 않거나 해석 결과를 버린다(듣는 쪽에 넘기지 않는다)
	 *           듣는 쪽이 받는 결과의 순서는 submit 순서와 같다
	 *           parser.parse는 겹쳐서 불리지 않는다
	 *           close() 뒤에는 아무 일도 하지 않는다
	 * Effects:  작업 스레드에 일을 예약한다. 어느 스레드에서 불러도 된다
	 * Contract: docs/contracts/parser-invocation.md
	 */
	public void submit(final String text) {
		submit(text, listener);
	}

	/**
	 * Requires: text != null && requestListener != null.
	 * Ensures:  이 호출 뒤 quietMs 동안 새 submit이 없고 해석 뒤에도 최신 요청이면,
	 *           callbackExecutor를 통해 requestListener.onResult(text, 결과)만 한 번 부른다. 그 사이에 새 submit이 있으면 requestListener를 부르지 않는다
	 * Effects:  작업 스레드에 일을 예약한다. 어느 스레드에서 불러도 된다
	 * Contract: docs/contracts/parser-invocation.md
	 */
	public void submit(final String text, final Listener requestListener) {
		if (text == null) {
			throw new NullPointerException("text");
		}
		if (requestListener == null) {
			throw new NullPointerException("requestListener");
		}
		final long g = generation.incrementAndGet();
		try {
			worker.schedule(new Runnable() {
				@Override
				public void run() {
					parseIfLatest(g, text, requestListener);
				}
			}, quietMs, TimeUnit.MILLISECONDS);
		} catch (RejectedExecutionException e) {
			// 작업 스레드가 닫혔다. close() 뒤에는 아무 일도 하지 않는다.
		}
	}

	/**
	 * Purpose:  파서를 미리 띄운다. 결과는 버린다.
	 * Ensures:  작업 스레드에서 parser.parse("classDiagram\n")을 한 번 부른다. 결과는 버린다. listener를 부르지 않는다
	 * Effects:  보조 프로그램이 미리 시작된다(NodeMermaidParser일 때). 어느 스레드에서 불러도 되고 바로 돌아온다
	 * Contract: docs/contracts/parser-invocation.md
	 */
	public void warmUp() {
		try {
			worker.execute(new Runnable() {
				@Override
				public void run() {
					try {
						parser.parse(WARM_UP_TEXT);
					} catch (RuntimeException e) {
						// 미리 띄우기 실패는 첫 submit 때 결과로 드러난다.
					}
				}
			});
		} catch (RejectedExecutionException e) {
			// 작업 스레드가 닫혔다. 아무 일도 하지 않는다.
		}
	}

	/**
	 * Purpose:  작업 스레드와 파서를 끝낸다.
	 * Ensures:  이 호출 뒤 listener는 더 불리지 않는다(이미 callbackExecutor에 넘어간 것은 제외). 여러 번 불러도 된다
	 * Effects:  작업 스레드를 끝낸다. parser가 java.io.Closeable이면 닫는다
	 * Contract: docs/contracts/parser-invocation.md
	 */
	@Override
	public void close() {
		if (!closed.compareAndSet(false, true)) {
			return;
		}
		generation.incrementAndGet();
		worker.shutdownNow();
		try {
			worker.awaitTermination(CLOSE_WAIT_MS, TimeUnit.MILLISECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		if (parser instanceof Closeable) {
			try {
				((Closeable) parser).close();
			} catch (IOException e) {
				// 닫기 실패는 앱 종료를 막지 않는다.
			}
		}
	}

	/**
	 * Purpose:  submit이 예약한 일. 세대 g가 최신일 때만 해석하고 넘긴다.
	 * Requires: 작업 스레드에서 불린다
	 * Ensures:  g != 시작 때 세대 ==> 파서와 listener를 부르지 않는다
	 *           g != 해석 뒤 세대 || 닫힘 ==> listener를 부르지 않는다
	 *           그 밖에는 callbackExecutor.execute로 넘기고, 실행 시점에도 g == generation.get() && !closed.get()일 때만 listener를 부른다
	 * Effects:  generation, closed를 읽는다. parser를 부른다
	 */
	private void parseIfLatest(long g, final String text, final Listener requestListener) {
		if (g != generation.get()) {
			return;
		}
		final ParseResult result = safeParse(text);
		if (g != generation.get() || closed.get()) {
			return;
		}
		try {
			callbackExecutor.execute(new Runnable() {
				@Override
				public void run() {
					if (g != generation.get() || closed.get()) {
						return;
					}
					requestListener.onResult(text, result);
				}
			});
		} catch (RejectedExecutionException e) {
			// 받는 쪽 실행기가 닫혔다. 결과를 버린다.
		}
	}

	/**
	 * Purpose:  파서 결함이 작업 스레드로 새지 않게 한다.
	 * Requires: text != null
	 * Ensures:  parser.parse(text)가 값을 돌려주면 result == 그 값
	 *           RuntimeException e가 나면 result == ParseResult.failure("파서 내부 오류: " + e.getMessage())
	 * Effects:  parser를 부른다
	 */
	private ParseResult safeParse(String text) {
		try {
			return parser.parse(text);
		} catch (RuntimeException e) {
			return ParseResult.failure(INTERNAL_ERROR + e.getMessage());
		}
	}
}
