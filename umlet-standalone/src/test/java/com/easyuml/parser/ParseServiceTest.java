package com.easyuml.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Assume;
import org.junit.Test;

import com.easyuml.parser.model.ParseResult;

/**
 * ParseService 테스트. 1~8은 가짜 파서로 돌고, 9는 Node 브리지가 있을 때만 돈다.
 */
public class ParseServiceTest {

	private static final long QUIET_MS = 50;
	private static final long WAIT_S = 5;
	private static final long NOT_HAPPEN_MS = 200;

	private static final Executor DIRECT = new Executor() {
		@Override
		public void execute(Runnable command) {
			command.run();
		}
	};

	/** 받은 글을 기록하고, 글마다 다른 실패 결과를 돌려주는 파서. */
	private static final class FakeParser implements MermaidParser, Closeable {
		final List<String> texts = Collections.synchronizedList(new ArrayList<String>());
		final AtomicInteger closeCount = new AtomicInteger();
		final CountDownLatch started;
		final CountDownLatch release;
		private final AtomicInteger calls = new AtomicInteger();

		FakeParser() {
			this(null, null);
		}

		/** started와 release가 null이 아니면, 첫 해석에서 started를 줄이고 release가 풀릴 때까지 멈춘다. */
		FakeParser(CountDownLatch started, CountDownLatch release) {
			this.started = started;
			this.release = release;
		}

		static ParseResult resultFor(String text) {
			return ParseResult.failure("fake:" + text);
		}

