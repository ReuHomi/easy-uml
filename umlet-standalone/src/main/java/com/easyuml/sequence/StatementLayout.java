package com.easyuml.sequence;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.ElementId;
import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.parser.model.SeqStatement;

/** 머리 상자에서 시작해 세로 커서를 진행하며 몸통과 문장 요소를 배치한다. */
final class StatementLayout {

	private static final int BODY_WIDTH = 20;
	private static final int ROW = 40;
	private static final int HALF_ROW = 20;
	private static final int SHORT_OFFSET = 10;
	private static final int ACTIVATION_MIN_HEIGHT = 20;

	final Map<String, Rectangle> bodies = new HashMap<String, Rectangle>();
	final ElementSpec[] elements;
	final List<SkippedStatement> skipped = new ArrayList<SkippedStatement>();

	private final Map<String, Deque<Activation>> active = new HashMap<String, Deque<Activation>>();
	private int y;
	private Integer lastMessageY;

	private StatementLayout(int size) {
		elements = new ElementSpec[size];
	}

	/**
	 * Requires: headers는 참여자 이름별 머리 상자 bounds. message의 from·to는 headers에 있음.
	 *           좌표·크기는 확대 100% 기준 절대 px, statements는 문장 순서.
	 * Ensures:  몸통은 머리 상자 아래에서 시작해 마지막 커서 + 20에 끝난다.
	 *           elements[i]는 i번째 문장이 만든 요소 또는 null. skipped는 문장 순서.
	 * Effects:  없음
	 */
	static StatementLayout draw(List<SeqStatement> statements, Map<String, Rectangle> headers) {
		StatementLayout layout = new StatementLayout(statements.size());
		int base = headers.isEmpty() ? 0 : Integer.MIN_VALUE;
		for (Map.Entry<String, Rectangle> entry : headers.entrySet()) {
			Rectangle header = entry.getValue();
			int top = header.getY2();
			base = Math.max(base, top);
			layout.bodies.put(entry.getKey(), new Rectangle(header.getX() + (header.getWidth() - BODY_WIDTH) / 2, top, BODY_WIDTH, 0));
		}
		layout.y = base + HALF_ROW;
		for (int i = 0; i < statements.size(); i++) {
			SeqStatement s = statements.get(i);
			if (!layout.drawStatement(i, s)) {
				layout.skipped.add(new SkippedStatement(s.getType(), s.getRange()));
			}
		}
		for (Deque<Activation> stack : layout.active.values()) {
			for (Activation activation : stack) {
				layout.finishActivation(activation, layout.y);
			}
		}
		for (Rectangle body : layout.bodies.values()) {
			body.setHeight(layout.y + HALF_ROW - body.getY());
		}
		return layout;
	}

	/**
	 * Requires: i는 문장 목록의 0부터 센 위치. 앞 문장까지 처리한 상태.
	 * Ensures:  그릴 문장은 문장별 규칙에 따라 처리하고 true, 건너뛸 문장은 false.
	 * Effects:  확대 100% 기준 절대 px 커서와 열린 막대 및 요소 목록을 갱신한다.
	 */
	private boolean drawStatement(int i, SeqStatement s) {
		switch (s.getType()) {
			case "message":
				lastMessageY = y + HALF_ROW;
				elements[i] = MessageRouter.route("message:" + i, bodies.get(s.getFrom()), bodies.get(s.getTo()),
						s.getFrom().equals(s.getTo()), lastMessageY, s.getLineType(), s.getText());
				y += ROW;
				return true;
			case "activate":
				Rectangle body = bodies.get(s.getParticipant());
				if (body == null) {
					return false;
				}
				Deque<Activation> opened = active.computeIfAbsent(s.getParticipant(), name -> new ArrayDeque<Activation>());
				int top = lastMessageY == null ? y + SHORT_OFFSET : lastMessageY;
				opened.push(new Activation(i, body.getX() + SHORT_OFFSET * opened.size(), top));
				return true;
			case "deactivate":
				Deque<Activation> closing = active.get(s.getParticipant());
				if (closing == null || closing.isEmpty()) {
					return false;
				}
				Activation activation = closing.pop();
				finishActivation(activation, lastMessageY == null ? activation.top : lastMessageY);
				return true;
			default:
				return false;
		}
	}

	/**
	 * Requires: activation은 열린 막대. bottom은 확대 100% 기준 절대 y.
	 * Ensures:  막대의 높이 == max(20, bottom − activation.top), 폭 == 20.
	 * Effects:  elements의 activate 문장 위치에 막대 명세를 넣는다.
	 */
	private void finishActivation(Activation activation, int bottom) {
		int height = Math.max(ACTIVATION_MIN_HEIGHT, bottom - activation.top);
		Rectangle bounds = new Rectangle(activation.x, activation.top, BODY_WIDTH, height);
		elements[activation.index] = new ElementSpec("activation:" + activation.index, ElementId.UMLGeneric, bounds, "bg=#ffffff\nlayer=1", "");
	}

	private static final class Activation {
		private final int index;
		private final int x;
		private final int top;

		private Activation(int index, int x, int top) {
			this.index = index;
			this.x = x;
			this.top = top;
		}
	}
}
