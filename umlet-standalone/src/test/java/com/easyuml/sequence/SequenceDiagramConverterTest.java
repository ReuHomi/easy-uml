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

		assertBounds(20, 20, 80, 30, l.find("participant:A"));
		assertBounds(180, 20, 80, 30, l.find("participant:B"));
		assertBounds(50, 50, 20, 240, l.find("lifeline:A"));
		assertBounds(210, 50, 20, 240, l.find("lifeline:B"));

		String right = "10.0;20.0;150.0;20.0";
		String left = "150.0;20.0;10.0;20.0";
		assertMessage(l.find("message:1"), 60, 70, right, "lt=->>>\nping");
		assertMessage(l.find("message:4"), 60, 110, left, "lt=->>>\nok");
		assertMessage(l.find("message:6"), 60, 150, right, "lt=.>>>\nack");
		assertMessage(l.find("message:9"), 60, 190, left, "lt=->>>\nerror");
		assertMessage(l.find("message:12"), 60, 230, right, "lt=->>>\nretry");
		ElementSpec activation = l.find("activation:5");
		assertBounds(50, 130, 20, 40, activation);
		assertEquals(ElementId.UMLGeneric, activation.getId());
		assertEquals("bg=#ffffff\nlayer=1", activation.getPanelAttributes());
		assertEquals("", activation.getAdditionalAttributes());
		assertEquals(4 + 5 + 1, l.specs.size());
	}

	private static void assertMessage(ElementSpec s, int x, int y, String points, String panel) {
		assertNotNull(s);
		assertEquals(ElementId.Relation, s.getId());
		assertBounds(x, y, 160, 30, s);
		assertEquals(points, s.getAdditionalAttributes());
		assertEquals(panel, s.getPanelAttributes());
	}

	@Test
	public void example07SkipsNonMessagesInStatementOrder() {
		SequenceModel model = Examples.model("07-seq-blocks");
		SequenceLayout l = convert(model);
		List<String> types = new ArrayList<String>();
		for (SkippedStatement s : l.skipped) {
			types.add(s.type);
		}
		assertEquals(Arrays.asList("blockStart", "blockEnd", "blockStart", "blockDivider",
				"blockEnd", "blockStart", "blockEnd", "note", "note"), types);
		assertEquals(model.getStatements().get(0).getRange(), l.skipped.get(0).range);
	}

	@Test
	public void example06HeaderTextsUseLabelAndActorLine() {
		SequenceLayout l = convert(Examples.model("06-seq-basic"));
		assertEquals("앨리스", l.find("participant:A").getPanelAttributes());
		assertEquals("<<actor>>\nBob", l.find("participant:B").getPanelAttributes());
		assertEquals("C", l.find("participant:C").getPanelAttributes());
		assertEquals(ElementId.UMLGeneric, l.find("lifeline:C").getId());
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
		// B = 100 + 30, 첫 메시지 y = B + 40
		assertEquals(170, (int) Examples.absolutePoints(l.find("message:1"))[0][1]);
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
