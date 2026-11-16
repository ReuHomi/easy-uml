package com.easyuml.parser.integration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.easyuml.classdiagram.ClassLayout;
import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.NodeMermaidParser;
import com.easyuml.parser.model.ClassModel;
import com.easyuml.parser.model.ClassNode;
import com.easyuml.parser.model.ParseError;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.parser.model.Relation;
import com.easyuml.sync.LayoutComments;

/**
 * 코드 글 → 진짜 파서(NodeMermaidParser) → 클래스 변환 → 요소 명세가 이어지는지 본다.
 * 영역 하나의 계산 값(상자 크기, 좌표 값, 패널 글 전체)은 기대 값으로 적지 않는다. 영역 사이의 성질만 본다.
 * 설명: docs/parser/integration-tests.md
 */
public class ClassPipelineTest {

	private static final String TEXT_A = "classDiagram\n"
			+ "  class 동물 {\n"
			+ "    +이름 String\n"
			+ "    +먹다(먹이) void\n"
			+ "  }\n"
			+ "  class 개\n"
			+ "  class 고양이\n"
			+ "  동물 <|-- 개\n"
			+ "  동물 <|-- 고양이\n"
			+ "  주인 \"1\" --> \"*\" 동물 : 기른다\n";

	private static final String TEXT_B = TEXT_A
			+ "  class 새\n"
			+ "  동물 <|-- 새\n";

	private static final String TEXT_C = TEXT_A
			+ "  %% @layout 동물 200 80\n";

	private static final String TEXT_E = "classDiagram\n"
			+ "  class 동물\n"
			+ "  동물 <|--\n";

	private static final List<String> ANIMAL_NAMES = Arrays.asList("동물", "개", "고양이", "주인");

	private static NodeMermaidParser parser;

	@BeforeClass
	public static void setUp() {
		Assume.assumeTrue("진짜 파서를 쓸 수 없어 건너뛴다(node가 없거나 mermaid-bridge에서 npm ci, npm run build:grammar를 하지 않았다)",
				PipelineSupport.nodeReady());
		parser = NodeMermaidParser.fromRepository();
	}

	@AfterClass
	public static void tearDown() {
		if (parser != null) {
			parser.close();
		}
	}

	/** 1. 약속 예시 중 진짜 파서 결과가 ok이고 kind가 "class"인 것마다: key 목록이 모델과 짝이 맞는다. */
	@Test
	public void everyClassExampleHasKeysPairedWithModel() {
		Map<String, String[]> examples = ExampleFiles.load(ExampleFiles.locateDirectory());
		int checked = 0;
		for (Map.Entry<String, String[]> entry : examples.entrySet()) {
			String text = entry.getValue()[0];
			ParseResult parsed = parser.parse(text);
			if (!parsed.isOk() || !"class".equals(parsed.getKind())) {
				continue;
			}
			ClassModel model = parsed.getClassModel();
			List<String> expected = new ArrayList<String>();
			for (ClassNode node : model.getClasses()) {
				expected.add("class:" + node.getName());
			}
			for (Relation relation : model.getRelations()) {
				expected.add("relation:" + relation.getIndex());
			}
			assertEquals(entry.getKey(), expected, PipelineSupport.keys(PipelineSupport.draw(parser, text, null)));
			checked++;
		}
		assertTrue("클래스 예시가 6개 이상이어야 한다. 실제: " + checked, checked >= 6);
	}

	/** 2. 예시에 없는 글 A: 해석 결과, key 목록, 패널 글의 멤버, 10의 배수. */
	@Test
	public void textAIsParsedAndDrawn() {
		ParseResult parsed = parser.parse(TEXT_A);
		assertTrue(parsed.toString(), parsed.isOk());
		List<String> names = new ArrayList<String>();
		for (ClassNode node : parsed.getClassModel().getClasses()) {
			names.add(node.getName());
		}
		assertEquals(ANIMAL_NAMES, names);

		ClassLayout layout = PipelineSupport.draw(parser, TEXT_A, null);
		assertEquals(Arrays.asList("class:동물", "class:개", "class:고양이", "class:주인", "relation:0", "relation:1", "relation:2"),
				PipelineSupport.keys(layout));

		String panel = layout.find("class:동물").getPanelAttributes();
		assertTrue(panel, panel.contains("+이름 String"));
		assertTrue(panel, panel.contains("+먹다(먹이) void"));

		for (ElementSpec element : layout.getElements()) {
			Rectangle b = element.getBounds();
			assertEquals(element.toString(), 0, b.getX() % 10);
			assertEquals(element.toString(), 0, b.getY() % 10);
			assertEquals(element.toString(), 0, b.getWidth() % 10);
			assertEquals(element.toString(), 0, b.getHeight() % 10);
		}
	}

