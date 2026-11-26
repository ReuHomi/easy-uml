package com.easyuml.sequence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.ElementId;
import com.easyuml.parser.model.Participant;
import com.easyuml.parser.model.SeqStatement;
import com.easyuml.parser.model.SequenceModel;
import com.easyuml.parser.model.SourcePos;
import com.easyuml.parser.model.SourceRange;
import com.easyuml.sync.LayoutComments;
import com.easyuml.classdiagram.ElementSpec;

public class SequenceDiagramConverterTest {

	private static final String[] EXAMPLES = { "06-seq-basic", "07-seq-blocks" };

	private static SequenceLayout convert(SequenceModel model) {
		return SequenceDiagramConverter.convert(model, null, null, Examples.FAKE);
	}

	private static void assertBounds(int x, int y, int w, int h, ElementSpec s) {
		assertEquals(s.getKey(), new Rectangle(x, y, w, h), s.getBounds());
	}

	// 설계 11절 기준 값 (예시 07)
	@Test
	public void example07MatchesReferenceValues() {
		SequenceLayout l = convert(Examples.model("07-seq-blocks"));

		int i = 0;
		assertSpec(l.specs.get(i++), "participant:A", ElementId.UMLGeneric, 20, 20, 80, 30, "A\ngroup=seq-A", "");
		assertSpec(l.specs.get(i++), "participant:B", ElementId.UMLGeneric, 180, 20, 80, 30, "B\ngroup=seq-B", "");
		assertSpec(l.specs.get(i++), "lifeline:A", ElementId.UMLGeneric, 50, 50, 20, 580, "bg=#e0e0e0\ngroup=seq-A", "");
		assertSpec(l.specs.get(i++), "lifeline:B", ElementId.UMLGeneric, 210, 50, 20, 580, "bg=#e0e0e0\ngroup=seq-B", "");
		assertSpec(l.specs.get(i++), "frame:0", ElementId.UMLFrame, 10, 80, 260, 80, "loop [매 초]\nlayer=-1", "");
		assertSpec(l.specs.get(i++), "message:1", ElementId.Relation, 60, 110, 160, 30, "lt=->>>\nping", "10.0;20.0;150.0;20.0");
		assertSpec(l.specs.get(i++), "frame:3", ElementId.UMLFrame, 10, 180, 260, 200, "alt [성공]\nlayer=-1", "");
		assertSpec(l.specs.get(i++), "message:4", ElementId.Relation, 60, 210, 160, 30, "lt=->>>\nok", "150.0;20.0;10.0;20.0");
		assertSpec(l.specs.get(i++), "activation:5", ElementId.UMLGeneric, 50, 230, 20, 40, "bg=#ffffff\nlayer=1\ngroup=seq-A", "");
		assertSpec(l.specs.get(i++), "message:6", ElementId.Relation, 60, 250, 160, 30, "lt=.>>>\nack", "10.0;20.0;150.0;20.0");
		assertSpec(l.specs.get(i++), "divider:8", ElementId.Relation, 0, 280, 280, 30, "lt=.\n[실패]", "10.0;20.0;270.0;20.0");
		assertSpec(l.specs.get(i++), "message:9", ElementId.Relation, 60, 330, 160, 30, "lt=->>>\nerror", "150.0;20.0;10.0;20.0");
		assertSpec(l.specs.get(i++), "frame:11", ElementId.UMLFrame, 10, 400, 260, 80, "opt [선택]\nlayer=-1", "");
		assertSpec(l.specs.get(i++), "message:12", ElementId.Relation, 60, 430, 160, 30, "lt=->>>\nretry", "10.0;20.0;150.0;20.0");
		assertSpec(l.specs.get(i++), "note:14", ElementId.UMLNote, 250, 500, 80, 40, "메모\nbg=#ffffff\nlayer=1", "");
		assertSpec(l.specs.get(i++), "note:15", ElementId.UMLNote, 30, 560, 220, 40, "공통\nbg=#ffffff\nlayer=1", "");
		assertEquals(i, l.specs.size());
	}

