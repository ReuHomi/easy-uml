package com.easyuml.sequence;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.ElementId;
import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.classdiagram.TextMeasurer;
import com.easyuml.parser.model.SeqStatement;

/** note의 글·크기를 두 축의 배치에서 같이 쓴다. */
final class SequenceNote {

	private static final Pattern LINE_BREAK = Pattern.compile("(?i)<br(?: ?/)?>|\\r?\\n");
	private static final int SIDE_MARGIN = 30;

	final String placement;
	final List<String> participants;
	final int width;
	final int height;
	private final String panel;

	private SequenceNote(String placement, List<String> participants, int width, int height, String panel) {
		this.placement = placement;
		this.participants = participants;
		this.width = width;
		this.height = height;
		this.panel = panel;
	}

	/**
	 * Requires: note는 note 문장, names는 모델의 참여자 이름 집합.
	 * Ensures:  배치 위치와 참여자를 모두 찾으면 줄바꿈을 펼친 글, 이스케이프한 패널 글,
	 *           폭 max(80, 올림10(가장 긴 줄 너비 + 30))과 높이 max(40, 올림10(줄 수 × 줄 높이 + 20)).
	 *           크기는 확대 100% 기준 px. 배치 위치나 참여자를 찾지 못하면 null.
	 * Effects:  measurer로 줄 너비와 줄 높이를 읽는다.
	 */
	static SequenceNote measure(SeqStatement note, Set<String> names, TextMeasurer measurer) {
		String placement = note.getPlacement();
		List<String> participants = note.getParticipants();
		if (participants.isEmpty() || !names.containsAll(participants)
				|| !("leftOf".equals(placement) || "rightOf".equals(placement) || "over".equals(placement))) {
			return null;
		}
		String[] lines = LINE_BREAK.split(note.getText() == null ? "" : note.getText(), -1);
		double textWidth = 0;
		for (String line : lines) {
			textWidth = Math.max(textWidth, measurer.width(line));
		}
		int width = Math.max(80, Grid.up10(textWidth + SIDE_MARGIN));
		int height = Math.max(40, Grid.up10(lines.length * measurer.lineHeight() + 20));
		String panel = PanelText.escape(String.join("\n", lines)) + "\nbg=#ffffff\nlayer=1";
		return new SequenceNote(placement, participants, width, height, panel);
	}

	/**
	 * Requires: i는 문장 목록의 0부터 센 위치. bodies에 note가 가리키는 모든 참여자가 있음.
	 *           top과 bodies는 확대 100% 기준 절대 px.
	 * Ensures:  result는 설계 7절의 위치와 크기를 가진 key {@code note:<i>} UMLNote.
	 * Effects:  없음
	 */
	ElementSpec draw(int i, int top, Map<String, Rectangle> bodies) {
		int x;
		int w = width;
		int center = center(bodies.get(participants.get(0)));
		if ("leftOf".equals(placement)) {
			x = center - SIDE_MARGIN - w;
		}
		else if ("rightOf".equals(placement)) {
			x = center + SIDE_MARGIN;
		}
		else if (participants.size() == 1) {
			w = Grid.up(w, 20);
			x = center - w / 2;
		}
		else {
			int left = center;
			int right = center;
			for (String participant : participants) {
				int c = center(bodies.get(participant));
				left = Math.min(left, c);
				right = Math.max(right, c);
			}
			int span = right - left + 2 * SIDE_MARGIN;
			w = Math.max(w, span);
			x = left - SIDE_MARGIN - (w - span) / 20 * 10;
		}
		return new ElementSpec("note:" + i, ElementId.UMLNote, new Rectangle(x, top, w, height), panel, "");
	}

	/**
	 * Requires: body는 확대 100% 기준 절대 좌표의 몸통 bounds.
	 * Ensures:  result == 몸통의 중심 x.
	 * Effects:  없음
	 */
	private static int center(Rectangle body) {
		return body.getX() + body.getWidth() / 2;
	}
}
