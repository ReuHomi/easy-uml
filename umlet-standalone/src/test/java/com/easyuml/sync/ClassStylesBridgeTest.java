package com.easyuml.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import com.easyuml.parser.NodeMermaidParser;
import com.easyuml.parser.model.ParseResult;

/**
 * #106 A3·A4: 진짜 브리지가 해석한 style 문장 위치로 되쓰고, 결과를 다시 해석해 확인한다.
 * Node나 빌드한 브리지가 없으면 NodeMermaidParserTest처럼 건너뛴다.
 */
public class ClassStylesBridgeTest {

	private static NodeMermaidParser bridge;

	@BeforeClass
	public static void startBridge() {
		Assume.assumeTrue("Node가 없어 건너뛴다", nodeWorks());
		Path bridgeDir = findBridgeDirectory();
		Assume.assumeTrue("mermaid-bridge 폴더를 찾지 못해 건너뛴다", bridgeDir != null);
		Assume.assumeTrue("npm ci를 하지 않아 건너뛴다", Files.isDirectory(bridgeDir.resolve("node_modules")));
		Assume.assumeTrue("npm run build:grammar를 하지 않아 건너뛴다", Files.isRegularFile(bridgeDir.resolve("dist").resolve("classParser.cjs")));
		bridge = NodeMermaidParser.fromRepository();
	}

	@AfterClass
	public static void stopBridge() {
		if (bridge != null) {
			bridge.close();
		}
	}

	/** #106 A3: 한글·예약어 이름의 색은 코드에 쓰지 않아 코드가 해석 가능한 채로 남고, 그 색은 missed다. */
	@Test
	public void aColorForANameTheGrammarCannotTargetLeavesTheCodeParseable() {
		for (String name : Arrays.asList("동물", "Café", "A동물", "class", "style", "namespace", "classDef", "call")) {
			String source = "classDiagram\nclass " + name + "\nclass B\nstyle B fill:red\n";
			CanvasStyles.Result written = write(source, name, "RED");
			assertEquals(name, source, written.getSource());
			assertEquals(name, Collections.singleton(BoxLook.Aspect.BACKGROUND), written.getMissed().get(name));
			assertParses(written.getSource());
		}
	}

	/** #106 A3: 문법이 받는 이름은 지금처럼 새 style 줄로 적고, 다시 해석해도 그 색이다. */
	@Test
	public void aColorForAnAsciiNameIsStillWritten() {
		for (String name : Arrays.asList("A", "A1", "_a", "123", "classes", "styleX", "end", "direction")) {
			String source = "classDiagram\nclass " + name + "\n";
			CanvasStyles.Result written = write(source, name, "RED");
			assertEquals(name, source + "style " + name + " fill:red\n", written.getSource());
			assertNull(name, written.getMissed().get(name));
			assertParses(written.getSource());
		}
	}

	/** #106 A4: 이슈의 테스트와 변형(끝 줄바꿈 있음, 세 줄). */
	@Test
	public void adjacentStyleLinesAtTheEndAreRemoved() {
		String base = "classDiagram\nclass A";
		assertRemoved(base + "\nstyle A fill:red\nstyle A fill:blue", base);
		assertRemoved(base + "\nstyle A fill:red\nstyle A fill:blue\n", base + "\n");
		assertRemoved(base + "\nstyle A fill:red\nstyle A fill:blue\nstyle A fill:green", base);
		assertRemoved(base + "\nstyle A fill:red", base);
		assertRemoved(base + "\nstyle A fill:red\nstyle A stroke:#333,fill:blue", base + "\nstyle A stroke:#333");
	}

	private static void assertRemoved(String source, String expected) {
		ParseResult first = bridge.parse(source);
		assertTrue(first.getErrors().toString(), first.isOk());
		CanvasStyles.Edits edits = new CanvasStyles.Edits();
		edits.color("A", BoxLook.Aspect.BACKGROUND, null);
		CanvasStyles.Result written = CanvasStyles.write(source, first.getClassModel().getStyles(), edits);
		assertEquals(expected, written.getSource());
		assertTrue(written.getMissed().toString(), written.getMissed().isEmpty());
		assertParses(written.getSource());
	}

	private static CanvasStyles.Result write(String source, String name, String umletColor) {
		ParseResult first = bridge.parse(source);
		assertTrue(source + first.getErrors(), first.isOk());
		CanvasStyles.Edits edits = new CanvasStyles.Edits();
		edits.color(name, BoxLook.Aspect.BACKGROUND, umletColor);
		return CanvasStyles.write(source, first.getClassModel().getStyles(), edits);
	}

	private static void assertParses(String code) {
		ParseResult again = bridge.parse(code);
		assertTrue(code + again.getErrors(), again.isOk());
	}

	private static Path findBridgeDirectory() {
		for (Path dir = Paths.get(System.getProperty("user.dir")).toAbsolutePath(); dir != null; dir = dir.getParent()) {
			if (Files.isDirectory(dir.resolve("mermaid-bridge"))) {
				return dir.resolve("mermaid-bridge");
			}
		}
		return null;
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