	private static void assertSpec(ElementSpec s, String key, ElementId id, int x, int y, int w, int h, String panel, String points) {
		assertNotNull(key, s);
		assertEquals(key, s.getKey());
		assertEquals(key, id, s.getId());
		assertBounds(x, y, w, h, s);
		assertEquals(key, panel, s.getPanelAttributes());
		assertEquals(key, points, s.getAdditionalAttributes());
	}

	@Test
	public void example07SkipsNothing() {
		assertTrue(convert(Examples.model("07-seq-blocks")).skipped.isEmpty());
	}

	@Test
	public void example06HeaderTextsUseLabelAndActorLine() {
		SequenceLayout l = convert(Examples.model("06-seq-basic"));
		assertEquals("앨리스\ngroup=seq-A", l.find("participant:A").getPanelAttributes());
		assertEquals("<<actor>>\nBob\ngroup=seq-B", l.find("participant:B").getPanelAttributes());
		assertEquals("C\ngroup=seq-C", l.find("participant:C").getPanelAttributes());
		assertEquals(ElementId.UMLGeneric, l.find("lifeline:C").getId());
	}

	@Test
	public void everyParticipantPartSharesOneGroup() {
		SequenceLayout layout = convert(Examples.model("07-seq-blocks"));
		assertLastPanelLine("group=seq-A", layout.find("participant:A"));
		assertLastPanelLine("group=seq-A", layout.find("lifeline:A"));
		assertLastPanelLine("group=seq-A", layout.find("activation:5"));
		assertLastPanelLine("group=seq-B", layout.find("participant:B"));
		assertLastPanelLine("group=seq-B", layout.find("lifeline:B"));
		for (ElementSpec spec : layout.specs) {
			String key = spec.getKey();
			if (key.startsWith("message:") || key.startsWith("frame:") || key.startsWith("divider:") || key.startsWith("note:")) {
				assertFalse(key, spec.getPanelAttributes().contains("group="));
			}
		}
	}

	private static void assertLastPanelLine(String expected, ElementSpec spec) {
		String panel = spec.getPanelAttributes();
		assertEquals(spec.getKey(), expected, panel.substring(panel.lastIndexOf('\n') + 1));
	}

	@Test
	public void participantNameWithWhitespaceHasNoGroup() {
		String name = "Alice Smith";
		SequenceLayout layout = convert(Examples.model(Collections.singletonList(Examples.participant(name, "앨리스", "participant")),
				Arrays.asList(activation("activate", name), activation("deactivate", name))));
		assertEquals("앨리스", layout.find("participant:" + name).getPanelAttributes());
		assertEquals("bg=#e0e0e0", layout.find("lifeline:" + name).getPanelAttributes());
		assertEquals("bg=#ffffff\nlayer=1", layout.find("activation:0").getPanelAttributes());
	}

	@Test
	public void example06OrdersParticipantsAcrossAndMessagesDown() {
		SequenceLayout l = convert(Examples.model("06-seq-basic"));
		int a = l.find("lifeline:A").getBounds().getX();
		int b = l.find("lifeline:B").getBounds().getX();
		int c = l.find("lifeline:C").getBounds().getX();
		assertTrue(a < b && b < c);
		int prev = Integer.MIN_VALUE;
		for (int i = 0; i < 4; i++) {
			int y = (int) Examples.absolutePoints(l.find("message:" + i))[0][1];
			assertTrue(y > prev);
			prev = y;
		}
	}

	@Test
	public void example06MessageLineTypes() {
		SequenceLayout l = convert(Examples.model("06-seq-basic"));
		assertEquals("lt=->>>\n안녕", l.find("message:0").getPanelAttributes());
		assertEquals("lt=.>>>\n응답", l.find("message:1").getPanelAttributes());
		assertEquals("lt=->\n비동기", l.find("message:2").getPanelAttributes());
		assertEquals("lt=-x\n실패", l.find("message:3").getPanelAttributes());
	}

	@Test
	public void allHeadersShareTallestHeight() {
		SequenceLayout l = convert(Examples.model("06-seq-basic"));
		// Bob은 actor라 두 줄: 2 × 20 + 10 = 50
		assertEquals(50, l.find("participant:A").getBounds().getHeight());
		assertEquals(50, l.find("participant:B").getBounds().getHeight());
		assertEquals(50, l.find("participant:C").getBounds().getHeight());
	}

