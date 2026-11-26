package com.easyuml.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import com.easyuml.parser.model.ClassNode;
import com.easyuml.parser.model.ParseResult;

/**
 * 진짜 브리지(Node)를 띄우는 통합 테스트. Node나 빌드한 브리지가 없으면 건너뛴다.
 */
public class NodeMermaidParserTest {

	/** hello에만 답하고 parse에는 답하지 않는 가짜 브리지. */
	private static final String SILENT_BRIDGE = "import { createInterface } from 'node:readline';\n"
			+ "const rl = createInterface({ input: process.stdin });\n"
			+ "rl.on('line', (line) => {\n"
			+ "  const req = JSON.parse(line);\n"
			+ "  if (req.op === 'hello') {\n"
			+ "    process.stdout.write(JSON.stringify({ id: req.id, op: 'hello', bridge: 'fake', mermaid: 'fake', schema: 1 }) + '\\n');\n"
			+ "  }\n"
			+ "});\n";

	private static NodeMermaidParser parser;

	@BeforeClass
	public static void setUp() throws Exception {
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
		parser = NodeMermaidParser.fromRepository();
	}

	@AfterClass
	public static void tearDown() {
		if (parser != null) {
			parser.close();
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

	@Test
	public void everyExampleEqualsFakeResult() {
		NodeMermaidParser own = NodeMermaidParser.fromRepository();
		try {
			Map<String, String[]> examples = ExampleFiles.load(ExampleFiles.locateDirectory());
			for (Map.Entry<String, String[]> entry : examples.entrySet()) {
				assertEquals(entry.getKey(), ModelJson.parse(entry.getValue()[1]), own.parse(entry.getValue()[0]));
			}
			assertEquals(1, own.startCount());
		} finally {
			own.close();
		}
	}

	@Test
	public void textOutsideExamplesIsParsed() {
		ParseResult result = parser.parse("classDiagram\n  class 고양이 {\n    +울기() void\n  }\n");
		assertTrue(result.toString(), result.isOk());
		List<String> names = new ArrayList<String>();
		for (ClassNode node : result.getClassModel().getClasses()) {
			names.add(node.getName());
		}
		assertEquals(Collections.singletonList("고양이"), names);
		assertEquals(1, result.getClassModel().getClasses().get(0).getMembers().size());
	}

	@Test
	public void centralConnectionWithoutToIsAcceptedByModelJson() {
		assertTrue(parser.parse("sequenceDiagram\nAlice->>()John: hi\n").isOk());
	}

	@Test
	public void syntaxErrorGivesErrors() {
		ParseResult result = parser.parse("classDiagram\n  A <|-- \n");
		assertFalse(result.isOk());
		assertTrue(result.getErrors().size() >= 1);
	}

	@Test
	public void killedBridgeIsRestarted() throws Exception {
		NodeMermaidParser own = NodeMermaidParser.fromRepository();
		try {
			assertTrue(own.parse("classDiagram\n  class A\n").isOk());
			own.killForTest();
			ParseResult result = own.parse("classDiagram\n  class B\n");
			assertTrue(result.toString(), result.isOk());
			assertEquals(2, own.startCount());
		} finally {
			own.close();
		}
	}

	@Test
	public void silentBridgeTimesOutAndRestarts() throws Exception {
		Path fakeDir = Files.createTempDirectory("easyuml-fake-bridge");
		NodeMermaidParser own = new NodeMermaidParser("node", fakeDir, NodeMermaidParser.DEFAULT_START_TIMEOUT_MS, 300);
		try {
			Path src = Files.createDirectories(fakeDir.resolve("src"));
			Files.write(src.resolve("main.mjs"), SILENT_BRIDGE.getBytes(StandardCharsets.UTF_8));
			ParseResult first = own.parse("classDiagram\n");
			assertFalse(first.isOk());
			String firstMessage = first.getErrors().get(0).getMessage();
			assertTrue(firstMessage, firstMessage.startsWith("파서 응답 시간 초과"));
			ParseResult second = own.parse("classDiagram\n");
			assertFalse(second.isOk());
			assertEquals(firstMessage, second.getErrors().get(0).getMessage());
			assertEquals(2, own.startCount());
		} finally {
			own.close();
			deleteTree(fakeDir.toFile());
		}
	}

	private static void deleteTree(File file) throws IOException {
		File[] children = file.listFiles();
		if (children != null) {
			for (File child : children) {
				deleteTree(child);
			}
		}
		Files.deleteIfExists(file.toPath());
	}
}
