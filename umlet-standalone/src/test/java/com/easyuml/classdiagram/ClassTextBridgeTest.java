package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import com.easyuml.parser.NodeMermaidParser;
import com.easyuml.parser.model.ClassModel;
import com.easyuml.parser.model.ClassNode;
import com.easyuml.parser.model.ParseResult;

/**
 * 진짜 파서(브리지)가 낸 모델에서 클래스 글로 바꾸는 회귀 테스트(#105).
 * 브리지를 준비하지 않았으면(mermaid-bridge에서 npm ci, npm run build:grammar) 건너뛴다.
 */
public class ClassTextBridgeTest {

	private static NodeMermaidParser parser;

	@BeforeClass
	public static void setUp() {
		Assume.assumeTrue("mermaid-bridge가 준비되지 않아 건너뛴다", bridgeBuilt());
		parser = NodeMermaidParser.fromRepository();
	}

	@AfterClass
	public static void tearDown() {
		if (parser != null) {
			parser.close();
		}
	}

	private static boolean bridgeBuilt() {
		for (String dir : new String[] { "mermaid-bridge", "../mermaid-bridge" }) {
			Path bridge = Paths.get(dir);
			if (Files.isDirectory(bridge.resolve("node_modules")) && Files.isRegularFile(bridge.resolve("dist").resolve("classParser.cjs"))) {
				return true;
			}
		}
		return false;
	}

	private static ClassModel parse(String text) {
		ParseResult r = parser.parse(text);
		assertTrue(String.valueOf(r.getErrors()), r.isOk());
		return r.getClassModel();
	}

	private static ClassNode node(ClassModel model, String name) {
		for (ClassNode node : model.getClasses()) {
			if (node.getName().equals(name)) {
				return node;
			}
		}
		throw new AssertionError("no class " + name);
	}

	/** A1: 브리지 결과의 package 가시성 `~`가 `<`로 바뀌지 않는다. */
	@Test
	public void packageVisibilitySurvivesFromBridge() {
		ClassModel m = parse("classDiagram\nclass A {\n  ~int count\n  ~getCount() int\n  List~int~ items\n}\n");
		String text = ClassTextBuilder.panelText(node(m, "A"), Collections.<String> emptyList());
		assertTrue(text, text.contains("~int count"));
		assertTrue(text, text.contains("~getCount() int"));
		assertTrue(text, text.contains("List<int> items"));
		assertFalse(text, text.contains("<int count"));
	}

	/** A2: `style A fill:#111;`의 끝 `;`가 색 값에 남지 않는다. */
	@Test
	public void styleTrailingSemicolonFromBridge() {
		ClassModel m = parse("classDiagram\nclass A\nstyle A fill:#111;\n");
		List<String> colors = ClassColors.resolve(m.getStyles()).get("A");
		assertEquals(Collections.singletonList("bg=#111111"), colors);
	}
}