	@Test
	public void messageEndsLieOnBodyEdges() {
		for (String ex : EXAMPLES) {
			SequenceModel model = Examples.model(ex);
			SequenceLayout l = convert(model);
			for (int i = 0; i < model.getStatements().size(); i++) {
				SeqStatement s = model.getStatements().get(i);
				if (!"message".equals(s.getType())) {
					continue;
				}
				double[][] pts = Examples.absolutePoints(l.find("message:" + i));
				assertOnSideEdge(l.find("lifeline:" + s.getFrom()).getBounds(), pts[0]);
				assertOnSideEdge(l.find("lifeline:" + s.getTo()).getBounds(), pts[pts.length - 1]);
			}
		}
	}

	private static void assertOnSideEdge(Rectangle body, double[] p) {
		double dx = Math.min(Math.abs(p[0] - body.getX()), Math.abs(p[0] - (body.getX() + body.getWidth())));
		assertTrue("x 거리 " + dx, dx < 1);
		assertTrue(p[1] >= body.getY() && p[1] <= body.getY() + body.getHeight());
	}

	@Test
	public void allBoundsOnGrid() {
		for (String ex : EXAMPLES) {
			for (ElementSpec s : convert(Examples.model(ex)).specs) {
				Rectangle r = s.getBounds();
				assertTrue(s.toString(), r.getX() % 10 == 0 && r.getY() % 10 == 0 && r.getWidth() % 10 == 0 && r.getHeight() % 10 == 0);
			}
		}
	}

	@Test
	public void headersDoNotOverlap() {
		for (String ex : EXAMPLES) {
			SequenceModel model = Examples.model(ex);
			SequenceLayout l = convert(model);
			for (int k = 0; k + 1 < model.getParticipants().size(); k++) {
				Rectangle a = l.find("participant:" + model.getParticipants().get(k).getName()).getBounds();
				Rectangle b = l.find("participant:" + model.getParticipants().get(k + 1).getName()).getBounds();
				assertTrue(a.getX() + a.getWidth() <= b.getX());
			}
		}
	}

	@Test
	public void sameInputGivesSameResult() {
		for (String ex : EXAMPLES) {
			SequenceModel model = Examples.model(ex);
			assertEquals(convert(model), convert(model));
		}
	}

	@Test
	public void keepsExistingParticipantsWhenOneIsAdded() {
		SequenceModel first = Examples.model("06-seq-basic");
		SequenceLayout before = convert(first);

		SequenceModel second = Examples.edit(first,
				Collections.singletonList(Examples.participant("D", "D", "participant")),
				Collections.singletonList(Examples.message("C", "D", "solid", "추가")),
				Collections.<String> emptyList(), Collections.<Integer> emptyList());
		SequenceLayout after = SequenceDiagramConverter.convert(second, null, before, Examples.FAKE);

		for (String name : new String[] { "A", "B", "C" }) {
			Rectangle b = before.find("participant:" + name).getBounds();
			Rectangle a = after.find("participant:" + name).getBounds();
			assertEquals(b.getX(), a.getX());
			assertEquals(b.getY(), a.getY());
		}
		assertTrue(after.find("participant:D").getBounds().getX() > after.find("participant:C").getBounds().getX());
	}

	@Test
	public void middleInsertDoesNotOverlap() {
		assertMiddleInsertDoesNotOverlap(true);
	}

	@Test
	public void middleInsertWithPreviousDoesNotOverlap() {
		assertMiddleInsertDoesNotOverlap(false);
	}

	private static void assertMiddleInsertDoesNotOverlap(boolean useFixed) {
		SequenceModel first = threeParticipants(Examples.message("A", "B", "solid", ""), Examples.message("B", "C", "solid", ""));
		SequenceLayout before = convert(first);
		List<Participant> ps = new ArrayList<Participant>(first.getParticipants());
		ps.add(1, Examples.participant("X", "X", "participant"));
		SequenceModel second = Examples.model(ps, first.getStatements());

		Map<String, Point> fixed = null;
		if (useFixed) {
			fixed = new HashMap<String, Point>();
			for (Participant p : first.getParticipants()) {
				Rectangle bounds = before.find("participant:" + p.getName()).getBounds();
				fixed.put(p.getName(), new Point(bounds.getX(), bounds.getY()));
			}
		}
		SequenceLayout after = SequenceDiagramConverter.convert(second, fixed, useFixed ? null : before, Examples.FAKE);
		assertSeparatedInsert(before, after, "X", "A", "B", "C");
	}

