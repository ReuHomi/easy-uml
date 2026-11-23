package com.easyuml.sync;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Map;

import org.junit.Test;

import com.easyuml.parser.model.Comment;

public class BoxCommentsTest {

	@Test
	public void readsSizesAndFontsAndKeepsTheFirstValidLine() {
		Map<String, int[]> sizes = BoxComments.readSizes(Arrays.asList(
				new Comment("%% @size Animal 200 120", null),
				new Comment("%% @size Animal 300 300", null),
				new Comment("%%@size\tDog\t90\t40  ", null)));
		assertEquals(2, sizes.size());
		assertArrayEquals(new int[] { 200, 120 }, sizes.get("Animal"));
		assertArrayEquals(new int[] { 90, 40 }, sizes.get("Dog"));

		Map<String, Integer> fonts = BoxComments.readFonts(Arrays.asList(
				new Comment("%% @font Animal 18", null),
				new Comment("%% @font Animal 24", null)));
		assertEquals(Integer.valueOf(18), fonts.get("Animal"));
	}

	@Test
	public void malformedLinesAreOrdinaryComments() {
		String source = "classDiagram\n"
				+ "%% @size Animal 0 40\n"
				+ "%% @size Animal -10 40\n"
				+ "%% @size Animal 10.5 40\n"
				+ "%% @size Animal 10 40 extra\n"
				+ "%% @size Animal 99999999999 40\n"
				+ "%% @size Animal 120 80\n"
				+ "%% @font Dog 0\n"
				+ "%% @font Dog 12px\n"
				+ "%% @font Dog 16\n"
				+ "%% @layout Animal 10 20\n";
		assertArrayEquals(new int[] { 120, 80 }, BoxComments.readSizes(source).get("Animal"));
		assertEquals(1, BoxComments.readSizes(source).size());
		assertEquals(Integer.valueOf(16), BoxComments.readFonts(source).get("Dog"));
		assertEquals(1, BoxComments.readFonts(source).size());
		assertEquals("@size 줄은 배치 주석이 아니다", 1, LayoutComments.readSource(source).size());
	}

	@Test
	public void writeSizeChangesOnlyTheNumbersOfTheFirstValidLine() {
		String source = "classDiagram\n"
				+ "  %% @size Animal 0 40\n"
				+ "  %%  @size   Animal\t200  120   \n"
				+ "%% @size Animal 1 1\n"
				+ "class Animal";
		String written = BoxComments.writeSize(source, "Animal", 240, 160);
		assertEquals("classDiagram\n"
				+ "  %% @size Animal 0 40\n"
				+ "  %%  @size   Animal\t240  160   \n"
				+ "%% @size Animal 1 1\n"
				+ "class Animal", written);
		assertArrayEquals(new int[] { 240, 160 }, BoxComments.readSizes(written).get("Animal"));
	}

	@Test
	public void newLinesGoAfterTheSameKindThenAfterOtherBoxCommentsThenAfterTheHeader() {
		assertEquals("classDiagram\n%% @size A 100 50\nclass A",
				BoxComments.writeSize("classDiagram\nclass A", "A", 100, 50));
		assertEquals("classDiagram\n%% @layout A 0 0\n%% @size A 100 50\nclass A",
				BoxComments.writeSize("classDiagram\n%% @layout A 0 0\nclass A", "A", 100, 50));
		assertEquals("classDiagram\n%% @size A 100 50\n%% @size B 80 30\n%% @layout A 0 0\nclass A",
				BoxComments.writeSize("classDiagram\n%% @size A 100 50\n%% @layout A 0 0\nclass A", "B", 80, 30));
		assertEquals("classDiagram\n%% @size A 100 50\n%% @font A 18\nclass A",
				BoxComments.writeFont("classDiagram\n%% @size A 100 50\nclass A", "A", 18));
		assertEquals("sequenceDiagram\n%% @font Alice 20\nAlice->>Bob: hi",
				BoxComments.writeFont("sequenceDiagram\nAlice->>Bob: hi", "Alice", 20));
	}

	@Test(expected = IllegalArgumentException.class)
	public void addingWithoutAnyAnchorIsRejected() {
		BoxComments.writeSize("class A", "A", 100, 50);
	}

	@Test(expected = IllegalArgumentException.class)
	public void zeroSizeIsRejected() {
		BoxComments.writeSize("classDiagram", "A", 0, 50);
	}

	@Test(expected = IllegalArgumentException.class)
	public void namesWithSpacesAreRejected() {
		BoxComments.writeFont("classDiagram", "A B", 16);
	}

	@Test
	public void writeFontUpdatesAndNullRemovesEveryValidLineOfThatNameOnly() {
		String source = "classDiagram\n%% @font A 16\n%% @font B 12\n%% @font A 20\n%% @font A x\nclass A";
		String updated = BoxComments.writeFont(source, "A", 24);
		assertEquals("classDiagram\n%% @font A 24\n%% @font B 12\n%% @font A 20\n%% @font A x\nclass A", updated);

		String removed = BoxComments.writeFont(source, "A", null);
		assertEquals("classDiagram\n%% @font B 12\n%% @font A x\nclass A", removed);
		assertFalse(BoxComments.readFonts(removed).containsKey("A"));
		assertEquals(Integer.valueOf(12), BoxComments.readFonts(removed).get("B"));
		assertEquals("없는 이름을 지우면 그대로", source, BoxComments.writeFont(source, "C", null));
	}

	@Test
	public void writtenValuesReadBackAndRepeatedWritesAreStable() {
		String source = "classDiagram\nclass A\nclass B\n";
		String once = BoxComments.writeFont(BoxComments.writeSize(source, "A", 200, 100), "B", 18);
		String twice = BoxComments.writeFont(BoxComments.writeSize(once, "A", 200, 100), "B", 18);
		assertEquals(once, twice);
		assertArrayEquals(new int[] { 200, 100 }, BoxComments.readSizes(twice).get("A"));
		assertEquals(Integer.valueOf(18), BoxComments.readFonts(twice).get("B"));
		assertTrue("끝 줄바꿈을 지킨다", twice.endsWith("class B\n"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void crlfIsRejected() {
		BoxComments.readSizes("classDiagram\r\n%% @size A 1 1");
	}
}
