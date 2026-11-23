package com.easyuml.sequence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.Map;

import org.junit.Test;

import com.baselet.control.basics.geom.Rectangle;
import com.easyuml.parser.model.SequenceModel;

/** #45: 손으로 정한 머리 상자 크기(`%% @size`)와 글자 크기(`%% @font`)를 받는 SequenceDiagramConverter.convert의 Ensures. */
public class ManualHeaderSizeAndFontTest {

	@Test
	public void withoutSizesAndFontsTheResultIsUnchanged() {
		for (String ex : new String[] { "06-seq-basic", "07-seq-blocks" }) {
			SequenceModel m = Examples.model(ex);
			assertEquals(ex, SequenceDiagramConverter.convert(m, null, null, Examples.FAKE).specs.toString(),
					SequenceDiagramConverter.convert(m, null, Collections.<String, int[]> emptyMap(), Collections.<String, Integer> emptyMap(), null, Examples.FAKE)
							.specs.toString());
		}
	}

	@Test
	public void aManualHeaderSizeIsRoundedToTheGridAndAllHeadersShareTheTallestHeight() {
		SequenceModel m = Examples.model("06-seq-basic");
		String first = m.getParticipants().get(0).getName();
		String second = m.getParticipants().get(1).getName();
		Map<String, int[]> sizes = Collections.singletonMap(first, new int[] { 150, 65 });
		SequenceLayout l = SequenceDiagramConverter.convert(m, null, sizes, null, null, Examples.FAKE);
		Rectangle head = l.find("participant:" + first).getBounds();
		assertEquals("너비는 20의 배수로 올림", 160, head.getWidth());
		assertEquals("높이는 10의 배수로 올림", 70, head.getHeight());
		assertEquals("머리 상자 높이는 모두 같다", 70, l.find("participant:" + second).getBounds().getHeight());
		Rectangle body = l.find("lifeline:" + first).getBounds();
		assertEquals("몸통은 머리 상자 가운데 아래", head.getX() + head.getWidth() / 2, body.getX() + body.getWidth() / 2);
	}

	@Test
	public void aSmallerManualSizeStillFitsTheName() {
		SequenceModel m = Examples.model("06-seq-basic");
		String first = m.getParticipants().get(0).getName();
		Rectangle natural = SequenceDiagramConverter.convert(m, null, null, Examples.FAKE).find("participant:" + first).getBounds();
		Rectangle small = SequenceDiagramConverter.convert(m, null, Collections.singletonMap(first, new int[] { 10, 10 }), null, null, Examples.FAKE)
				.find("participant:" + first).getBounds();
		assertEquals(natural.getWidth(), small.getWidth());
		assertEquals(natural.getHeight(), small.getHeight());
	}

	@Test
	public void aFontSizeGoesIntoTheHeaderPanelBeforeTheGroupLine() {
		SequenceModel m = Examples.model("06-seq-basic");
		String first = m.getParticipants().get(0).getName();
		SequenceLayout plain = SequenceDiagramConverter.convert(m, null, null, Examples.FAKE);
		SequenceLayout big = SequenceDiagramConverter.convert(m, null, null, Collections.singletonMap(first, 40), null, Examples.FAKE);
		String panel = big.find("participant:" + first).getPanelAttributes();
		assertTrue(panel, panel.contains("\nfontsize=40\n"));
		assertTrue("마지막 줄은 그룹 설정이다: " + panel, panel.endsWith("group=seq-" + first));
		assertTrue("글자가 커지면 머리 상자도 커진다",
				big.find("participant:" + first).getBounds().getHeight() > plain.find("participant:" + first).getBounds().getHeight());
	}
}