	@Test
	public void newFirstParticipantDoesNotOverlap() {
		SequenceModel first = Examples.model("07-seq-blocks");
		SequenceLayout before = convert(first);
		List<Participant> ps = new ArrayList<Participant>();
		ps.add(Examples.participant("Z", "Z", "participant"));
		ps.addAll(first.getParticipants());
		SequenceLayout after = SequenceDiagramConverter.convert(Examples.model(ps, first.getStatements()), null, before, Examples.FAKE);
		assertSeparatedInsert(before, after, "Z", "A", "B");
	}

	private static void assertSeparatedInsert(SequenceLayout before, SequenceLayout after, String insertedName, String... existingNames) {
		Rectangle inserted = after.find("participant:" + insertedName).getBounds();
		for (String name : existingNames) {
			Rectangle old = before.find("participant:" + name).getBounds();
			Rectangle kept = after.find("participant:" + name).getBounds();
			assertEquals(name, old.getX(), kept.getX());
			assertEquals(name, old.getY(), kept.getY());
			assertTrue(insertedName + " / " + name,
					inserted.getX() + inserted.getWidth() + 40 <= kept.getX()
							|| kept.getX() + kept.getWidth() + 40 <= inserted.getX());
		}
	}

	@Test
	public void initialLayoutKeepsWideHeadersTwentyPixelsApart() {
		String label = repeat('x', 20);
		SequenceLayout layout = convert(Examples.model(Arrays.asList(Examples.participant("A", label, "participant"),
				Examples.participant("B", label, "participant")), Collections.<SeqStatement> emptyList()));
		Rectangle a = layout.find("participant:A").getBounds();
		Rectangle b = layout.find("participant:B").getBounds();
		assertEquals(a.getX() + a.getWidth() + 20, b.getX());
	}

	@Test
	public void getElementsReturnsSpecs() {
		SequenceLayout layout = convert(threeParticipants());
		assertSame(layout.specs, layout.getElements());
	}

	@Test
	public void removedParticipantDisappears() {
		SequenceModel first = Examples.model("06-seq-basic");
		SequenceLayout before = convert(first);
		SequenceModel second = Examples.edit(first, Collections.<Participant> emptyList(), Collections.<SeqStatement> emptyList(),
				Collections.singletonList("C"), Arrays.asList(2, 3));
		SequenceLayout after = SequenceDiagramConverter.convert(second, null, before, Examples.FAKE);
		assertNull(after.find("participant:C"));
		assertNull(after.find("lifeline:C"));
		assertNull(after.find("message:2"));
	}

	@Test
	public void fixedPositionWins() {
		Map<String, Point> fixed = new HashMap<String, Point>();
		fixed.put("A", new Point(120, 80));
		SequenceLayout previous = convert(Examples.model("06-seq-basic"));
		SequenceLayout l = SequenceDiagramConverter.convert(Examples.model("06-seq-basic"), fixed, previous, Examples.FAKE);
		Rectangle a = l.find("participant:A").getBounds();
		assertEquals(120, a.getX());
		assertEquals(80, a.getY());
		assertEquals(80 + a.getHeight(), l.find("lifeline:A").getBounds().getY());
	}

	@Test
	public void fixedPositionNeedNotBeOnGrid() {
		Map<String, Point> fixed = new HashMap<String, Point>();
		fixed.put("A", new Point(125, 83));
		SequenceLayout l = SequenceDiagramConverter.convert(Examples.model("07-seq-blocks"), fixed, null, Examples.FAKE);
		assertEquals(125, l.find("participant:A").getBounds().getX());
		assertEquals(83, l.find("participant:A").getBounds().getY());
		// 끝점은 여전히 몸통 변 위
		double[][] pts = Examples.absolutePoints(l.find("message:1"));
		assertOnSideEdge(l.find("lifeline:A").getBounds(), pts[0]);
	}

