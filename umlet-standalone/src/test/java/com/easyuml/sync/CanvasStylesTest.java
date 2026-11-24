package com.easyuml.sync;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import com.easyuml.classdiagram.ClassColors;
import com.easyuml.sync.BoxLook.Aspect;

public class CanvasStylesTest {

	private static final BoxLook PLAIN = new BoxLook(100, 50, null, null, null);

	@Test
	public void onlyChangedAspectsOfKnownBoxesAreEdits() {
		Map<String, BoxLook> before = new LinkedHashMap<String, BoxLook>();
		before.put("A", PLAIN);
		before.put("B", PLAIN);
		Map<String, BoxLook> after = new LinkedHashMap<String, BoxLook>();
		after.put("A", new BoxLook(140, 50, "RED", null, null));
		after.put("B", PLAIN);
		after.put("New", new BoxLook(300, 300, "BLUE", null, "20"));

		CanvasStyles.Edits edits = CanvasStyles.changes(before, after);
		Map<String, Set<Aspect>> aspects = edits.aspects();
		assertEquals(Collections.singleton("A"), aspects.keySet());
		assertEquals(EnumSet.of(Aspect.SIZE, Aspect.BACKGROUND), aspects.get("A"));
		assertTrue(CanvasStyles.changes(before, before).isEmpty());
	}

	@Test
	public void sizeColorAndFontAreWrittenAndReadBack() {
		String source = "classDiagram\nclass A\nclass B\n";
		Map<String, BoxLook> before = Collections.singletonMap("A", PLAIN);
		Map<String, BoxLook> after = Collections.singletonMap("A", new BoxLook(160, 90, "YELLOW", "#336699", "18"));

		CanvasStyles.Result result = CanvasStyles.write(source, ClassStylesTest.rules(source), CanvasStyles.changes(before, after));
		String code = result.getSource();
		assertTrue(result.getMissed().isEmpty());
		assertEquals("classDiagram\n%% @size A 160 90\n%% @font A 18\nclass A\nclass B\nstyle A fill:yellow,stroke:#336699\n", code);
		assertArrayEquals(new int[] { 160, 90 }, BoxComments.readSizes(code).get("A"));
		assertEquals(Integer.valueOf(18), BoxComments.readFonts(code).get("A"));
		assertEquals(java.util.Arrays.asList("bg=yellow", "fg=#336699"), ClassColors.resolve(ClassStylesTest.rules(code)).get("A"));
	}

	@Test
	public void defaultFontRemovesTheLineAndDefaultColorRemovesTheProperty() {
		String source = "classDiagram\n%% @font A 18\nclass A\nstyle A fill:red\n";
		Map<String, BoxLook> before = Collections.singletonMap("A", new BoxLook(100, 50, "red", null, "18"));
		Map<String, BoxLook> after = Collections.singletonMap("A", PLAIN);
		CanvasStyles.Result result = CanvasStyles.write(source, ClassStylesTest.rules(source), CanvasStyles.changes(before, after));
		assertEquals("classDiagram\nclass A\n", result.getSource());
		assertTrue(result.getMissed().isEmpty());
	}

	@Test
	public void whatCannotBeWrittenIsMissedAndTheRestIsWritten() {
		String source = "classDiagram\nclass A\nstyle A fill:#111\n";
		Map<String, BoxLook> before = Collections.singletonMap("A", PLAIN);
		Map<String, BoxLook> after = Collections.singletonMap("A", new BoxLook(200, 50, "rgb(1,2,3)", null, "14.5"));
		CanvasStyles.Result result = CanvasStyles.write(source, ClassStylesTest.rules(source), CanvasStyles.changes(before, after));
		assertEquals(EnumSet.of(Aspect.BACKGROUND, Aspect.FONT), result.getMissed().get("A"));
		assertEquals("classDiagram\n%% @size A 200 50\nclass A\nstyle A fill:#111\n", result.getSource());
	}

	@Test
	public void colorsAreMissedWhenTheCodeChangedSinceItWasParsed() {
		String parsed = "classDiagram\nclass A\nstyle A fill:#111\n";
		String now = "classDiagram\n%% typed\nclass A\nstyle A fill:#111\n";
		Map<String, BoxLook> before = Collections.singletonMap("A", PLAIN);
		Map<String, BoxLook> after = Collections.singletonMap("A", new BoxLook(120, 50, "RED", null, null));
		CanvasStyles.Result result = CanvasStyles.write(now, ClassStylesTest.rules(parsed), CanvasStyles.changes(before, after));
		assertEquals(EnumSet.of(Aspect.BACKGROUND), result.getMissed().get("A"));
		assertTrue("크기는 줄 단위라 그래도 적는다", result.getSource().contains("%% @size A 120 50"));
		assertFalse(result.getSource().contains("fill:red"));
	}

	@Test
	public void syncedKeepsOldValuesOnlyForMissedAspects() {
		Map<String, BoxLook> before = Collections.singletonMap("A", PLAIN);
		BoxLook now = new BoxLook(200, 80, "RED", null, "14.5");
		Map<String, BoxLook> after = new LinkedHashMap<String, BoxLook>();
		after.put("A", now);
		after.put("B", PLAIN);
		Map<String, BoxLook> synced = CanvasStyles.synced(before, after, Collections.singletonMap("A", (Set<Aspect>) EnumSet.of(Aspect.FONT)));
		assertEquals(new BoxLook(200, 80, "RED", null, null), synced.get("A"));
		assertEquals(PLAIN, synced.get("B"));
		assertTrue("남은 차이는 글자 크기뿐", CanvasStyles.changes(synced, after).aspects().get("A").equals(EnumSet.of(Aspect.FONT)));
	}

	@Test
	public void participantsHaveNoColorsSoOnlySizeAndFontAreWritten() {
		String source = "sequenceDiagram\nparticipant Alice\nAlice->>Bob: hi\n";
		Map<String, BoxLook> before = Collections.singletonMap("Alice", new BoxLook(80, 30, null, null, null));
		Map<String, BoxLook> after = Collections.singletonMap("Alice", new BoxLook(120, 40, null, null, "20"));
		CanvasStyles.Result result = CanvasStyles.write(source, Collections.emptyList(), CanvasStyles.changes(before, after));
		assertEquals("sequenceDiagram\n%% @size Alice 120 40\n%% @font Alice 20\nparticipant Alice\nAlice->>Bob: hi\n", result.getSource());
	}
}
