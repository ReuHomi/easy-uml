package com.easyuml.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.easyuml.classdiagram.RelationRoute;
import com.easyuml.classdiagram.RelationRoute.Anchor;
import com.easyuml.classdiagram.RelationRoute.Side;
import com.easyuml.parser.NodeMermaidParser;
import com.easyuml.parser.model.Comment;
import com.easyuml.parser.model.ParseResult;

/**
 * #106 B11: U+00A0 등 Unicode 공백으로 들여쓴 주석 줄을 고치면 그 줄 하나만 바뀌고, 진짜 브리지로 다시 읽어도 새 값이다.
 * Java가 원문에서 읽은 값과 브리지가 넘긴 주석에서 읽은 값이 같다. Node나 빌드한 브리지가 없으면 건너뛴다.
 */
public class UnicodeIndentBridgeTest {

	private static final String NBSP = " ";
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

	/** 이슈의 테스트 */
	@Test
	public void anIndentedLayoutLineIsUpdatedOnce() {
		String source = "classDiagram\n" + NBSP + "%% @layout A 10 20\n%% @layout B 100 100\nclass A\nclass B\n";
		assertEquals(LayoutComments.readSource(source), LayoutComments.readComments(classComments(source)));
		String written = CanvasMoves.writeAll(source, Collections.singletonMap("A", new Point(50, 80)));
		Map<String, Point> reopened = LayoutComments.readComments(classComments(written));
		assertEquals(new Point(50, 80), reopened.get("A"));
		assertEquals(1, written.split("@layout A ", -1).length - 1);
		assertEquals(LayoutComments.readSource(written), reopened);
	}

	@Test
	public void anIndentedSizeLineIsUpdatedOnce() {
		for (String space : Arrays.asList(NBSP, "　", " ", "﻿")) {
			String source = "classDiagram\n" + space + "%% @size A 100 50" + space + "\nclass A\n";
			assertEquals(BoxComments.readSizes(source).keySet(), BoxComments.readSizes(classComments(source)).keySet());
			String written = BoxComments.writeSize(source, "A", 200, 60);
			assertEquals(1, written.split("@size A ", -1).length - 1);
			assertEquals("[200, 60]", Arrays.toString(BoxComments.readSizes(classComments(written)).get("A")));
			assertEquals("[200, 60]", Arrays.toString(BoxComments.readSizes(written).get("A")));
		}
	}

	@Test
	public void anIndentedSequenceStyleLineIsUpdatedOnce() {
		String source = "sequenceDiagram\n" + NBSP + "%% @style S fill:red\nparticipant S\n";
		assertEquals(SequenceStyles.readSource(source), SequenceStyles.read(sequenceComments(source)));
		String written = SequenceStyles.write(source, Collections.singletonMap("S", Collections.singletonMap(SequenceStyles.BG, "BLUE"))).getSource();
		assertEquals(1, written.split("@style S ", -1).length - 1);
		assertEquals("blue", SequenceStyles.read(sequenceComments(written)).get("S").get(SequenceStyles.BG));
		assertEquals(SequenceStyles.readSource(written), SequenceStyles.read(sequenceComments(written)));
	}

	@Test
	public void anIndentedRouteLineIsUpdatedOnce() {
		String id = "A B none arrow solid 1";
		String source = "classDiagram\n" + NBSP + "%% @route " + id + " bottom:40 200,200 top:40\nclass A\nclass B\nA --> B\n";
		assertEquals(RouteComments.read(source).keySet(), RouteComments.read(classComments(source)).keySet());
		RelationRoute route = new RelationRoute(new Anchor(Side.RIGHT, 10), Collections.singletonList(new Point(300, 100)), new Anchor(Side.LEFT, 10));
		String written = RouteComments.write(source, id, route);
		assertEquals(1, written.split("@route ", -1).length - 1);
		RelationRoute reopened = RouteComments.read(classComments(written)).get(id);
		assertEquals(Side.RIGHT, reopened.getFrom().getSide());
		assertEquals(Collections.singletonList(new Point(300, 100)), reopened.getBends());
	}

	private static List<Comment> classComments(String code) {
		ParseResult parsed = bridge.parse(code);
		assertTrue(code + parsed.getErrors(), parsed.isOk());
		return parsed.getClassModel().getComments();
	}

	private static List<Comment> sequenceComments(String code) {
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