	// sync가 파서 주석에서 읽은 고정 위치를 그대로 받는다 (예시 06의 `%% @layout A 120 20`)
	@Test
	public void layoutCommentFromSyncFixesParticipant() {
		SequenceModel model = Examples.model("06-seq-basic");
		Map<String, Point> fixed = LayoutComments.readComments(model.getComments());
		SequenceLayout l = SequenceDiagramConverter.convert(model, fixed, null, Examples.FAKE);
		assertEquals(120, l.find("participant:A").getBounds().getX());
		assertEquals(20, l.find("participant:A").getBounds().getY());
	}

	@Test
	public void messagesStartBelowLowestHeader() {
		Map<String, Point> fixed = new HashMap<String, Point>();
		fixed.put("A", new Point(20, 100));
		SequenceLayout l = SequenceDiagramConverter.convert(Examples.model("07-seq-blocks"), fixed, null, Examples.FAKE);
		Rectangle lowest = l.find("participant:A").getBounds();
		int b = lowest.getY() + lowest.getHeight();
		// 머리 상자 아래 여유 20, loop 40, 메시지 줄 중심까지 20.
		assertEquals(b + 20 + 40 + 20, (int) Examples.absolutePoints(l.find("message:1"))[0][1]);
	}

	@Test
	public void longTextWidensGap() {
		SequenceModel model = threeParticipants(Examples.message("A", "C", "solid", repeat('x', 40)));
		SequenceLayout l = convert(model);
		// 필요 440, 기본 160 + 160 = 320, 모자란 120을 B–C 간격에 더함
		assertEquals(160, center(l, "B") - center(l, "A"));
		assertEquals(280, center(l, "C") - center(l, "B"));
	}

	@Test
	public void selfMessageIsLoopOnRightSide() {
		SequenceLayout l = convert(threeParticipants(Examples.message("A", "A", "solid", "자기")));
		ElementSpec m = l.find("message:0");
		Rectangle body = l.find("lifeline:A").getBounds();
		int y = (int) Examples.absolutePoints(m)[0][1];
		assertEquals(new Rectangle(body.getX() + 10, y - 20, 60, 50), m.getBounds());
		assertEquals("10.0;20.0;50.0;20.0;50.0;40.0;10.0;40.0", m.getAdditionalAttributes());
	}

	@Test
	public void selfMessageTextWidensRightGap() {
		SequenceLayout l = convert(threeParticipants(Examples.message("A", "A", "solid", repeat('x', 20))));
		// 200 + 60 = 260 > 160
		assertEquals(260, center(l, "B") - center(l, "A"));
	}

	@Test
	public void noMessagesStillDrawsShortBodies() {
		SequenceLayout l = convert(threeParticipants());
		assertEquals(40, l.find("lifeline:A").getBounds().getHeight());
		assertTrue(l.skipped.isEmpty());
	}

	@Test
	public void emptyFixedAndPreviousEqualNull() {
		SequenceModel model = Examples.model("06-seq-basic");
		assertEquals(convert(model), SequenceDiagramConverter.convert(model, Collections.<String, Point> emptyMap(), null, Examples.FAKE));
		assertFalse(convert(model).specs.isEmpty());
	}

	private static int center(SequenceLayout l, String name) {
		Rectangle b = l.find("lifeline:" + name).getBounds();
		return b.getX() + b.getWidth() / 2;
	}

	@Test
	public void nestedActivationsCloseInReverseOrder() {
		SequenceLayout l = convert(threeParticipants(Examples.message("A", "B", "solid", "a"), activation("activate", "B"),
				Examples.message("B", "B", "solid", "b"), activation("activate", "B"),
				Examples.message("B", "A", "dotted", "c"), activation("deactivate", "B"),
				Examples.message("B", "A", "dotted", "d"), activation("deactivate", "B")));
		assertBounds(210, 90, 20, 120, l.find("activation:1"));
		assertBounds(220, 130, 20, 40, l.find("activation:3"));
		assertBounds(210, 50, 20, 200, l.find("lifeline:B"));
		assertTrue(l.skipped.isEmpty());
	}

