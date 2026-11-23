package com.easyuml.parser.integration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.NodeMermaidParser;
import com.easyuml.parser.model.Participant;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.parser.model.SeqStatement;
import com.easyuml.parser.model.SequenceModel;
import com.easyuml.sequence.SequenceLayout;
import com.easyuml.sync.LayoutComments;

/** 예시 글이 진짜 파서를 거쳐 시퀀스 요소와 배치로 이어지는지 확인한다. */
public class SequencePipelineTest {

	private static final String BASIC = "06-seq-basic";
	private static final String BLOCKS = "07-seq-blocks";

	private static NodeMermaidParser parser;
	private static Map<String, String[]> examples;

	@BeforeClass
	public static void setUp() {
		Assume.assumeTrue("진짜 파서를 쓸 수 없어 건너뛴다(node가 없거나 mermaid-bridge에서 npm ci, npm run build:grammar를 하지 않았다)",
				PipelineSupport.nodeReady());
		examples = ExampleFiles.load(ExampleFiles.locateDirectory());
		parser = NodeMermaidParser.fromRepository();
	}

	@AfterClass
	public static void tearDown() {
		if (parser != null) {
			parser.close();
		}
	}

	@Test
	public void everySequenceExampleHasKeysPairedWithModel() {
		for (String example : new String[] { BASIC, BLOCKS }) {
			String text = examples.get(example)[0];
			ParseResult parsed = parser.parse(text);
			assertTrue(example + ": " + parsed.getErrors(), parsed.isOk());
			assertEquals(example, "sequence", parsed.getKind());
			SequenceModel model = parsed.getSequenceModel();

			Set<String> expected = new HashSet<String>();
			for (Participant participant : model.getParticipants()) {
				expected.add("participant:" + participant.getName());
				expected.add("lifeline:" + participant.getName());
			}
			List<SeqStatement> statements = model.getStatements();
			for (int i = 0; i < statements.size(); i++) {
				SeqStatement statement = statements.get(i);
				if ("message".equals(statement.getType())) {
					expected.add("message:" + i);
				}
				if (BLOCKS.equals(example)) {
					addBlockExampleKey(expected, statement, i);
				}
			}

			SequenceLayout layout = PipelineSupport.drawSequence(parser, text, null);
			List<String> actual = PipelineSupport.keys(layout);
			assertEquals(example, expected, new HashSet<String>(actual));
			assertEquals(example, expected.size(), actual.size());
			if (BLOCKS.equals(example)) {
				assertTrue(example + ": " + layout.skipped, layout.skipped.isEmpty());
			}
		}
	}

	@Test
	public void layoutCommentReachesSequenceConverter() {
		SequenceLayout layout = PipelineSupport.drawSequence(parser, examples.get(BASIC)[0], null);
		assertPosition("participant:A", 120, 20, PipelineSupport.boundsOf(layout, "participant:A"));
	}

	@Test
	public void movedParticipantRoundTripThroughComment() {
		String text = examples.get(BLOCKS)[0];
		SequenceLayout first = PipelineSupport.drawSequence(parser, text, null);
		Point target = new Point(500, 40);
		String movedText = LayoutComments.write(text, "B", target);

		SequenceLayout moved = PipelineSupport.drawSequence(parser, movedText, first);
		assertPosition("participant:B", 500, 40, PipelineSupport.boundsOf(moved, "participant:B"));

		SequenceLayout redrawn = PipelineSupport.drawSequence(parser, movedText, null);
		assertPosition("participant:B", 500, 40, PipelineSupport.boundsOf(redrawn, "participant:B"));
	}

	@Test
	public void addedParticipantKeepsExistingPositions() {
		String text = examples.get(BLOCKS)[0];
		SequenceLayout first = PipelineSupport.drawSequence(parser, text, null);
		SequenceLayout added = PipelineSupport.drawSequence(parser, text + "  B->>C: new\n", first);
		Rectangle newHead = PipelineSupport.boundsOf(added, "participant:C");

		for (String key : new String[] { "participant:A", "participant:B" }) {
			Rectangle before = PipelineSupport.boundsOf(first, key);
			Rectangle after = PipelineSupport.boundsOf(added, key);
			assertPosition(key, before.getX(), before.getY(), after);
			assertTrue(key + "와 participant:C의 가로 범위가 겹친다.",
					after.getX() + after.getWidth() <= newHead.getX()
							|| newHead.getX() + newHead.getWidth() <= after.getX());
		}
	}

	@Test
	public void sameSequenceTextGivesSameLayout() {
		String text = examples.get(BLOCKS)[0];
		assertEquals(PipelineSupport.drawSequence(parser, text, null), PipelineSupport.drawSequence(parser, text, null));
	}

	/**
	 * Requires: statement는 예시 07의 문장, index는 0부터 센 문장 위치. activate에는 짝이 있음.
	 * Ensures:  해당 문장에 대응하는 활성 막대·묶음·구분선·note의 key를 keys에 더한다.
	 * Effects:  keys를 갱신한다.
	 */
	private static void addBlockExampleKey(Set<String> keys, SeqStatement statement, int index) {
		switch (statement.getType()) {
			case "activate":
				keys.add("activation:" + index);
				break;
			case "blockStart":
				if (!"rect".equals(statement.getBlock())) {
					keys.add("frame:" + index);
				}
				break;
			case "blockDivider":
				keys.add("divider:" + index);
				break;
			case "note":
				keys.add("note:" + index);
				break;
			default:
				break;
		}
	}

	private static void assertPosition(String key, int x, int y, Rectangle bounds) {
		assertEquals(key + " x", x, bounds.getX());
		assertEquals(key + " y", y, bounds.getY());
	}
}
