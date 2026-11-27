package com.easyuml.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import com.easyuml.parser.NodeMermaidParser;
import com.easyuml.parser.model.ParseResult;

/**
 * #106 B9: 진짜 브리지가 넘긴 주석으로 읽은 `%% @style` 색이 원문을 직접 읽은 결과와 같은지 확인한다.
 * Node나 빌드한 브리지가 없으면 NodeMermaidParserTest처럼 건너뛴다.
 */
public class SequenceStylesBridgeTest {

	private static NodeMermaidParser bridge;

	@BeforeClass
	public static void startBridge() {
		Assume.assumeTrue("Node가 없어 건너뛴다", nodeWorks());
		Path bridgeDir = findBridgeDirectory();
		Assume.assumeTrue("mermaid-bridge 폴더를 찾지 못해 건너뛴다", bridgeDir != null);
		Assume.assumeTrue("npm ci를 하지 않아 건너뛴다", Files.isDirectory(bridgeDir.resolve("node_modules")));
		Assume.assumeTrue("npm run build:grammar를 하지 않아 건너뛴다", Files.isRegularFile(bridgeDir.resolve("dist").resolve("sequenceParser.cjs")));
		bridge = NodeMermaidParser.fromRepository();
	}

	@AfterClass
	public static void stopBridge() {
		if (bridge != null) {
			bridge.close();
		}
	}

	/** 이슈의 테스트: 잘못된 색의 첫 줄이 뒤의 올바른 줄을 가리지 않고, 두 읽기 함수의 결과가 같다. */
	@Test
	public void anInvalidFirstLineDoesNotHideTheValidLine() {
		String source = "sequenceDiagram\n%% @style S fill:notacolor\n%% @style S fill:yellow\nparticipant S\n";
		assertSameColors(source, Collections.singletonMap("S", Collections.singletonMap(SequenceStyles.BG, "yellow")));
	}

	@Test
	public void mixedAndIndentedLinesReadTheSameBothWays() {
		String source = "sequenceDiagram\n  %% @style S fill:notacolor,stroke:#333\n  %% @style S fill:blue\n  %% @style message:0 stroke:nope\n"
				+ "  %% @style message:0 stroke:red\n  participant S\n  S->>S: hi\n";
		Map<String, Map<String, String>> raw = SequenceStyles.readSource(source);
		assertEquals("#333333", raw.get("S").get(SequenceStyles.FG));
		assertEquals("red", raw.get("message:0").get(SequenceStyles.FG));
		assertSameColors(source, raw);
	}

	private static void assertSameColors(String source, Map<String, ? extends Map<String, String>> expected) {
		ParseResult parsed = bridge.parse(source);
		assertTrue(parsed.getErrors().toString(), parsed.isOk());
		Map<String, Map<String, String>> fromComments = SequenceStyles.read(parsed.getSequenceModel().getComments());
		assertEquals(expected, fromComments);
		assertEquals(fromComments, SequenceStyles.readSource(source));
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