	@Test
	public void nestedFramesIncludeInnerFrameAndReferencedHeads() {
		SequenceLayout l = convert(threeParticipants(block("blockStart", "alt", "성공"),
				Examples.message("A", "B", "solid", "x"), block("blockStart", "loop", "반복"),
				Examples.message("B", "C", "solid", "y"), block("blockEnd", "loop", null), block("blockEnd", "alt", null)));
		assertBounds(20, 20, 80, 30, l.find("participant:A"));
		assertBounds(180, 20, 80, 30, l.find("participant:B"));
		assertBounds(340, 20, 80, 30, l.find("participant:C"));
		assertSpec(l.find("frame:0"), "frame:0", ElementId.UMLFrame, 10, 80, 430, 180, "alt [성공]\nlayer=-1", "");
		assertBounds(60, 110, 160, 30, l.find("message:1"));
		assertSpec(l.find("frame:2"), "frame:2", ElementId.UMLFrame, 170, 160, 260, 80, "loop [반복]\nlayer=-1", "");
		assertBounds(220, 190, 160, 30, l.find("message:3"));
		assertBounds(50, 50, 20, 240, l.find("lifeline:A"));
		assertTrue(l.skipped.isEmpty());
	}

	@Test
	public void rectDoesNotDrawOrMoveCursor() {
		SeqStatement start = block("blockStart", "rect", "rgb(0,0,0)");
		SeqStatement end = block("blockEnd", "rect", null);
		SeqStatement message = Examples.message("A", "B", "solid", "x");
		SequenceLayout l = convert(threeParticipants(start, message, end));
		assertEquals(Arrays.asList(new SkippedStatement("blockStart", start.getRange()),
				new SkippedStatement("blockEnd", end.getRange())), l.skipped);
		assertNull(l.find("frame:0"));
		assertEquals(convert(threeParticipants(message)).find("message:0").getBounds(), l.find("message:1").getBounds());
	}

	@Test
	public void unmatchedDeactivationBlockEndAndDividerAreSkipped() {
		SeqStatement end = block("blockEnd", "loop", null);
		SeqStatement divider = block("blockDivider", "alt", "다른 갈래");
		SeqStatement deactivate = activation("deactivate", "A");
		SeqStatement unknown = activation("activate", "Z");
		SequenceLayout l = convert(threeParticipants(deactivate, end, divider, unknown));
		assertEquals(Arrays.asList(new SkippedStatement("deactivate", deactivate.getRange()),
				new SkippedStatement("blockEnd", end.getRange()), new SkippedStatement("blockDivider", divider.getRange()),
				new SkippedStatement("activate", unknown.getRange())), l.skipped);
		assertEquals(6, l.specs.size());
		assertBounds(50, 50, 20, 40, l.find("lifeline:A"));
	}

	@Test
	public void unclosedActivationsAndFramesFinishAtFinalCursor() {
		SequenceLayout l = convert(threeParticipants(block("blockStart", "alt", null), activation("activate", "A")));
		assertSpec(l.find("frame:0"), "frame:0", ElementId.UMLFrame, 10, 80, 100, 40, "alt\nlayer=-1", "");
		assertBounds(50, 120, 20, 20, l.find("activation:1"));

		SequenceLayout withMessages = convert(threeParticipants(block("blockStart", "loop", null), activation("activate", "A"),
				Examples.message("A", "B", "solid", "x")));
		assertBounds(10, 80, 260, 80, withMessages.find("frame:0"));
		assertBounds(50, 120, 20, 30, withMessages.find("activation:1"));
	}

	@Test
	public void longFrameTitleWidensFrameAndDivider() {
		SequenceLayout l = convert(threeParticipants(block("blockStart", "par_over", repeat('x', 45)),
				block("blockDivider", "par", ""), block("blockEnd", "par", null)));
		assertSpec(l.find("frame:0"), "frame:0", ElementId.UMLFrame, 10, 80, 550, 80, "par [" + repeat('x', 45) + "]\nlayer=-1", "");
		assertSpec(l.find("divider:1"), "divider:1", ElementId.Relation, 0, 100, 570, 30, "lt=.", "10.0;20.0;560.0;20.0");
	}