		@Override
		public ParseResult parse(String text) {
			texts.add(text);
			if (calls.incrementAndGet() == 1 && started != null && release != null) {
				started.countDown();
				try {
					release.await(WAIT_S, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
			return resultFor(text);
		}

		@Override
		public void close() {
			closeCount.incrementAndGet();
		}

		List<String> snapshot() {
			synchronized (texts) {
				return new ArrayList<String>(texts);
			}
		}
	}

	/** 받은 (글, 결과)를 기록하는 듣는 쪽. */
	private static final class RecordingListener implements ParseService.Listener {
		final List<String> texts = Collections.synchronizedList(new ArrayList<String>());
		final List<ParseResult> results = Collections.synchronizedList(new ArrayList<ParseResult>());
		final CountDownLatch latch;

		RecordingListener(int expected) {
			latch = new CountDownLatch(expected);
		}

		@Override
		public void onResult(String text, ParseResult result) {
			texts.add(text);
			results.add(result);
			latch.countDown();
		}

		void awaitAll(long seconds) throws InterruptedException {
			assertTrue("듣는 쪽이 제한 시간 안에 불리지 않았다", latch.await(seconds, TimeUnit.SECONDS));
		}

		List<String> textSnapshot() {
			synchronized (texts) {
				return new ArrayList<String>(texts);
			}
		}
	}

	@Test
	public void singleSubmitCallsListenerOnce() throws Exception {
		FakeParser parser = new FakeParser();
		RecordingListener listener = new RecordingListener(1);
		ParseService service = new ParseService(parser, QUIET_MS, DIRECT, listener);
		try {
			service.submit("classDiagram\n  class A\n");
			listener.awaitAll(WAIT_S);
			assertEquals(Collections.singletonList("classDiagram\n  class A\n"), listener.textSnapshot());
			assertEquals(FakeParser.resultFor("classDiagram\n  class A\n"), listener.results.get(0));
			assertEquals(1, parser.snapshot().size());
		} finally {
			service.close();
		}
	}

	@Test
	public void requestListenerReceivesItsResult() throws Exception {
		RecordingListener constructorListener = new RecordingListener(1);
		RecordingListener requestListener = new RecordingListener(1);
		try (ParseService service = new ParseService(new FakeParser(), QUIET_MS, DIRECT, constructorListener)) {
			service.submit("a", requestListener);
			requestListener.awaitAll(WAIT_S);
			assertFalse(constructorListener.latch.await(NOT_HAPPEN_MS, TimeUnit.MILLISECONDS));
			assertEquals(Collections.singletonList("a"), requestListener.textSnapshot());
			assertEquals(FakeParser.resultFor("a"), requestListener.results.get(0));
		}
	}

	@Test
	public void newerRequestSupersedesOlderListener() throws Exception {
		RecordingListener constructorListener = new RecordingListener(1);
		RecordingListener older = new RecordingListener(1);
		RecordingListener latest = new RecordingListener(1);
		try (ParseService service = new ParseService(new FakeParser(), ParseService.DEFAULT_QUIET_MS, DIRECT, constructorListener)) {
			service.submit("a", older);
			service.submit("b", latest);
			latest.awaitAll(WAIT_S);
			assertFalse(older.latch.await(NOT_HAPPEN_MS, TimeUnit.MILLISECONDS));
			assertTrue(constructorListener.textSnapshot().isEmpty());
			assertEquals(Collections.singletonList("b"), latest.textSnapshot());
			assertEquals(FakeParser.resultFor("b"), latest.results.get(0));
		}
	}

	@Test
	public void queuedSupersededResultIsDroppedBeforeListenerCall() throws Exception {
		final BlockingQueue<Runnable> callbacks = new LinkedBlockingQueue<Runnable>();
		Executor manualExecutor = new Executor() {
			@Override
			public void execute(Runnable command) {
				callbacks.add(command);
			}
		};
		FakeParser parser = new FakeParser();
		final AtomicInteger oldCalls = new AtomicInteger();
		ParseService.Listener oldListener = new ParseService.Listener() {
			@Override
			public void onResult(String text, ParseResult result) {
				oldCalls.incrementAndGet();
			}
		};
		ParseService.Listener ignoredListener = new ParseService.Listener() {
			@Override
			public void onResult(String text, ParseResult result) {
				// The test only drains the superseded callback.
			}
		};

		try (ParseService service = new ParseService(parser, 0, manualExecutor, ignoredListener)) {
			service.submit("old", oldListener);
			Runnable oldCallback = callbacks.poll(WAIT_S, TimeUnit.SECONDS);
			assertNotNull("old result was not queued", oldCallback);

			service.submit("new", ignoredListener);
			oldCallback.run();

			assertEquals("superseded callback must be suppressed", 0, oldCalls.get());
		}
	}

	@Test
	public void queuedResultDoesNotRunAfterClose() throws Exception {
		final BlockingQueue<Runnable> callbacks = new LinkedBlockingQueue<Runnable>();
		Executor manualExecutor = new Executor() {
			@Override
			public void execute(Runnable command) {
				callbacks.add(command);
			}
		};
		FakeParser parser = new FakeParser();
		final AtomicInteger calls = new AtomicInteger();
		ParseService.Listener listener = new ParseService.Listener() {
			@Override
			public void onResult(String text, ParseResult result) {
				calls.incrementAndGet();
			}
		};

		ParseService service = new ParseService(parser, 0, manualExecutor, listener);
		service.submit("queued", listener);
		Runnable callback = callbacks.poll(WAIT_S, TimeUnit.SECONDS);
		assertNotNull("result was not queued", callback);

		service.close();
		callback.run();
		assertEquals("callback must not run after close", 0, calls.get());
	}

	@Test
	public void oldSubmitStillUsesConstructorListener() throws Exception {
		RecordingListener constructorListener = new RecordingListener(1);
		try (ParseService service = new ParseService(new FakeParser(), QUIET_MS, DIRECT, constructorListener)) {
			service.submit("a");
			constructorListener.awaitAll(WAIT_S);
			assertEquals(Collections.singletonList("a"), constructorListener.textSnapshot());
		}
	}

	@Test(expected = NullPointerException.class)
	public void nullRequestListenerIsRejected() {
		try (ParseService service = new ParseService(new FakeParser(), QUIET_MS, DIRECT, new RecordingListener(1))) {
			service.submit("a", null);
		}
	}

	@Test
	public void rapidSubmitsParseOnlyLatest() throws Exception {
		FakeParser parser = new FakeParser();
		RecordingListener listener = new RecordingListener(1);
		ParseService service = new ParseService(parser, QUIET_MS, DIRECT, listener);
		try {
			for (String text : Arrays.asList("a", "b", "c", "d", "e")) {
				service.submit(text);
			}
			listener.awaitAll(WAIT_S);
			Thread.sleep(NOT_HAPPEN_MS);
			assertEquals(Collections.singletonList("e"), listener.textSnapshot());
			assertEquals(Collections.singletonList("e"), parser.snapshot());
		} finally {
			service.close();
		}
	}

	@Test
	public void newTextDuringParseDropsOldResult() throws Exception {
		CountDownLatch started = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		FakeParser parser = new FakeParser(started, release);
		RecordingListener listener = new RecordingListener(1);
		ParseService service = new ParseService(parser, QUIET_MS, DIRECT, listener);
		try {
			service.submit("old");
			assertTrue("해석이 시작되지 않았다", started.await(WAIT_S, TimeUnit.SECONDS));
			service.submit("new");
			release.countDown();
			listener.awaitAll(WAIT_S);
			assertEquals(Collections.singletonList("new"), listener.textSnapshot());
			assertEquals(FakeParser.resultFor("new"), listener.results.get(0));
			assertEquals(Arrays.asList("old", "new"), parser.snapshot());
		} finally {
			service.close();
		}
	}

	@Test
	public void parserExceptionBecomesFailureAndWorkerSurvives() throws Exception {
		final AtomicInteger calls = new AtomicInteger();
		MermaidParser throwing = new MermaidParser() {
			@Override
			public ParseResult parse(String text) {
				if (calls.incrementAndGet() == 1) {
					throw new IllegalStateException("boom");
				}
				return FakeParser.resultFor(text);
			}
		};
		RecordingListener first = new RecordingListener(1);
		final RecordingListener second = new RecordingListener(1);
		final AtomicInteger round = new AtomicInteger();
		ParseService.Listener router = new ParseService.Listener() {
			@Override
			public void onResult(String text, ParseResult result) {
				(round.getAndIncrement() == 0 ? first : second).onResult(text, result);
			}
		};
		ParseService service = new ParseService(throwing, QUIET_MS, DIRECT, router);
		try {
			service.submit("x");
			first.awaitAll(WAIT_S);
			ParseResult result = first.results.get(0);
			assertFalse(result.isOk());
			assertEquals("파서 내부 오류: boom", result.getErrors().get(0).getMessage());
			service.submit("y");
			second.awaitAll(WAIT_S);
			assertEquals(Collections.singletonList("y"), second.textSnapshot());
			assertEquals(FakeParser.resultFor("y"), second.results.get(0));
		} finally {
			service.close();
		}
	}

	@Test
	public void warmUpParsesWithoutCallingListener() throws Exception {
		final CountDownLatch parsed = new CountDownLatch(1);
		final List<String> texts = Collections.synchronizedList(new ArrayList<String>());
		MermaidParser parser = new MermaidParser() {
			@Override
			public ParseResult parse(String text) {
				texts.add(text);
				parsed.countDown();
				return FakeParser.resultFor(text);
			}
		};
		RecordingListener listener = new RecordingListener(1);
		ParseService service = new ParseService(parser, QUIET_MS, DIRECT, listener);
		try {
			service.warmUp();
			assertTrue("warmUp이 파서를 부르지 않았다", parsed.await(WAIT_S, TimeUnit.SECONDS));
			assertFalse(listener.latch.await(NOT_HAPPEN_MS, TimeUnit.MILLISECONDS));
			assertEquals(Collections.singletonList("classDiagram\n"), new ArrayList<String>(texts));
		} finally {
			service.close();
		}
	}

	@Test
	public void closeStopsWorkAndClosesParserOnce() throws Exception {
		FakeParser parser = new FakeParser();
		RecordingListener listener = new RecordingListener(1);
		ParseService service = new ParseService(parser, QUIET_MS, DIRECT, listener);
		service.close();
		service.submit("after close");
		assertFalse(listener.latch.await(NOT_HAPPEN_MS, TimeUnit.MILLISECONDS));
		assertTrue(parser.snapshot().isEmpty());
		service.close();
		assertEquals(1, parser.closeCount.get());
	}

	@Test
	public void resultGoesThroughCallbackExecutor() throws Exception {
		final AtomicInteger executed = new AtomicInteger();
		Executor counting = new Executor() {
			@Override
			public void execute(Runnable command) {
				executed.incrementAndGet();
				command.run();
			}
		};
		FakeParser parser = new FakeParser();
		RecordingListener listener = new RecordingListener(1);
		ParseService service = new ParseService(parser, QUIET_MS, counting, listener);
		try {
			service.submit("classDiagram\n");
			listener.awaitAll(WAIT_S);
			assertEquals(1, executed.get());
		} finally {
			service.close();
		}
	}

	@Test
	public void invalidArgumentsAreRejected() {
		FakeParser parser = new FakeParser();
		RecordingListener listener = new RecordingListener(1);
		assertIllegalArgument(null, QUIET_MS, DIRECT, listener);
		assertIllegalArgument(parser, QUIET_MS, null, listener);
		assertIllegalArgument(parser, QUIET_MS, DIRECT, null);
		assertIllegalArgument(parser, -1, DIRECT, listener);
		ParseService service = new ParseService(parser, QUIET_MS, DIRECT, listener);
		try {
			service.submit(null);
			fail("submit(null)은 NullPointerException을 던져야 한다");
		} catch (NullPointerException e) {
			// 기대한 예외
		} finally {
			service.close();
		}
	}

	private static void assertIllegalArgument(MermaidParser parser, long quietMs, Executor executor, ParseService.Listener listener) {
		try {
			ParseService service = new ParseService(parser, quietMs, executor, listener);
			service.close();
			fail("IllegalArgumentException을 던져야 한다");
		} catch (IllegalArgumentException e) {
			// 기대한 예외
		}
	}

	@Test
	public void realBridgeParsesExample() throws Exception {
		Assume.assumeTrue("node -v가 종료 코드 0으로 끝나지 않는다. Node가 없어 건너뛴다", nodeWorks());
		Path bridgeDir;
		try {
			bridgeDir = NodeMermaidParser.locateBridgeDirectory();
		} catch (IllegalStateException e) {
			Assume.assumeTrue("브리지 폴더를 찾지 못해 건너뛴다: " + e.getMessage(), false);
			return;
		}
		Assume.assumeTrue("mermaid-bridge/node_modules가 없다. npm ci를 하지 않아 건너뛴다",
				Files.isDirectory(bridgeDir.resolve("node_modules")));
		Assume.assumeTrue("mermaid-bridge/dist/classParser.cjs가 없다. npm run build:grammar를 하지 않아 건너뛴다",
				Files.isRegularFile(bridgeDir.resolve("dist").resolve("classParser.cjs")));

		String[] example = ExampleFiles.load(ExampleFiles.locateDirectory()).get("01-class-basic");
		RecordingListener listener = new RecordingListener(1);
		ParseService service = ParseService.forRepository(DIRECT, listener);
		try {
			service.warmUp();
			service.submit(example[0]);
			listener.awaitAll(30);
			assertEquals(example[0], listener.textSnapshot().get(0));
			assertEquals(ModelJson.parse(example[1]), listener.results.get(0));
		} finally {
			service.close();
		}
	}

	private static boolean nodeWorks() {
		try {
			Process process = new ProcessBuilder("node", "-v").redirectErrorStream(true).start();
			process.getInputStream().close();
			if (!process.waitFor(10, TimeUnit.SECONDS)) {
				process.destroyForcibly();
				return false;
			}
			return process.exitValue() == 0;
		} catch (IOException e) {
			return false;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}
}
