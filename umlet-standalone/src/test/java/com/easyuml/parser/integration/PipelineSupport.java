package com.easyuml.parser.integration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.easyuml.classdiagram.ClassDiagramConverter;
import com.easyuml.classdiagram.ClassLayout;
import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.classdiagram.TextMeasurer;
import com.easyuml.parser.MermaidParser;
import com.easyuml.parser.model.ClassModel;
import com.easyuml.parser.model.Comment;
import com.easyuml.parser.model.ParseResult;

/**
 * 통합 테스트가 같이 쓰는 도우미. 화면 없이 "글 → 파서 → 클래스 변환"을 잇는다.
 * 설명: docs/parser/integration-tests.md
 */
final class PipelineSupport {

	/** 환경 글꼴에 흔들리지 않는 측정기. 글자 하나 8px, 줄 높이 16px. */
	static final TextMeasurer MEASURER = new TextMeasurer() {
		@Override
		public double width(String line) {
			return 8.0 * line.length();
		}

		@Override
		public double lineHeight() {
			return 16.0;
		}
	};

	private PipelineSupport() {}

	/**
	 * Purpose:  진짜 파서(Node 브리지)를 쓸 수 있는지 본다. 하나라도 아니면 false.
	 *           node -v가 종료 코드 0, 브리지 폴더를 찾음, 그 폴더에 node_modules/와 dist/classParser.cjs가 있음.
	 * Ensures:  result == 위 세 조건이 모두 참
	 * Effects:  시스템 속성 easyuml.node, easyuml.bridge.dir, user.dir과 파일 시스템을 읽는다. node -v 프로그램을 한 번 돌린다.
	 */
	static boolean nodeReady() {
		if (!nodeWorks(System.getProperty("easyuml.node", "node"))) {
			return false;
		}
		Path bridgeDir = findBridgeDirectory();
		return bridgeDir != null
				&& Files.isDirectory(bridgeDir.resolve("node_modules"))
				&& Files.isRegularFile(bridgeDir.resolve("dist").resolve("classParser.cjs"));
	}

	/**
	 * Purpose:  sync가 배치 주석 읽기를 내놓기 전까지 쓰는 대역이다. sync의 읽기 함수가 생기면 이 함수를 지우고 그것을 쓴다.
	 * Requires: model != null
	 * Ensures:  result는 model.getComments() 중 "%% @layout <이름> <x> <y>" 형식(공백으로 나뉜 다섯 낱말, x와 y는 정수)인 줄마다
	 *           이름 → Point(x, y). 형식이 다른 줄은 무시한다.
	 *           같은 이름이 여러 번이면 첫 줄이 이긴다(약속 문서 4절). x, y는 캔버스 좌표(확대 100% 기준 px, 상자 왼쪽 위).
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	static Map<String, Point> fixedPositions(ClassModel model) {
		Map<String, Point> result = new LinkedHashMap<String, Point>();
		for (Comment comment : model.getComments()) {
			String[] words = comment.getText().trim().split("\\s+");
			if (words.length != 5 || !"%%".equals(words[0]) || !"@layout".equals(words[1])) {
				continue;
			}
			Integer x = parseInt(words[3]);
			Integer y = parseInt(words[4]);
			if (x == null || y == null || result.containsKey(words[2])) {
				continue;
			}
			result.put(words[2], new Point(x, y));
		}
		return result;
	}

	/**
	 * Purpose:  글을 해석하고 클래스 변환까지 한다.
	 * Requires: parser != null && text != null && previous: 같은 화면의 이전 결과. 처음이면 null
	 * Ensures:  parser.parse(text)가 ok이고 kind가 "class"가 아니면 AssertionError를 던진다(메시지에 errors를 넣는다).
	 *           그렇지 않으면 result == ClassDiagramConverter.convert(model, fixedPositions(model), previous, MEASURER)
	 * Effects:  parser.parse가 하는 일(진짜 파서면 브리지 프로그램과 통신)
	 */
	static ClassLayout draw(MermaidParser parser, String text, ClassLayout previous) {
		ParseResult parsed = parser.parse(text);
		if (!parsed.isOk() || !"class".equals(parsed.getKind())) {
			throw new AssertionError("클래스 글이 아니거나 해석에 실패했다. ok=" + parsed.isOk() + ", kind=" + parsed.getKind()
					+ ", errors=" + parsed.getErrors());
		}
		ClassModel model = parsed.getClassModel();
		return ClassDiagramConverter.convert(model, fixedPositions(model), previous, MEASURER);
	}

	/** 요소의 key를 순서대로. */
	static List<String> keys(ClassLayout layout) {
		List<String> result = new ArrayList<String>();
		for (ElementSpec element : layout.getElements()) {
			result.add(element.getKey());
		}
		return result;
	}

	/** 그 key의 bounds. 없으면 AssertionError. */
	static Rectangle boundsOf(ClassLayout layout, String key) {
		ElementSpec element = layout.find(key);
		if (element == null) {
			throw new AssertionError("key가 없다: " + key + " (있는 key: " + keys(layout) + ")");
		}
		return element.getBounds();
	}

	private static Integer parseInt(String word) {
		if (!word.matches("-?[0-9]+")) {
			return null;
		}
		try {
			return Integer.valueOf(word);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static boolean nodeWorks(String nodeCommand) {
		try {
			Process process = new ProcessBuilder(nodeCommand, "-v").redirectErrorStream(true).start();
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

	/** NodeMermaidParser.fromRepository()와 같은 곳을 본다. locateBridgeDirectory()는 패키지 전용이라 따로 찾는다. 없으면 null. */
	private static Path findBridgeDirectory() {
		String configured = System.getProperty("easyuml.bridge.dir");
		if (configured != null) {
			return Paths.get(configured);
		}
		for (Path dir = Paths.get(System.getProperty("user.dir")).toAbsolutePath(); dir != null; dir = dir.getParent()) {
			Path candidate = dir.resolve("mermaid-bridge");
			if (Files.isRegularFile(candidate.resolve("src").resolve("main.mjs"))) {
				return candidate;
			}
		}
		return null;
	}
}