	@Test
	public void firstParticipantMovesRightForLeftNote() {
		SequenceLayout l = convert(twoParticipants(note("leftOf", "긴 메모 글자", "A"), Examples.message("A", "B", "solid", "m")));
		assertEquals(150, center(l, "A"));
		assertEquals(310, center(l, "B"));
		assertBounds(110, 20, 80, 30, l.find("participant:A"));
		assertBounds(270, 20, 80, 30, l.find("participant:B"));
		assertBounds(20, 80, 100, 40, l.find("note:0"));
		assertBounds(150, 130, 160, 30, l.find("message:1"));
		assertEquals(150.0, Examples.absolutePoints(l.find("message:1"))[0][1], 0.0);
		assertBounds(140, 50, 20, 140, l.find("lifeline:A"));
	}

	@Test
	public void rightNoteWidensOnlyAdjacentGap() {
		SequenceLayout l = convert(threeParticipants(note("rightOf", "열글자짜리메모입니다", "A")));
		assertEquals(190, center(l, "B") - center(l, "A"));
		assertEquals(160, center(l, "C") - center(l, "B"));
		assertBounds(210, 20, 80, 30, l.find("participant:B"));
		assertBounds(370, 20, 80, 30, l.find("participant:C"));
		assertBounds(90, 80, 130, 40, l.find("note:0"));
	}

	@Test
	public void noteLineBreaksSetHeightAndPanelText() {
		SequenceLayout l = convert(twoParticipants(note("over", "첫 줄<br/>둘째 줄", "A")));
		assertSpec(l.find("note:0"), "note:0", ElementId.UMLNote, 20, 80, 80, 60, "첫 줄\n둘째 줄\nbg=#ffffff\nlayer=1", "");
		SequenceLayout mixed = convert(twoParticipants(note("over", "가<BR>나<br />다\n라", "A")));
		assertSpec(mixed.find("note:0"), "note:0", ElementId.UMLNote, 20, 80, 80, 100, "가\n나\n다\n라\nbg=#ffffff\nlayer=1", "");
	}

	@Test
	public void noteAndBlockLabelsEscapeUserText() {
		SequenceLayout l = convert(twoParticipants(block("blockStart", "alt", "<<x>>"),
				block("blockDivider", "alt", "<<x>>"), note("rightOf", "<<x>><br>bg=red", "B"), block("blockEnd", "alt", null)));
		assertEquals("alt [\\<<x\\>>]\nlayer=-1", l.find("frame:0").getPanelAttributes());
		assertEquals("lt=.\n[\\<<x\\>>]", l.find("divider:1").getPanelAttributes());
		assertEquals("\\<<x\\>>\n bg=red\nbg=#ffffff\nlayer=1", l.find("note:2").getPanelAttributes());
		// 오른쪽 note가 참여자 머리 상자보다 더 멀리 뻗는다.
		assertBounds(170, 80, 180, 160, l.find("frame:0"));
	}

	@Test
	public void overNoteRoundsWidthForOneParticipantAndCentersWideTextOverMany() {
		SequenceLayout single = convert(twoParticipants(note("over", "123456", "A")));
		assertBounds(10, 80, 100, 40, single.find("note:0"));

		SequenceLayout multiple = convert(threeParticipants(note("over", repeat('x', 40), "C", "A", "B")));
		assertBounds(10, 80, 430, 40, multiple.find("note:0"));
	}

	@Test
	public void example07IsEqualWhenAllParticipantPositionsAreFixed() {
		SequenceModel model = Examples.model("07-seq-blocks");
		SequenceLayout first = convert(model);
		Map<String, Point> fixed = new HashMap<String, Point>();
		for (Participant p : model.getParticipants()) {
			Rectangle bounds = first.find("participant:" + p.getName()).getBounds();
			fixed.put(p.getName(), new Point(bounds.getX(), bounds.getY()));
		}
		assertEquals(first, SequenceDiagramConverter.convert(model, fixed, null, Examples.FAKE));
	}

	@Test
	public void fixedFirstParticipantLeavesLeftNoteAtNegativeX() {
		SequenceModel model = twoParticipants(note("leftOf", "긴 메모 글자", "A"));
		SequenceLayout l = SequenceDiagramConverter.convert(model, Collections.singletonMap("A", new Point(20, 20)), null, Examples.FAKE);
		assertBounds(20, 20, 80, 30, l.find("participant:A"));
		assertBounds(-70, 80, 100, 40, l.find("note:0"));
	}

