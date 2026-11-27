package com.easyuml.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.easyuml.parser.NodeMermaidParser;
import com.easyuml.parser.model.Comment;
import com.easyuml.parser.model.ParseResult;

/**
 * #106 B10: `sequenceDiagram;participant S`처럼 선언과 문장이 한 줄이어도 색·위치·크기·글자 크기 주석을 적고,
 * 진짜 브리지가 그 주석을 다시 읽는다. Node나 빌드한 브리지가 없으면 NodeMermaidParserTest처럼 건너뛴다.
 */
public class InlineDeclarationBridgeTest {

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

	/** 이슈의 테스트와 `@size`·`@font` */
	@Test
	public void commentsAfterAnInlineDeclarationAreReadBack() {
		for (String source : new String[] { "sequenceDiagram;participant S", "  sequenceDiagram ; participant S;S->>S: hi\n", "sequenceDiagram participant S" }) {
			String styled = SequenceStyles.write(source, Collections.singletonMap("S", Collections.singletonMap(SequenceStyles.BG, "RED"))).getSource();
			String moved = CanvasMoves.writeAll(source, Collections.singletonMap("S", new Point(140, 80)));
			String sized = BoxComments.writeSize(source, "S", 200, 60);
			String font = BoxComments.writeFont(source, "S", 20);
			for (String written : new String[] { styled, moved, sized, font }) {
				assertTrue("선언 줄은 그대로: " + written, written.startsWith(source.replaceAll("\n$", "")));
			}
			assertEquals(source, "red", SequenceStyles.read(comments(styled)).get("S").get(SequenceStyles.BG));
			assertEquals(source, new Point(140, 80), LayoutComments.readComments(comments(moved)).get("S"));
			assertEquals(source, "[200, 60]", java.util.Arrays.toString(BoxComments.readSizes(comments(sized)).get("S")));
			assertEquals(source, Integer.valueOf(20), BoxComments.readFonts(comments(font)).get("S"));
		}
	}

	/** 다른 줄 안의 `sequenceDiagram` 글자는 선언이 아니다: 주석은 진짜 선언 줄 다음에 들어간다. */
	@Test
	public void aNoteThatSaysSequenceDiagramIsNotTheDeclaration() {
		String source = "sequenceDiagram;participant S\nnote over S: sequenceDiagram\n";
		String moved = CanvasMoves.writeAll(source, Collections.singletonMap("S", new Point(140, 80)));
		assertEquals("sequenceDiagram;participant S\n%% @layout S 140 80\nnote over S: sequenceDiagram\n", moved);
		assertEquals(new Point(140, 80), LayoutComments.readComments(comments(moved)).get("S"));
	}

	private static List<Comment> comments(String code) {
		ParseResult parsed = bridge.parse(code);
		assertTrue(code + parsed.getErrors(), parsed.isOk());
		return parsed.getSequenceModel().getComments();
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
