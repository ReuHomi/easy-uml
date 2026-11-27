package com.easyuml.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.easyuml.classdiagram.ClassColors;
import com.easyuml.parser.model.SourcePos;
import com.easyuml.parser.model.SourceRange;
import com.easyuml.parser.model.StyleRule;

public class ClassStylesTest {

	@Test
	public void umletColorsBecomeCssColors() {
		assertNull(ClassStyles.toMermaidColor(null));
		assertEquals("red", ClassStyles.toMermaidColor("RED"));
		assertEquals("darkgray", ClassStyles.toMermaidColor("DARK_GRAY"));
		assertEquals("lightgray", ClassStyles.toMermaidColor("light_gray"));
		assertEquals("transparent", ClassStyles.toMermaidColor("TRANSPARENT"));
		assertEquals("#ff99ff", ClassStyles.toMermaidColor("#FF99FF"));
		assertEquals("#f9f", ClassStyles.toMermaidColor(" #F9F "));
	}

	@Test(expected = IllegalArgumentException.class)
	public void valuesThatWouldBreakTheStyleLineAreRejected() {
		ClassStyles.toMermaidColor("rgb(1,2,3)");
	}

	@Test
	public void withPropertyReplacesAddsAndRemovesKeepingOtherItems() {
		assertEquals("style Dog fill:red,stroke:#333", ClassStyles.withProperty("style Dog fill:#f9f,stroke:#333", "fill", "red"));
		assertEquals("style Dog fill:#f9f,stroke-width:4px,stroke:blue", ClassStyles.withProperty("style Dog fill:#f9f,stroke-width:4px", "stroke", "blue"));
		assertEquals("style Dog stroke-width:4px", ClassStyles.withProperty("style Dog fill:#f9f,stroke-width:4px,fill:#000", "fill", null));
		assertEquals("style Dog fill:red", ClassStyles.withProperty("style Dog fill:#f9f,fill:#000", "fill", "red"));
		assertEquals("style Dog", ClassStyles.withProperty("style Dog fill:#f9f", "fill", null));
	}

	@Test
	public void withoutStyleLinesANewLineIsAddedAfterTheLastLine() {
		String source = "classDiagram\n  class Animal\n  class Dog\n";
		ClassStyles.Result result = write(source, "Dog", ClassStyles.FILL, "red");
		assertEquals("classDiagram\n  class Animal\n  class Dog\n  style Dog fill:red\n", result.getSource());
		assertTrue(result.getMissed().isEmpty());
		assertColors(result.getSource(), "Dog", "bg=red");
	}

	@Test
	public void theLastStyleLineOfTheClassIsChangedInPlace() {
		String source = "classDiagram\nclass Dog\nstyle Dog fill:#f9f,stroke:#333,stroke-width:4px\nclass Cat\n";
		ClassStyles.Result result = write(source, "Dog", ClassStyles.FILL, "blue");
		assertEquals("classDiagram\nclass Dog\nstyle Dog fill:blue,stroke:#333,stroke-width:4px\nclass Cat\n", result.getSource());
		assertColors(result.getSource(), "Dog", "bg=blue", "fg=#333333");
	}

	@Test
	public void aLaterClassDefThatWouldHideTheChangeGetsANewStyleLineAfterIt() {
		String source = "classDiagram\n  class Dog\n  style Dog fill:#f9f\n  cssClass \"Dog\" warm\n  classDef warm fill:#fdd\n  class Cat\n";
		assertColors(source, "Dog", "bg=#ffdddd");
		ClassStyles.Result result = write(source, "Dog", ClassStyles.FILL, "red");
		assertEquals("classDiagram\n  class Dog\n  style Dog fill:#f9f\n  cssClass \"Dog\" warm\n  classDef warm fill:#fdd\n  style Dog fill:red\n  class Cat\n",
				result.getSource());
		assertTrue(result.getMissed().isEmpty());
		assertColors(result.getSource(), "Dog", "bg=red");
	}