	@Test
	public void skipsNoteIfAnyParticipantIsUnknown() {
		SeqStatement unknown = note("over", "미등록", "A", "Z");
		SequenceLayout l = convert(twoParticipants(unknown, Examples.message("A", "B", "solid", "x")));
		assertEquals(Collections.singletonList(new SkippedStatement("note", unknown.getRange())), l.skipped);
		assertNull(l.find("note:0"));
		assertBounds(60, 70, 160, 30, l.find("message:1"));
	}

	@Test
	public void noteAndMessageSpacingAreAppliedInStatementOrder() {
		SeqStatement wideNote = note("rightOf", repeat('x', 19), "A");
		SeqStatement longMessage = Examples.message("A", "C", "solid", repeat('x', 40));
		SequenceLayout noteFirst = convert(threeParticipants(wideNote, longMessage));
		assertEquals(280, center(noteFirst, "B") - center(noteFirst, "A"));
		assertEquals(160, center(noteFirst, "C") - center(noteFirst, "B"));
		SequenceLayout messageFirst = convert(threeParticipants(longMessage, wideNote));
		assertEquals(280, center(messageFirst, "B") - center(messageFirst, "A"));
		assertEquals(280, center(messageFirst, "C") - center(messageFirst, "B"));
	}

	/** #107 A5: 메시지 없이 activate만 있어도 활성 상자가 생명선 아래로 나오지 않는다. */
	@Test
	public void activationWithoutMessagesStaysInsideLifeline() {
		List<List<SeqStatement>> cases = Arrays.asList(
				Arrays.asList(activation("activate", "A")),
				Arrays.asList(activation("activate", "A"), activation("deactivate", "A")),
				Arrays.asList(activation("activate", "A"), activation("activate", "A")));
		for (List<SeqStatement> statements : cases) {
			SequenceLayout l = convert(twoParticipants(statements.toArray(new SeqStatement[0])));
			Rectangle lifeline = l.find("lifeline:A").getBounds();
			for (int i = 0; i < statements.size(); i++) {
				ElementSpec spec = l.find("activation:" + i);
				if (spec != null) {
					assertTrue(spec.getBounds() + " / " + lifeline, spec.getBounds().getY2() <= lifeline.getY2());
				}
			}
			assertEquals(lifeline.getY2(), l.find("lifeline:B").getBounds().getY2());
		}
	}

	/** #107 A5: 그리지 않는 note(없는 참여자)는 묶음 틀의 가로 범위에 들어가지 않는다. */
	@Test
	public void skippedNoteDoesNotNarrowTheFrame() {
		SequenceLayout l = convert(twoParticipants(block("blockStart", "alt", "x"), note("over", "n", "A", "Z"),
				block("blockEnd", "alt", null)));
		assertNull(l.find("note:1"));
		Rectangle frame = l.find("frame:0").getBounds();
		Rectangle headA = l.find("participant:A").getBounds();
		Rectangle headB = l.find("participant:B").getBounds();
		assertTrue(frame.toString(), frame.getX() <= headA.getX() && frame.getX2() >= headB.getX2());
	}

	private static SequenceModel twoParticipants(SeqStatement... statements) {
		return Examples.model(Arrays.asList(Examples.participant("A", "A", "participant"),
				Examples.participant("B", "B", "participant")), Arrays.asList(statements));
	}

	private static SeqStatement note(String placement, String text, String... participants) {
		return new SeqStatement("note", null, null, null, text, null, placement, Arrays.asList(participants), null, null);
	}

	private static SeqStatement block(String type, String block, String text) {
		int line = "blockStart".equals(type) ? 1 : 2;
		SourceRange range = new SourceRange(new SourcePos(line, 0, line * 10), new SourcePos(line, 3, line * 10 + 3));
		return new SeqStatement(type, null, null, null, text, null, null, null, block, range);
	}

	private static SeqStatement activation(String type, String name) {
		return new SeqStatement(type, null, null, null, null, name, null, null, null, null);
	}

	private static SequenceModel threeParticipants(SeqStatement... statements) {
		return Examples.model(Arrays.asList(Examples.participant("A", "A", "participant"), Examples.participant("B", "B", "participant"),
				Examples.participant("C", "C", "participant")), Arrays.asList(statements));
	}

	private static String repeat(char c, int n) {
		char[] a = new char[n];
		Arrays.fill(a, c);
		return new String(a);
	}
}
