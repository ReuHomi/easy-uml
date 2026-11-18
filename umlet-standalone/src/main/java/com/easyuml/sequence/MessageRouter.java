package com.easyuml.sequence;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.ElementId;
import com.easyuml.classdiagram.ElementSpec;

/**
 * 메시지 → UMLet Relation (설계 6절).
 */
public final class MessageRouter {

	static final int BODY_WIDTH = 20;
	static final int LINE_OFFSET = 20;
	static final int MARGIN = 10;
	static final int SELF_LOOP_WIDTH = 40;
	static final int SELF_LOOP_HEIGHT = 20;

	private static final Map<String, String> LT = new HashMap<String, String>();

	static {
		LT.put("solid_open", "-");
		LT.put("dotted_open", ".");
		LT.put("solid", "->>>");
		LT.put("dotted", ".>>>");
		LT.put("solid_cross", "-x");
		LT.put("dotted_cross", ".x");
		LT.put("solid_point", "->");
		LT.put("dotted_point", ".>");
		LT.put("bidirectional_solid", "<<<->>>");
		LT.put("bidirectional_dotted", "<<<.>>>");
	}

	private MessageRouter() {}

	/**
	 * Ensures: lineType이 설계 6절 표에 있으면 result == 표의 `lt` 값, 없으면(null, `type_<번호>` 포함) result == "-"
	 * Effects: 없음
	 */
	public static String lt(String lineType) {
		String v = LT.get(lineType);
		return v == null ? "-" : v;
	}

	/**
	 * 메시지 하나의 Relation 명세. 좌표는 모두 확대 100%(grid 10) 기준 px.
	 * Requires: fromBody, toBody는 몸통 bounds(절대 좌표, 폭 20)
	 *           self ⇔ 같은 참여자에게 보내는 메시지 (그때 fromBody == toBody)
	 *           y는 메시지 선의 절대 y
	 * Ensures:  !self ∧ fromBody.x <= toBody.x ⇒ 첫 점 절대 == (fromBody.x + 20, y), 끝 점 절대 == (toBody.x, y)
	 *           !self ∧ fromBody.x > toBody.x  ⇒ 첫 점 절대 == (fromBody.x, y), 끝 점 절대 == (toBody.x + 20, y)
	 *           !self ⇒ bounds == (min(첫.x, 끝.x) − 10, y − 20, |첫.x − 끝.x| + 20, 30)
	 *           self  ⇒ 점 4개 절대 (bx+20, y), (bx+60, y), (bx+60, y+20), (bx+20, y+20), bounds == (bx+10, y−20, 60, 50)
	 *           additionalAttributes의 점은 bounds 왼쪽 위 기준 상대 좌표, "x;y;x;y…" (소수 한 자리)
	 *           panelAttributes == "lt=" + lt(lineType) + (text가 비지 않으면 "\n" + escape(text))
	 * Effects:  없음
	 */
	public static ElementSpec route(String key, Rectangle fromBody, Rectangle toBody, boolean self, int y, String lineType, String text) {
		int[] xs;
		int[] ys;
		Rectangle bounds;
		if (self) {
			int bx = fromBody.getX();
			int right = bx + BODY_WIDTH;
			xs = new int[] { right, right + SELF_LOOP_WIDTH, right + SELF_LOOP_WIDTH, right };
			ys = new int[] { y, y, y + SELF_LOOP_HEIGHT, y + SELF_LOOP_HEIGHT };
			bounds = new Rectangle(right - MARGIN, y - LINE_OFFSET, SELF_LOOP_WIDTH + 2 * MARGIN, LINE_OFFSET + SELF_LOOP_HEIGHT + MARGIN);
		}
		else {
			int sx;
			int ex;
			if (fromBody.getX() <= toBody.getX()) {
				sx = fromBody.getX() + BODY_WIDTH;
				ex = toBody.getX();
			}
			else {
				sx = fromBody.getX();
				ex = toBody.getX() + BODY_WIDTH;
			}
			xs = new int[] { sx, ex };
			ys = new int[] { y, y };
			bounds = new Rectangle(Math.min(sx, ex) - MARGIN, y - LINE_OFFSET, Math.abs(sx - ex) + 2 * MARGIN, LINE_OFFSET + MARGIN);
		}

		StringBuilder points = new StringBuilder();
		for (int i = 0; i < xs.length; i++) {
			if (i > 0) {
				points.append(';');
			}
			points.append(num(xs[i] - bounds.getX())).append(';').append(num(ys[i] - bounds.getY()));
		}

		String panel = "lt=" + lt(lineType);
		String escaped = PanelText.escape(text);
		if (!escaped.isEmpty()) {
			panel += "\n" + escaped;
		}
		return new ElementSpec(key, ElementId.Relation, bounds, panel, points.toString());
	}

	private static String num(int v) {
		return String.format(Locale.ROOT, "%.1f", (double) v);
	}
}
