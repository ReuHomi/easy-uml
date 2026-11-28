package com.easyuml.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.easyuml.classdiagram.RelationRoute;
import com.easyuml.classdiagram.RelationRoute.Anchor;
import com.easyuml.classdiagram.RelationRoute.Side;

/** #106 B11: 주석 줄 앞뒤의 Unicode 공백(U+00A0 등)을 브리지와 같이 공백으로 보고, 그 줄을 찾아 고친다. */
public class CommentSpaceTest {

	private static final String NBSP = "\u00A0";

	/** node -e로 뽑은 JavaScript `/\s/`의 글자 전체(U+0000~U+FFFF). 브리지 comments.mjs의 기준 */
	@Test
	public void spacesAreExactlyThoseOfJavaScript() {
		Set<Integer> js = new HashSet<Integer>(Arrays.asList(0x9, 0xA, 0xB, 0xC, 0xD, 0x20, 0xA0, 0x1680, 0x2000, 0x2001, 0x2002, 0x2003, 0x2004,
				0x2005, 0x2006, 0x2007, 0x2008, 0x2009, 0x200A, 0x2028, 0x2029, 0x202F, 0x205F, 0x3000, 0xFEFF));
		for (int c = 0; c <= 0xFFFF; c++) {
			assertEquals(Integer.toHexString(c), js.contains(c), CommentSpace.isSpace((char) c));
		}
	}

	@Test
	public void onlyNonAsciiSpacesAtTheEdgesBecomeAsciiSpaces() {
		String plain = "  %% @layout A 10 20\t";
		assertSame("바꿀 것이 없으면 같은 글", plain, CommentSpace.edgesToAscii(plain));
		assertEquals("  %% @layout A 10 20  ", CommentSpace.edgesToAscii(NBSP + "\u3000%% @layout A 10 20\uFEFF" + NBSP));
		assertEquals("가운데 공백은 그대로", " %% @layout A" + NBSP + "10 20", CommentSpace.edgesToAscii(NBSP + "%% @layout A" + NBSP + "10 20"));
		assertEquals("   ", CommentSpace.edgesToAscii(NBSP + " " + NBSP));
		assertEquals("", CommentSpace.edgesToAscii(""));
	}

	/** 이슈 재현: U+00A0으로 들여쓴 A 줄을 숫자만 고치고, 새 줄을 더하지 않는다. */
	@Test
	public void anIndentedLayoutLineIsUpdatedInPlace() {
		String source = "classDiagram\n" + NBSP + "%% @layout A 10 20\n%% @layout B 100 100\nclass A\nclass B\n";
		String written = CanvasMoves.writeAll(source, Collections.singletonMap("A", new Point(50, 80)));
		assertEquals("classDiagram\n" + NBSP + "%% @layout A 50 80\n%% @layout B 100 100\nclass A\nclass B\n", written);
		assertEquals(new Point(50, 80), LayoutComments.readSource(written).get("A"));
		assertEquals(new Point(10, 20), LayoutComments.readSource(source).get("A"));
	}

	@Test
	public void indentedSizeAndFontLinesAreUpdatedAndRemoved() {
		String source = "classDiagram\n" + NBSP + "%% @size A 100 50" + NBSP + "\n\u2003%% @font A 18\nclass A\n";
		assertEquals("[100, 50]", Arrays.toString(BoxComments.readSizes(source).get("A")));
		assertEquals(Integer.valueOf(18), BoxComments.readFonts(source).get("A"));
		assertEquals(source.replace("100 50", "200 60"), BoxComments.writeSize(source, "A", 200, 60));
		assertEquals(source.replace("@font A 18", "@font A 24"), BoxComments.writeFont(source, "A", 24));
		assertEquals("classDiagram\n" + NBSP + "%% @size A 100 50" + NBSP + "\nclass A\n", BoxComments.writeFont(source, "A", null));
		assertEquals("들여쓴 @size 줄도 새 @size 줄의 기준이다", "classDiagram\n" + NBSP + "%% @size A 100 50" + NBSP + "\n%% @size B 80 40\n\u2003%% @font A 18\nclass A\n",
				BoxComments.writeSize(source, "B", 80, 40));
	}

	@Test
	public void anIndentedSequenceStyleLineIsChangedAndRemoved() {
		String source = "sequenceDiagram\n" + NBSP + NBSP + "%% @style S fill:red" + NBSP + "\nparticipant S\n";
		assertEquals(Collections.singletonMap(SequenceStyles.BG, "red"), SequenceStyles.readSource(source).get("S"));
		Map<String, Map<String, String>> blue = Collections.singletonMap("S", Collections.singletonMap(SequenceStyles.BG, "BLUE"));
		assertEquals(source.replace("fill:red", "fill:blue"), SequenceStyles.write(source, blue).getSource());
		Map<String, Map<String, String>> reset = new LinkedHashMap<String, Map<String, String>>();
		reset.put("S", Collections.<String, String> singletonMap(SequenceStyles.BG, null));
		assertEquals("sequenceDiagram\nparticipant S\n", SequenceStyles.write(source, reset).getSource());
	}

	@Test
	public void anIndentedRouteLineIsReplaced() {
		String id = "A B none arrow solid 1";
		String source = "classDiagram\n" + NBSP + "%% @route " + id + " bottom:40 200,200 top:40\nclass A\nclass B\nA --> B\n";
		assertTrue(RouteComments.read(source).containsKey(id));
		RelationRoute route = new RelationRoute(new Anchor(Side.RIGHT, 10), Collections.<Point> emptyList(), new Anchor(Side.LEFT, 10));
		String written = RouteComments.write(source, id, route);
		assertEquals(1, written.split("@route ", -1).length - 1);
		assertTrue(written, written.startsWith("classDiagram\n" + NBSP + "%% @route " + id + " right:10 left:10\n"));
		assertEquals("classDiagram\nclass A\nclass B\nA --> B\n", RouteComments.write(source, id, null));
	}
}