	@Test
	public void classDefBeforeTheTagDoesNotHideTheStyleLine() {
		// 예시 04: classDef는 그보다 앞에서 표시된 클래스에만 붙으므로 style 줄을 그 자리에서 고친다
		String source = "classDiagram\nstyle Dog fill:#f9f\nclassDef warm fill:#fdd\ncssClass \"Dog,Duck\" warm\n";
		ClassStyles.Result result = write(source, "Dog", ClassStyles.FILL, "green");
		assertEquals("classDiagram\nstyle Dog fill:green\nclassDef warm fill:#fdd\ncssClass \"Dog,Duck\" warm\n", result.getSource());
		assertColors(result.getSource(), "Dog", "bg=green");
	}

	@Test
	public void backToDefaultRemovesThePropertyAndEmptyStyleLines() {
		String source = "classDiagram\nclass Dog\nstyle Dog fill:#f9f\nstyle Dog stroke:#333,fill:#000\nclass Cat";
		ClassStyles.Result result = write(source, "Dog", ClassStyles.FILL, null);
		assertEquals("classDiagram\nclass Dog\nstyle Dog stroke:#333\nclass Cat", result.getSource());
		assertTrue(result.getMissed().isEmpty());
		assertColors(result.getSource(), "Dog", "fg=#333333");

		ClassStyles.Result last = write("classDiagram\nclass Dog\nstyle Dog fill:red", "Dog", ClassStyles.FILL, null);
		assertEquals("마지막 줄을 지우면 앞 줄바꿈도 지운다", "classDiagram\nclass Dog", last.getSource());
	}

	@Test
	public void backToDefaultCannotUndoAClassDefColor() {
		String source = "classDiagram\nclass Dog\ncssClass \"Dog\" warm\nclassDef warm fill:#fdd\n";
		ClassStyles.Result result = write(source, "Dog", ClassStyles.FILL, null);
		assertEquals(source, result.getSource());
		assertEquals(Collections.singleton(ClassStyles.FILL), result.getMissed().get("Dog"));
	}

	@Test
	public void settingAColorAndDroppingTheOtherOneWorkTogether() {
		String source = "classDiagram\nclass Dog\nstyle Dog stroke:#333\nclassDef x fill:#fff\n";
		Map<String, String> props = new LinkedHashMap<String, String>();
		props.put(ClassStyles.FILL, "yellow");
		props.put(ClassStyles.STROKE, null);
		ClassStyles.Result result = ClassStyles.write(source, rules(source), Collections.singletonMap("Dog", props));
		assertColors(result.getSource(), "Dog", "bg=yellow");
		assertTrue(result.getMissed().isEmpty());
	}

	@Test
	public void aDeletedAnchorLineIsReplacedByTheNewStyleLine() {
		// B의 style 줄(마지막 색 문장)이 비어 지워지고, A는 뒤 classDef에 가려 새 줄이 필요하다: 새 줄이 그 자리를 잇는다
		String source = "classDiagram\nclass A\nclass B\nstyle A fill:#111\ncssClass \"A\" w\nclassDef w fill:#fdd\nstyle B fill:#222\n";
		Map<String, Map<String, String>> edits = new LinkedHashMap<String, Map<String, String>>();
		edits.put("A", Collections.singletonMap(ClassStyles.FILL, "red"));
		edits.put("B", Collections.<String, String> singletonMap(ClassStyles.FILL, null));
		ClassStyles.Result result = ClassStyles.write(source, rules(source), edits);
		assertEquals("classDiagram\nclass A\nclass B\nstyle A fill:#111\ncssClass \"A\" w\nclassDef w fill:#fdd\nstyle A fill:red\n", result.getSource());
		assertTrue(result.getMissed().isEmpty());
		assertColors(result.getSource(), "A", "bg=red");
		assertColors(result.getSource(), "B");
	}

