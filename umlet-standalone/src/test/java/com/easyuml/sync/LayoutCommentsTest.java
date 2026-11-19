package com.easyuml.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Map;

import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.easyuml.parser.model.Comment;

public class LayoutCommentsTest {

	@Test
	public void readsCommentsInOrderAndKeepsFirstDuplicate() {
		Map<String, Point> positions = LayoutComments.readComments(Arrays.asList(
				new Comment("%% @layout Animal 120 80", null),
				new Comment("%% @layout Animal 300 200", null),
				new Comment("%%@layout Dog -20 0", null)));

		assertEquals(2, positions.size());
		assertPosition(positions, "Animal", 120, 80);
		assertPosition(positions, "Dog", -20, 0);
	}

	@Test
	public void readsIndentedSourceAndWhitespace() {
		String source = "classDiagram\n"
				+ "\t%%@layout\tAnimal\t-120\t80  \n"
				+ "class Animal";

		assertPosition(LayoutComments.readSource(source), "Animal", -120, 80);
	}

	@Test
	public void ignoresMalformedLinesWithoutHidingLaterValidLine() {
		String source = "classDiagram\n"
				+ "%% @layout gap 40\n"
				+ "%% @layout Animal 1.5 20\n"
				+ "%% @layout Animal 10px 20\n"
				+ "%% @layout Animal 10 20 extra\n"
				+ "%% @layout Animal ten 20\n"
				+ "%% @layout Animal 120 80\n";

		Map<String, Point> positions = LayoutComments.readSource(source);

		assertEquals(1, positions.size());
		assertFalse(positions.containsKey("gap"));
		assertPosition(positions, "Animal", 120, 80);
	}

	@Test
	public void namesAreCaseSensitiveAndAreNotLabels() {
		String source = "classDiagram\n"
				+ "%% @layout Duck 10 20\n"
				+ "%% @layout duck 30 40\n"
				+ "class Duck[\"오리\"]";

		Map<String, Point> positions = LayoutComments.readSource(source);

		assertPosition(positions, "Duck", 10, 20);
		assertPosition(positions, "duck", 30, 40);
		assertFalse(positions.containsKey("오리"));
	}

	@Test
	public void updatesOnlyNumbersOfFirstMatchingLine() {
		String source = "classDiagram\n"
				+ "  %%@layout\tAnimal  120\t80  \n"
				+ "%% @layout Animal 300 200\n"
				+ "class Animal\n";

		String result = LayoutComments.write(source, "Animal", new Point(-10, 50));

		assertEquals("classDiagram\n"
				+ "  %%@layout\tAnimal  -10\t50  \n"
				+ "%% @layout Animal 300 200\n"
				+ "class Animal\n", result);
		assertPosition(LayoutComments.readSource(result), "Animal", -10, 50);
	}

	@Test
	public void insertsAfterLastValidLayoutAndPreservesUnmatchedNames() {
		String source = "classDiagram\n"
				+ "%% @layout Removed 10 20\n"
				+ "%% ordinary comment\n"
				+ "%% @layout Animal 120 80\n"
				+ "%% @layout gap 40\n"
				+ "class Dog\n";

		String result = LayoutComments.write(source, "Dog", new Point(500, 300));

		assertEquals("classDiagram\n"
				+ "%% @layout Removed 10 20\n"
				+ "%% ordinary comment\n"
				+ "%% @layout Animal 120 80\n"
				+ "%% @layout Dog 500 300\n"
				+ "%% @layout gap 40\n"
				+ "class Dog\n", result);
	}

	@Test
	public void insertsAfterClassHeaderWhenNoLayoutExists() {
		String source = "%% introduction\nclassDiagram\n  class Animal";

		assertEquals("%% introduction\nclassDiagram\n"
				+ "%% @layout Animal 120 80\n  class Animal",
				LayoutComments.write(source, "Animal", new Point(120, 80)));
	}

	@Test
	public void insertsAfterClassV2HeaderWhenNoLayoutExists() {
		assertEquals("classDiagram-v2\n%% @layout A 10 20\n  class A\n",
				LayoutComments.write("classDiagram-v2\n  class A\n", "A", new Point(10, 20)));
	}

	@Test
	public void insertsAfterSequenceHeader() {
		String source = "sequenceDiagram\nparticipant A\n";

		assertEquals("sequenceDiagram\n%% @layout A 120 20\nparticipant A\n",
				LayoutComments.write(source, "A", new Point(120, 20)));
	}

	@Test
	public void handlesHeaderWithoutFinalNewline() {
		assertEquals("classDiagram\n%% @layout A 10 20",
				LayoutComments.write("classDiagram", "A", new Point(10, 20)));
	}

	@Test
	public void writeReadRoundTripAndRepeatedWriteAreStable() {
		String source = "classDiagram\n"
				+ "%% @layout Other 30 40\n"
				+ "class A\n";

		String result = LayoutComments.write(source, "A", new Point(-50, 60));

		Map<String, Point> positions = LayoutComments.readSource(result);
		assertPosition(positions, "A", -50, 60);
		assertPosition(positions, "Other", 30, 40);
		assertEquals(result, LayoutComments.write(result, "A", new Point(-50, 60)));
		assertTrue(result.endsWith("\n"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsMissingHeaderWhenInsertionIsRequired() {
		LayoutComments.write("%% ordinary comment", "A", new Point(10, 20));
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsWhitespaceInName() {
		LayoutComments.write("classDiagram", "A B", new Point(10, 20));
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsCrLfInput() {
		LayoutComments.readSource("classDiagram\r\n");
	}

	@Test
	public void ignoresCoordinatesOutsideJavaIntRange() {
		String outOfRange = "%% @layout A 2147483648 0";
		String valid = "%% @layout A 10 20";
		String source = "classDiagram\n" + outOfRange + "\n";
		assertPosition(LayoutComments.readSource(source + valid), "A", 10, 20);
		assertFalse(LayoutComments.readSource(source).containsKey("A"));
		assertPosition(LayoutComments.readComments(Arrays.asList(
				new Comment(outOfRange, null), new Comment(valid, null))), "A", 10, 20);
		assertFalse(LayoutComments.readComments(Arrays.asList(
				new Comment("%% @layout A 0 -2147483649", null))).containsKey("A"));
		assertEquals("classDiagram\n" + valid + "\n" + outOfRange + "\n",
				LayoutComments.write(source, "A", new Point(10, 20)));
	}

	@Test
	public void writeKeepsOutOfRangeLineAndUpdatesLaterValidLine() {
		String source = "classDiagram\n%% @layout A 2147483648 0\n%% @layout A 10 20\n";
		assertEquals("classDiagram\n%% @layout A 2147483648 0\n%% @layout A 30 40\n",
				LayoutComments.write(source, "A", new Point(30, 40)));
	}

	private static void assertPosition(Map<String, Point> positions,
			String name, int x, int y) {
		Point point = positions.get(name);
		assertTrue("위치 없음: " + name, point != null);
		assertEquals(x, point.getX());
		assertEquals(y, point.getY());
	}
}
