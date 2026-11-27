package com.easyuml.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import com.easyuml.parser.model.Comment;
import com.easyuml.sync.BoxLook.Aspect;

/** `%% @style` 줄의 읽기·쓰기·되돌림. docs/contracts/layout-comment.md 9절 */
public class SequenceStylesTest {

	private static final String BASE = "sequenceDiagram\n  participant A as 앱\n  participant S as 서버\n  A->>+S: 요청\n  Note right of S: 메모\n";
	private static final String LINE = "%% @style S fill:#f3dfaf,stroke:#333333";

	private static Map<String, String> colors(String bg, String fg) {
		Map<String, String> result = new LinkedHashMap<String, String>();
		if (bg != null) {
			result.put(SequenceStyles.BG, bg);
		}
		if (fg != null) {
			result.put(SequenceStyles.FG, fg);
		}
		return result;
	}

	private static Map<String, Map<String, String>> edit(String target, String bg, String fg) {
		Map<String, Map<String, String>> result = new LinkedHashMap<String, Map<String, String>>();
		Map<String, String> props = new LinkedHashMap<String, String>();
		if (bg != null) {
			props.put(SequenceStyles.BG, bg);
		}
		if (fg != null) {
			props.put(SequenceStyles.FG, fg);
		}
		result.put(target, props);
		return result;
	}

	private static Map<String, Map<String, String>> editReset(String target, String aspect) {
		Map<String, Map<String, String>> result = new LinkedHashMap<String, Map<String, String>>();
		Map<String, String> props = new LinkedHashMap<String, String>();
		props.put(aspect, null);
		result.put(target, props);
		return result;
	}

	@Test
	public void readingAndWritingTheSameLineGivesTheSameText() {
		String withLine = BASE.replace("sequenceDiagram\n", "sequenceDiagram\n" + LINE + "\n");
		Map<String, Map<String, String>> read = SequenceStyles.readSource(withLine);
		assertEquals(colors("#f3dfaf", "#333333"), read.get("S"));
		assertEquals(withLine, SequenceStyles.write(BASE, read).getSource());
		assertEquals("이미 있는 줄은 그대로", withLine, SequenceStyles.write(withLine, read).getSource());
	}

	@Test
	public void commentsAndSourceReadTheSame() {
		String withLine = BASE.replace("sequenceDiagram\n", "sequenceDiagram\n  " + LINE + "\n");
		List<Comment> comments = new ArrayList<Comment>();
		comments.add(new Comment(("  " + LINE).trim(), null));
		assertEquals(SequenceStyles.readSource(withLine), SequenceStyles.read(comments));
	}

	@Test
	public void colorValuesBecomeUmletColors() {
		String code = BASE + "%% @style A fill:#F9F,stroke:darkgray\n";
		Map<String, String> a = SequenceStyles.readSource(code).get("A");
		assertEquals("3자리 16진은 6자리 소문자", "#ff99ff", a.get(SequenceStyles.BG));
		assertEquals("CSS 회색 이름은 UMLet 이름", "dark_gray", a.get(SequenceStyles.FG));
	}

	@Test
	public void theFirstValidLineOfATargetWinsAndInvalidLinesAreIgnored() {
		String code = BASE + "%% @style S\n%% @style S stroke-width:2px\n%% @style S fill:red\n%% @style S fill:blue\n%% @style\n%% @style S fill:\n";
		assertEquals(Collections.singletonMap("S", colors("red", null)), SequenceStyles.readSource(code));
	}

	/** #106 B9: UMLet이 못 읽는 색의 줄은 이기지 않는다. 뒤의 올바른 줄이 쓰이고, 두 읽기 함수의 결과가 같다. */
	@Test
	public void aLineWithAnInvalidColorDoesNotHideALaterValidLine() {
		String code = "sequenceDiagram\n%% @style S fill:notacolor\n%% @style S fill:yellow\nparticipant S\n";
		Map<String, Map<String, String>> raw = SequenceStyles.readSource(code);
		assertEquals(Collections.singletonMap("S", colors("yellow", null)), raw);
		List<Comment> comments = new ArrayList<Comment>();
		comments.add(new Comment("%% @style S fill:notacolor", null));
		comments.add(new Comment("%% @style S fill:yellow", null));
		assertEquals(raw, SequenceStyles.read(comments));

		String mixed = BASE + "%% @style S fill:notacolor,stroke:red\n%% @style S fill:blue\n";
		assertEquals("한 줄에 섞이면 읽는 값만 쓴다", colors(null, "red"), SequenceStyles.readSource(mixed).get("S"));
		String unknownCss = BASE + "%% @style S fill:purple\n%% @style S fill:#abc\n";
		assertEquals("UMLet에 없는 CSS 이름도 못 읽는 색", colors("#aabbcc", null), SequenceStyles.readSource(unknownCss).get("S"));
		assertFalse(SequenceStyles.readSource(BASE + "%% @style S fill:notacolor,stroke:#fffffffff\n").containsKey("S"));
	}