	@Test
	public void severalClassesAtOnceKeepOtherClassesAndLines() {
		String source = "classDiagram\n  class A\n  class B\n  class C\n  style A fill:#111\n  style C fill:#333\n";
		Map<String, Map<String, String>> edits = new LinkedHashMap<String, Map<String, String>>();
		edits.put("A", Collections.singletonMap(ClassStyles.FILL, "red"));
		edits.put("B", Collections.singletonMap(ClassStyles.FILL, "blue"));
		ClassStyles.Result result = ClassStyles.write(source, rules(source), edits);
		assertEquals("classDiagram\n  class A\n  class B\n  class C\n  style A fill:red\n  style C fill:#333\n  style B fill:blue\n", result.getSource());
		assertColors(result.getSource(), "A", "bg=red");
		assertColors(result.getSource(), "B", "bg=blue");
		assertColors(result.getSource(), "C", "bg=#333333");
	}

	@Test(expected = IllegalStateException.class)
	public void staleRangesAreRejected() {
		String parsed = "classDiagram\nstyle Dog fill:#f9f\n";
		String typedSince = "classDiagram\n%% x\nstyle Dog fill:#f9f\n";
		ClassStyles.write(typedSince, rules(parsed), Collections.singletonMap("Dog", Collections.singletonMap(ClassStyles.FILL, "red")));
	}

	@Test
	public void cssGrayNamesReadBackAsUmletColors() {
		String source = write("classDiagram\nclass Dog\n", "Dog", ClassStyles.FILL, ClassStyles.toMermaidColor("DARK_GRAY")).getSource();
		assertTrue(source.contains("style Dog fill:darkgray"));
		assertColors(source, "Dog", "bg=dark_gray");
	}

	/** #106 A3: 문법이 style 대상으로 받지 않는 이름(한글 등)은 새 style 줄을 쓰지 않고 missed로 돌려준다. */
	@Test
	public void aNameTheStyleLineCannotTargetIsNotWritten() {
		String source = "classDiagram\nclass 동물\n";
		ClassStyles.Result result = write(source, "동물", ClassStyles.FILL, "red");
		assertEquals(source, result.getSource());
		assertEquals(Collections.singleton(ClassStyles.FILL), result.getMissed().get("동물"));

		String withAnchor = "classDiagram\nclass 동물\nclass B\nstyle B fill:red\n";
		Map<String, Map<String, String>> edits = new LinkedHashMap<String, Map<String, String>>();
		edits.put("동물", Collections.singletonMap(ClassStyles.STROKE, "blue"));
		edits.put("B", Collections.singletonMap(ClassStyles.FILL, "green"));
		result = ClassStyles.write(withAnchor, rules(withAnchor), edits);
		assertEquals("같이 바꾼 영문 클래스는 그대로 적는다", "classDiagram\nclass 동물\nclass B\nstyle B fill:green\n", result.getSource());
		assertEquals(Collections.singleton(ClassStyles.STROKE), result.getMissed().get("동물"));
		assertNull(result.getMissed().get("B"));
	}

	@Test
	public void onlyAsciiWordsThatAreNotKeywordsAreStyleTargets() {
		for (String name : Arrays.asList("A", "Dog", "A1", "_a", "123", "a_b", "classes", "styleX", "end", "direction", "interface", "x")) {
			assertTrue(name, ClassStyles.isStyleTarget(name));
		}
		for (String name : Arrays.asList("동물", "Café", "A동물", "Foo Bar", "A-B", "List~T~", "", "style", "class", "classDef", "classDiagram",
				"namespace", "call", "cssClass", "callback", "link", "click", "note", "href", "_self", "_blank", "_parent", "_top", "o")) {
			assertFalse(name, ClassStyles.isStyleTarget(name));
		}
	}