	/** 3. 결정성: 같은 글을 두 번 그리면 key 목록과 bounds가 같다. */
	@Test
	public void sameTextGivesSameLayout() {
		ClassLayout first = PipelineSupport.draw(parser, TEXT_A, null);
		ClassLayout second = PipelineSupport.draw(parser, TEXT_A, null);
		assertEquals(PipelineSupport.keys(first), PipelineSupport.keys(second));
		for (String key : PipelineSupport.keys(first)) {
			assertSameBounds(key, PipelineSupport.boundsOf(first, key), PipelineSupport.boundsOf(second, key));
		}
	}

	/** 4. 다시 맞추기(R5): 클래스를 더해도 기존 상자의 위치가 그대로다. */
	@Test
	public void addedClassKeepsExistingPositions() {
		ClassLayout first = PipelineSupport.draw(parser, TEXT_A, null);
		ClassLayout second = PipelineSupport.draw(parser, TEXT_B, first);
		assertNotNull("class:새가 없다: " + PipelineSupport.keys(second), second.find("class:새"));
		for (String name : ANIMAL_NAMES) {
			assertSamePosition("class:" + name, PipelineSupport.boundsOf(first, "class:" + name), PipelineSupport.boundsOf(second, "class:" + name));
		}
	}

	/** 5. 고정 위치: 배치 주석의 위치가 변환까지 전달된다. */
	@Test
	public void layoutCommentReachesConverter() {
		ClassLayout layout = PipelineSupport.draw(parser, TEXT_C, null);
		Rectangle b = PipelineSupport.boundsOf(layout, "class:동물");
		assertEquals(200, b.getX());
		assertEquals(80, b.getY());
	}

	/**
	 * 6. 상자 이동 한 바퀴: 옮긴 위치를 sync의 LayoutComments.write로 글에 되쓰고 다시 그리면
	 * 되쓴 글도 올바른 Mermaid이고, 옮긴 상자만 움직이고, 그 상자에 닿은 선이 따라간다.
	 */
	@Test
	public void movedBoxRoundTripThroughComment() {
		ClassLayout first = PipelineSupport.draw(parser, TEXT_A, null);
		Rectangle dog = PipelineSupport.boundsOf(first, "class:개");
		int newX = dog.getX() + 100;
		int newY = dog.getY() + 50;

		String textD = LayoutComments.write(TEXT_A, "개", new Point(newX, newY));
		ParseResult reparsed = parser.parse(textD);
		assertTrue("되쓴 글을 진짜 파서가 받아들이지 않았다: " + reparsed, reparsed.isOk());
		ClassLayout second = PipelineSupport.draw(parser, textD, first);

		Rectangle movedDog = PipelineSupport.boundsOf(second, "class:개");
		assertEquals(newX, movedDog.getX());
		assertEquals(newY, movedDog.getY());
		for (String name : Arrays.asList("동물", "고양이", "주인")) {
			assertSamePosition("class:" + name, PipelineSupport.boundsOf(first, "class:" + name), PipelineSupport.boundsOf(second, "class:" + name));
		}
		assertNotEquals("개에 닿는 relation:0의 bounds가 그대로다. 선이 상자를 따라가지 않았다",
				describe(PipelineSupport.boundsOf(first, "relation:0")), describe(PipelineSupport.boundsOf(second, "relation:0")));
	}