	@Test
	public void onlyColorsUmletReadsAreValid() {
		for (String value : Arrays.asList("red", "RED", "yellow", "dark_gray", "light_gray", "transparent", "none", "#ff0000", "#abc", "0xff00ff")) {
			assertTrue(value, SequenceStyles.isUmletColor(value));
		}
		for (String value : Arrays.asList("notacolor", "purple", "darkgray", "#gggggg", "#fffffffff", "", " ")) {
			assertFalse(value, SequenceStyles.isUmletColor(value));
		}
		assertFalse(SequenceStyles.isUmletColor(null));
	}

	/** #106 B9: 못 읽는 색의 줄만 있으면 새 줄을 더하고, 올바른 줄이 뒤에 있으면 그 줄을 고친다. 되돌리면 못 읽는 값도 지운다. */
	@Test
	public void writingSkipsLinesWithInvalidColors() {
		String onlyInvalid = BASE + "%% @style S fill:notacolor\n";
		String written = SequenceStyles.write(onlyInvalid, edit("S", "BLUE", null)).getSource();
		assertEquals(colors("blue", null), SequenceStyles.readSource(written).get("S"));

		String both = BASE + "%% @style S fill:notacolor\n%% @style S fill:yellow\n";
		assertEquals(BASE + "%% @style S fill:notacolor\n%% @style S fill:green\n", SequenceStyles.write(both, edit("S", "GREEN", null)).getSource());
		assertEquals("되돌리면 같은 속성의 줄을 모두 지운다", BASE, SequenceStyles.write(both, editReset("S", SequenceStyles.BG)).getSource());
	}

	@Test
	public void aspectsThatDoNotApplyAreIgnored() {
		String code = BASE + "%% @style message:0 fill:red,stroke:blue\n%% @style divider:2 fill:red\n%% @style note:4 fill:red\n";
		Map<String, Map<String, String>> read = SequenceStyles.readSource(code);
		assertEquals("메시지는 선(stroke)만", colors(null, "blue"), read.get("message:0"));
		assertFalse("구분선은 fill만 있으면 유효한 줄이 아니다", read.containsKey("divider:2"));
		assertEquals(colors("red", null), read.get("note:4"));
	}

	@Test
	public void keysAndTargetsMapBothWays() {
		assertEquals("S", SequenceStyles.targetOf("participant:S"));
		assertEquals("lifeline:S", SequenceStyles.targetOf("lifeline:S"));
		assertEquals("note:6", SequenceStyles.targetOf("note:6"));
		assertEquals("message:3", SequenceStyles.targetOf("message:3"));
		assertEquals("activation:1", SequenceStyles.targetOf("activation:1"));
		assertEquals("frame:2", SequenceStyles.targetOf("frame:2"));
		assertEquals("divider:5", SequenceStyles.targetOf("divider:5"));
		assertNull("공백이 있는 이름은 대상이 아니다", SequenceStyles.targetOf("participant:A B"));
		assertNull(SequenceStyles.targetOf("lifeline:A B"));
		assertNull("클래스 요소는 대상이 아니다", SequenceStyles.targetOf("class:Dog"));
		assertNull(SequenceStyles.targetOf("relation:0"));
		assertNull(SequenceStyles.targetOf("participant:"));
		assertNull(SequenceStyles.targetOf(null));
		for (String key : Arrays.asList("participant:S", "lifeline:S", "note:6", "message:3", "activation:1", "frame:2", "divider:5")) {
			assertEquals(key, SequenceStyles.keyOf(SequenceStyles.targetOf(key)));
		}
		assertEquals(Collections.singleton(SequenceStyles.FG), SequenceStyles.aspectsOf("message:3"));
		assertEquals(Collections.singleton(SequenceStyles.FG), SequenceStyles.aspectsOf("divider:5"));
		assertEquals(Arrays.asList(SequenceStyles.BG, SequenceStyles.FG), new ArrayList<String>(SequenceStyles.aspectsOf("note:6")));
		assertEquals(Arrays.asList(SequenceStyles.BG, SequenceStyles.FG), new ArrayList<String>(SequenceStyles.aspectsOf("S")));
	}

