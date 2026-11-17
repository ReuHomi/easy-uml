package com.easyuml.sequence;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.util.Arrays;

import org.junit.Test;
import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.classdiagram.TextMeasurer;

public class TextAndArrowTest {

	@Test
	public void escapeBlocksUmletSettingsAndFormats() {
		assertEquals(" bg=red", PanelText.escape("bg=red"));
		assertEquals(" lt=-", PanelText.escape("lt=-"));
		assertEquals(" //주석 아님", PanelText.escape("//주석 아님"));
		assertEquals(" --", PanelText.escape("--"));
		assertEquals("*굵게 아님* ", PanelText.escape("*굵게 아님*"));
		assertEquals("_밑줄 아님_ ", PanelText.escape("_밑줄 아님_"));
		assertEquals("/기울임 아님/ ", PanelText.escape("/기울임 아님/"));
		assertEquals("\\<<요청\\>>", PanelText.escape("<<요청>>"));
	}

	@Test
	public void escapeKeepsPlainTextAndLineCount() {
		assertEquals("안녕", PanelText.escape("안녕"));
		assertEquals("a = b", PanelText.escape("a = b"));
		assertEquals("*", PanelText.escape("*"));
		assertEquals("", PanelText.escape(null));
		assertEquals("첫 줄\n bg=x", PanelText.escape("첫 줄\r\nbg=x"));
	}

	@Test
	public void headerTextUsesLabelOrName() {
		assertEquals("앨리스", ParticipantTextBuilder.headerText(Examples.participant("A", "앨리스", "participant")));
		assertEquals("<<actor>>\nBob", ParticipantTextBuilder.headerText(Examples.participant("B", "Bob", "actor")));
		assertEquals("A", ParticipantTextBuilder.headerText(Examples.participant("A", "", "participant")));
		assertEquals("A", ParticipantTextBuilder.headerText(Examples.participant("A", null, "participant")));
		// actor가 아닌 다른 type은 participant와 같다
		assertEquals("DB", ParticipantTextBuilder.headerText(Examples.participant("D", "DB", "database")));
		assertEquals("<<actor>>\n bg=red", ParticipantTextBuilder.headerText(Examples.participant("X", "bg=red", "actor")));
	}

	@Test
	public void headerSizeRule() {
		// 짧은 글은 최소 80 × 30
		assertArrayEquals(new int[] { 80, 30 }, ParticipantTextBuilder.headerSize(Arrays.asList("A"), Examples.FAKE));
		// 너비 90 + 20 = 110 → 올림10 110 → 올림20 120, 높이 2 × 20 + 10 = 50
		assertArrayEquals(new int[] { 120, 50 }, ParticipantTextBuilder.headerSize(Arrays.asList("<<actor>>", "Bob"), Examples.FAKE));
		// 너비 101 + 20 = 121 → 130 → 140
		TextMeasurer odd = new TextMeasurer() {
			@Override
			public double width(String line) {
				return 101;
			}

			@Override
			public double lineHeight() {
				return 17;
			}
		};
		assertArrayEquals(new int[] { 140, 30 }, ParticipantTextBuilder.headerSize(Arrays.asList("x"), odd));
	}

	@Test
	public void lineTypeTable() {
		assertEquals("-", MessageRouter.lt("solid_open"));
		assertEquals(".", MessageRouter.lt("dotted_open"));
		assertEquals("->>>", MessageRouter.lt("solid"));
		assertEquals(".>>>", MessageRouter.lt("dotted"));
		assertEquals("-x", MessageRouter.lt("solid_cross"));
		assertEquals(".x", MessageRouter.lt("dotted_cross"));
		assertEquals("->", MessageRouter.lt("solid_point"));
		assertEquals(".>", MessageRouter.lt("dotted_point"));
		assertEquals("<<<->>>", MessageRouter.lt("bidirectional_solid"));
		assertEquals("<<<.>>>", MessageRouter.lt("bidirectional_dotted"));
		assertEquals("-", MessageRouter.lt("type_33"));
		assertEquals("-", MessageRouter.lt(null));
	}

	@Test
	public void emptyMessageTextHasOnlyLtLine() {
		ElementSpec s = MessageRouter.route("message:0", new com.baselet.control.basics.geom.Rectangle(50, 50, 20, 100),
				new com.baselet.control.basics.geom.Rectangle(210, 50, 20, 100), false, 90, "solid", "");
		assertEquals("lt=->>>", s.getPanelAttributes());
	}
}