	/** 7. 색: 코드의 색 문장이 패널 글까지 전달된다. */
	@Test
	public void colorStatementReachesPanelText() {
		Map<String, String[]> examples = ExampleFiles.load(ExampleFiles.locateDirectory());
		ClassLayout styled = PipelineSupport.draw(parser, examples.get("11-class-inline-style")[0], null);
		assertTrue(styled.find("class:Dog").getPanelAttributes(), hasBackgroundLine(styled.find("class:Dog").getPanelAttributes()));
		assertTrue(styled.find("class:Cat").getPanelAttributes(), hasBackgroundLine(styled.find("class:Cat").getPanelAttributes()));

		ClassLayout plain = PipelineSupport.draw(parser, examples.get("01-class-basic")[0], null);
		assertFalse(plain.find("class:Animal").getPanelAttributes(), hasBackgroundLine(plain.find("class:Animal").getPanelAttributes()));
	}

	/** 8. 문법 오류: 오류가 있고, 첫 오류의 위치가 3번째 줄이다(줄은 1부터). */
	@Test
	public void syntaxErrorHasPosition() {
		ParseResult parsed = parser.parse(TEXT_E);
		assertFalse(parsed.toString(), parsed.isOk());
		assertTrue(parsed.toString(), parsed.getErrors().size() >= 1);
		ParseError first = parsed.getErrors().get(0);
		assertNotNull(first.toString(), first.getRange());
		assertEquals(first.toString(), 3, first.getRange().getStart().getLine());
	}

	/** 9. 속도: 클래스 50개(멤버 3개씩)와 관계 49개가 3초 안에 그려진다. */
	@Test
	public void fiftyClassesAreDrawnWithinThreeSeconds() {
		StringBuilder big = new StringBuilder("classDiagram\n");
		for (int i = 0; i < 50; i++) {
			big.append("  class C").append(i).append(" {\n")
					.append("    +a").append(i).append(" int\n")
					.append("    +b").append(i).append(" String\n")
					.append("    +m").append(i).append("() void\n")
					.append("  }\n");
		}
		for (int i = 1; i < 50; i++) {
			big.append("  C").append(i - 1).append(" <|-- C").append(i).append("\n");
		}

		PipelineSupport.draw(parser, TEXT_A, null);

		long start = System.nanoTime();
		ClassLayout layout = PipelineSupport.draw(parser, big.toString(), null);
		long millis = (System.nanoTime() - start) / 1000000L;

		assertEquals(99, layout.getElements().size());
		assertTrue("그리는 데 " + millis + "ms 걸렸다. 3000ms 안이어야 한다", millis < 3000);
	}

	/** 10. 두 번 옮기기: 같은 상자를 두 번 되쓰면 배치 주석 줄은 하나뿐이고, 다시 그린 위치는 마지막 위치다. */
	@Test
	public void movedTwiceKeepsOneCommentAndLastPosition() {
		ClassLayout first = PipelineSupport.draw(parser, TEXT_A, null);
		Point firstMove = new Point(300, 200);
		Point secondMove = new Point(40, 260);

		String text1 = LayoutComments.write(TEXT_A, "개", firstMove);
		String text2 = LayoutComments.write(text1, "개", secondMove);

		int commentLines = 0;
		for (String line : text2.split("\n")) {
			if (line.contains("@layout 개")) {
				commentLines++;
			}
		}
		assertEquals("'@layout 개' 줄이 하나여야 한다. 글:\n" + text2, 1, commentLines);

		Rectangle dog = PipelineSupport.boundsOf(PipelineSupport.draw(parser, text2, first), "class:개");
		assertEquals(secondMove.getX(), dog.getX());
		assertEquals(secondMove.getY(), dog.getY());
	}

	private static boolean hasBackgroundLine(String panel) {
		for (String line : panel.split("\n")) {
			if (line.startsWith("bg=")) {
				return true;
			}
		}
		return false;
	}

	private static void assertSamePosition(String key, Rectangle expected, Rectangle actual) {
		assertEquals(key + " x", expected.getX(), actual.getX());
		assertEquals(key + " y", expected.getY(), actual.getY());
	}

	private static void assertSameBounds(String key, Rectangle expected, Rectangle actual) {
		assertEquals(key, describe(expected), describe(actual));
	}

	private static String describe(Rectangle b) {
		return b.getX() + "," + b.getY() + "," + b.getWidth() + "," + b.getHeight();
	}
}