	@Test
	public void newLinesGoAfterTheLastStyleThenLayoutSizeFontThenTheDeclaration() {
		String afterDeclaration = SequenceStyles.write(BASE, edit("S", "red", null)).getSource();
		assertEquals(BASE.replace("sequenceDiagram\n", "sequenceDiagram\n%% @style S fill:red\n"), afterDeclaration);

		String layouts = "sequenceDiagram\n%% @layout A 10 20\n%% @size A 100 40\n%% @font A 18\nparticipant A\nparticipant S\n";
		assertEquals("@layout·@size·@font 줄 다음", "sequenceDiagram\n%% @layout A 10 20\n%% @size A 100 40\n%% @font A 18\n%% @style S fill:red\nparticipant A\nparticipant S\n",
				SequenceStyles.write(layouts, edit("S", "red", null)).getSource());

		String styled = afterDeclaration;
		String second = SequenceStyles.write(styled, edit("note:4", "yellow", null)).getSource();
		assertEquals("같은 종류의 마지막 줄 다음", BASE.replace("sequenceDiagram\n", "sequenceDiagram\n%% @style S fill:red\n%% @style note:4 fill:yellow\n"), second);
	}

	@Test
	public void anExistingLineIsChangedInPlaceKeepingIndentAndOtherProperties() {
		String code = "sequenceDiagram\n    %% @style S fill:red,stroke-width:3px\nparticipant S\n";
		String result = SequenceStyles.write(code, edit("S", "#ABCDEF", "blue")).getSource();
		assertEquals("sequenceDiagram\n    %% @style S fill:#abcdef,stroke-width:3px,stroke:blue\nparticipant S\n", result);
		assertEquals(colors("#abcdef", "blue"), SequenceStyles.readSource(result).get("S"));
	}

	@Test
	public void resettingARemovesThePropertyAndTheLineWhenNothingIsLeft() {
		String withLine = BASE.replace("sequenceDiagram\n", "sequenceDiagram\n" + LINE + "\n");
		String noFill = SequenceStyles.write(withLine, editReset("S", SequenceStyles.BG)).getSource();
		assertEquals(BASE.replace("sequenceDiagram\n", "sequenceDiagram\n%% @style S stroke:#333333\n"), noFill);
		assertEquals("속성이 하나도 남지 않으면 줄을 지운다", BASE, SequenceStyles.write(noFill, editReset("S", SequenceStyles.FG)).getSource());
		String keep = "sequenceDiagram\n%% @style S fill:red,stroke-width:2px\n";
		assertEquals("다른 속성이 남으면 줄은 남는다", "sequenceDiagram\n%% @style S stroke-width:2px\n",
				SequenceStyles.write(keep, editReset("S", SequenceStyles.BG)).getSource());
	}

	@Test
	public void resettingRemovesThePropertyFromEveryLineOfTheTarget() {
		String code = "sequenceDiagram\n%% @style S fill:red\n%% @style S fill:blue,stroke:green\n";
		assertEquals("sequenceDiagram\n%% @style S stroke:green\n", SequenceStyles.write(code, editReset("S", SequenceStyles.BG)).getSource());
	}

	@Test
	public void resettingSomethingNeverWrittenChangesNothing() {
		assertEquals(BASE, SequenceStyles.write(BASE, editReset("S", SequenceStyles.BG)).getSource());
		String bare = BASE + "%% @style S\n";
		assertEquals("속성 없는 줄은 건드리지 않는다", bare, SequenceStyles.write(bare, editReset("S", SequenceStyles.BG)).getSource());
	}

	@Test
	public void otherLinesAreNeverTouched() {
		String code = "%% 앞 주석\nsequenceDiagram\n  %% @layout S 10 20\n  %% @style X fill:red\n  S->>A: 안녕 %% 뒤 주석\n%% @style S fill:red\n\n";
		String result = SequenceStyles.write(code, edit("S", "blue", null)).getSource();
		assertEquals(code.replace("%% @style S fill:red", "%% @style S fill:blue"), result);
		assertEquals(code, SequenceStyles.write(code, new LinkedHashMap<String, Map<String, String>>()).getSource());
	}

	@Test
	public void valuesThatCannotBeWrittenAndAspectsThatDoNotApplyAreMissed() {
		Map<String, Map<String, String>> edits = new LinkedHashMap<String, Map<String, String>>();
		edits.put("S", colors("rgb(1,2,3)", "red"));
		edits.put("message:0", colors("red", "blue"));
		SequenceStyles.Result result = SequenceStyles.write(BASE, edits);
		assertEquals(Collections.singleton(SequenceStyles.BG), result.getMissed().get("S"));
		assertEquals(Collections.singleton(SequenceStyles.BG), result.getMissed().get("message:0"));
		Map<String, Map<String, String>> read = SequenceStyles.readSource(result.getSource());
		assertEquals(colors(null, "red"), read.get("S"));
		assertEquals(colors(null, "blue"), read.get("message:0"));
	}

