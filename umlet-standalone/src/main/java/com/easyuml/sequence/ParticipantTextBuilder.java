package com.easyuml.sequence;

import java.util.ArrayList;
import java.util.List;

import com.easyuml.classdiagram.TextMeasurer;
import com.easyuml.parser.model.Participant;

/**
 * 참여자 → 머리 상자 패널 글과 크기 (설계 5절).
 */
public final class ParticipantTextBuilder {

	static final int MIN_WIDTH = 80;
	static final int MIN_HEIGHT = 30;
	static final int PAD_X = 20;
	static final int PAD_Y = 10;

	private ParticipantTextBuilder() {}

	/**
	 * Requires: p != null
	 * Ensures:  p.type == "actor" ⇒ result == "<<actor>>\n" + escape(shown(p))
	 *           p.type != "actor" ⇒ result == escape(shown(p))
	 *           shown(p) == p.label, label이 null이나 빈 글이면 p.name
	 * Effects:  없음
	 */
	public static String headerText(Participant p) {
		return join(headerLines(p));
	}

	static List<String> headerLines(Participant p) {
		List<String> lines = new ArrayList<String>();
		if ("actor".equals(p.getType())) {
			lines.add("<<actor>>");
		}
		String label = p.getLabel();
		String shown = label == null || label.isEmpty() ? p.getName() : label;
		for (String l : PanelText.escape(shown).split("\n", -1)) {
			lines.add(l);
		}
		return lines;
	}

	/**
	 * 머리 상자 크기. 확대 100%(grid 10) 기준 px.
	 * Requires: lines.size() >= 1 && measurer != null
	 * Ensures:  result[0] == 올림20(max(80, 올림10(max 줄 너비 + 20)))
	 *           result[1] == max(30, 올림10(줄 수 × lineHeight + 10))
	 * Effects:  없음
	 */
	public static int[] headerSize(List<String> lines, TextMeasurer measurer) {
		double maxWidth = 0;
		for (String l : lines) {
			maxWidth = Math.max(maxWidth, measurer.width(l));
		}
		int w = Grid.up(Math.max(MIN_WIDTH, Grid.up10(maxWidth + PAD_X)), 20);
		int h = Math.max(MIN_HEIGHT, Grid.up10(lines.size() * measurer.lineHeight() + PAD_Y));
		return new int[] { w, h };
	}

	private static String join(List<String> lines) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < lines.size(); i++) {
			if (i > 0) {
				sb.append('\n');
			}
			sb.append(lines.get(i));
		}
		return sb.toString();
	}
}