	/** #106 A4: 파일 끝에 이어진 style 줄들을 함께 지운다. 끝의 두 줄이 같은 줄바꿈을 지우려다 겹치지 않는다. */
	@Test
	public void adjacentStyleLinesAtTheEndAreRemovedTogether() {
		String base = "classDiagram\nclass A";
		ClassStyles.Result two = write(base + "\nstyle A fill:red\nstyle A fill:blue", "A", ClassStyles.FILL, null);
		assertEquals(base, two.getSource());
		assertTrue(two.getMissed().isEmpty());

		ClassStyles.Result newline = write(base + "\nstyle A fill:red\nstyle A fill:blue\n", "A", ClassStyles.FILL, null);
		assertEquals(base + "\n", newline.getSource());
		assertTrue(newline.getMissed().isEmpty());

		ClassStyles.Result three = write(base + "\nstyle A fill:red\nstyle A fill:blue\nstyle A fill:green", "A", ClassStyles.FILL, null);
		assertEquals(base, three.getSource());
		assertTrue(three.getMissed().isEmpty());

		ClassStyles.Result gap = write(base + "\nstyle A fill:red\n\nstyle A fill:blue", "A", ClassStyles.FILL, null);
		assertEquals("빈 줄로 떨어진 줄은 따로 지운다", base + "\n", gap.getSource());

		ClassStyles.Result middle = write(base + "\nstyle A fill:red\nstyle A fill:blue\nclass B", "A", ClassStyles.FILL, null);
		assertEquals("중간의 이어진 줄", base + "\nclass B", middle.getSource());

		String only = "style A fill:red\nstyle A fill:blue";
		assertEquals("원문 전체가 지울 줄이면 빈 글", "", write(only, "A", ClassStyles.FILL, null).getSource());
	}

	@Test
	public void onlyLinesSeparatedByOneNewlineAreJoined() {
		List<int[]> joined = ClassStyles.joinAdjacent(Arrays.asList(new int[] { 20, 30 }, new int[] { 0, 9 }, new int[] { 10, 19 }, new int[] { 32, 40 }));
		assertEquals(2, joined.size());
		assertEquals("[0, 30]", Arrays.toString(joined.get(0)));
		assertEquals("[32, 40]", Arrays.toString(joined.get(1)));
	}

	private static ClassStyles.Result write(String source, String name, String key, String value) {
		return ClassStyles.write(source, rules(source), Collections.singletonMap(name, Collections.singletonMap(key, value)));
	}

	private static void assertColors(String source, String name, String... expected) {
		List<String> lines = ClassColors.resolve(rules(source)).get(name);
		assertEquals(source, Arrays.asList(expected), lines == null ? Collections.<String> emptyList() : lines);
	}

	/** 테스트용 간이 해석: 한 줄에 하나인 style·classDef·cssClass 문장의 StyleRule(offset은 UTF-16, 끝 미포함). */
	static List<StyleRule> rules(String source) {
		List<StyleRule> rules = new ArrayList<StyleRule>();
		int offset = 0;
		int lineNo = 1;
		for (String line : source.split("\n", -1)) {
			String text = line.trim();
			int start = offset + line.indexOf(text.isEmpty() ? "" : text.substring(0, 1));
			SourceRange range = new SourceRange(new SourcePos(lineNo, start - offset, start), new SourcePos(lineNo, start - offset + text.length(), start + text.length()));
			String[] parts = text.split("\\s+");
			if (text.startsWith("style ")) {
				rules.add(new StyleRule("style", Collections.singletonList(parts[1]), text, range));
			}
			else if (text.startsWith("classDef ")) {
				rules.add(new StyleRule("classDef", Collections.singletonList(parts[1]), text, range));
			}
			else if (text.startsWith("cssClass ")) {
				rules.add(new StyleRule("cssClass", Arrays.asList(parts[1].replace("\"", "").split(",")), parts[parts.length - 1], text, range));
			}
			offset += line.length() + 1;
			lineNo++;
		}
		return rules;
	}
}