	@Test
	public void umletColorNamesAreWrittenAsCssNamesAndReadBack() {
		String result = SequenceStyles.write(BASE, edit("S", "DARK_GRAY", "RED")).getSource();
		assertTrue(result, result.contains("%% @style S fill:darkgray,stroke:red\n"));
		assertEquals(colors("dark_gray", "red"), SequenceStyles.readSource(result).get("S"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void aNewLineNeedsADeclarationLine() {
		SequenceStyles.write("participant S\n", edit("S", "red", null));
	}

	@Test(expected = IllegalArgumentException.class)
	public void targetsWithSpacesAreRejected() {
		SequenceStyles.write(BASE, edit("A B", "red", null));
	}

	@Test(expected = IllegalArgumentException.class)
	public void sourceMustUseLf() {
		SequenceStyles.write("sequenceDiagram\r\n", edit("S", "red", null));
	}

	@Test
	public void changesKeepOnlyWhatDiffersForKnownTargets() {
		Map<String, Map<String, String>> before = new LinkedHashMap<String, Map<String, String>>();
		before.put("S", colors("red", "blue"));
		before.put("note:4", colors("#ffffff", null));
		before.put("message:0", colors(null, null));
		Map<String, Map<String, String>> after = new LinkedHashMap<String, Map<String, String>>();
		after.put("S", colors("red", null));
		after.put("note:4", colors("#ffffff", "green"));
		after.put("message:0", colors(null, null));
		after.put("lifeline:S", colors("#e0e0e0", null));
		Map<String, Map<String, String>> changes = SequenceStyles.changes(before, after);
		assertEquals(2, changes.size());
		Map<String, String> reset = new LinkedHashMap<String, String>();
		reset.put(SequenceStyles.FG, null);
		assertEquals("지운 속성은 null 값", reset, changes.get("S"));
		assertEquals(colors(null, "green"), changes.get("note:4"));
		assertFalse("before에 없는 대상은 제외", changes.containsKey("lifeline:S"));
	}

	@Test
	public void canvasEditsForASequenceGoIntoStyleCommentsAndSizesAndFontsStillWork() {
		Map<String, BoxLook> before = new LinkedHashMap<String, BoxLook>();
		before.put("S", new BoxLook(80, 30, null, null, null));
		Map<String, BoxLook> after = new LinkedHashMap<String, BoxLook>();
		after.put("S", new BoxLook(120, 30, null, null, "18"));
		Map<String, Map<String, String>> colorsBefore = new LinkedHashMap<String, Map<String, String>>();
		colorsBefore.put("S", colors(null, null));
		colorsBefore.put("note:4", colors("#ffffff", null));
		Map<String, Map<String, String>> colorsAfter = new LinkedHashMap<String, Map<String, String>>();
		colorsAfter.put("S", colors("#f3dfaf", null));
		colorsAfter.put("note:4", colors("#ffffff", "red"));

		CanvasStyles.Edits edits = CanvasStyles.sequenceChanges(before, after, colorsBefore, colorsAfter);
		CanvasStyles.Result result = CanvasStyles.write(BASE, Collections.<com.easyuml.parser.model.StyleRule> emptyList(), edits);

		assertTrue(result.getMissed().isEmpty());
		Map<String, Map<String, String>> read = SequenceStyles.readSource(result.getSource());
		assertEquals(colors("#f3dfaf", null), read.get("S"));
		assertEquals(colors(null, "red"), read.get("note:4"));
		assertEquals(120, BoxComments.readSizes(result.getSource()).get("S")[0]);
		assertEquals(Integer.valueOf(18), BoxComments.readFonts(result.getSource()).get("S"));
		assertFalse("클래스 style 문장은 쓰지 않는다", result.getSource().contains("\nstyle "));
	}

	@Test
	public void colorsThatCannotBeWrittenStayOutOfTheSyncedColors() {
		Map<String, Map<String, String>> before = new LinkedHashMap<String, Map<String, String>>();
		before.put("S", colors("red", null));
		Map<String, Map<String, String>> after = new LinkedHashMap<String, Map<String, String>>();
		after.put("S", colors("rgb(1,2,3)", "blue"));
		Map<String, Set<Aspect>> missed = new LinkedHashMap<String, Set<Aspect>>();
		missed.put("S", EnumSet.of(Aspect.BACKGROUND));
		Map<String, Map<String, String>> synced = CanvasStyles.syncedColors(before, after, missed);
		assertEquals("못 적은 bg는 이전 값, 적은 fg는 새 값", colors("red", "blue"), synced.get("S"));
		missed.put("S", EnumSet.of(Aspect.FOREGROUND));
		assertEquals("이전에 없던 fg를 못 적으면 없는 채로", colors("rgb(1,2,3)", null), CanvasStyles.syncedColors(before, after, missed).get("S"));
	}
}
