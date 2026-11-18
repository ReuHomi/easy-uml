package com.easyuml.sequence;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.easyuml.classdiagram.TextMeasurer;

/**
 * 머리 상자·몸통 위치와 메시지 y (설계 7절, 9절).
 */
public final class SequenceLayouter {

	static final int ORIGIN_X = 20;
	static final int HEADER_Y = 20;
	static final int BODY_WIDTH = 20;
	static final int BASE_GAP = 160;
	static final int FIRST_MESSAGE_OFFSET = 40;
	static final int MESSAGE_STEP = 40;
	static final int BODY_TAIL = 40;
	static final int TEXT_PAD = 40;
	static final int SELF_TEXT_PAD = 60;
	static final int HEADER_GAP_MIN = 20;

	private SequenceLayouter() {}

	/** 그릴 메시지 하나. from·to는 참여자 name */
	public static final class Message {
		public final String from;
		public final String to;
		public final String text;

		public Message(String from, String to, String text) {
			this.from = from;
			this.to = to;
			this.text = text;
		}
	}

	/** 배치 결과. 모두 절대 좌표, 확대 100%(grid 10) 기준 px */
	public static final class Placement {
		public final Map<String, Rectangle> headers;
		public final Map<String, Rectangle> bodies;
		public final List<Integer> messageYs;

		Placement(Map<String, Rectangle> headers, Map<String, Rectangle> bodies, List<Integer> messageYs) {
			this.headers = Collections.unmodifiableMap(headers);
			this.bodies = Collections.unmodifiableMap(bodies);
			this.messageYs = Collections.unmodifiableList(messageYs);
		}
	}

	/**
	 * Requires: names, widths, heights는 같은 길이, 참여자 순서. widths[k]는 20의 배수, heights[k]는 10의 배수
	 *           messages의 from·to는 names 안에 있음, 순서는 문장 순서
	 *           decided의 점은 머리 상자 왼쪽 위, 정수 (확대 100% 기준 절대 px)
	 * Ensures:  H == max(heights). 모든 머리 상자 높이 == H
	 *           decided에 있는 name ⇒ 머리 상자 (x, y) == decided 값
	 *           decided에 없는 k ⇒ 머리 상자 y == 20, 중심 c[k] == (k == 0 ? 20 + w[0]/2 : c[k−1] + gap[k−1])
	 *           gap은 설계 7절 2번 (처음 값 max(160, 올림10((w[k]+w[k+1])/2 + 20)), 메시지 글 너비로 보정)
	 *           몸통 == (c − 10, 머리 상자 y + H, 20, 바닥 − (머리 상자 y + H))
	 *           B == max(머리 상자 y + H), messageYs[m] == B + 40 + 40·m
	 *           바닥 == (메시지 있음 ? messageYs[마지막] + 40 : B + 40)
	 * Effects:  measurer로 글 너비를 읽는다.
	 */
	public static Placement place(List<String> names, int[] widths, int[] heights, List<Message> messages, Map<String, Point> decided, TextMeasurer measurer) {
		int n = names.size();
		Map<String, Integer> index = new HashMap<String, Integer>();
		for (int k = 0; k < n; k++) {
			index.put(names.get(k), k);
		}

		int headerHeight = 0;
		for (int h : heights) {
			headerHeight = Math.max(headerHeight, h);
		}

		int[] gap = new int[Math.max(0, n - 1)];
		for (int k = 0; k < n - 1; k++) {
			gap[k] = Math.max(BASE_GAP, Grid.up10((widths[k] + widths[k + 1]) / 2.0 + HEADER_GAP_MIN));
		}
		for (Message m : messages) {
			int i = index.get(m.from);
			int j = index.get(m.to);
			double tw = textWidth(m.text, measurer);
			if (i == j) {
				if (i < n - 1) {
					int deficit = Grid.up10(tw + SELF_TEXT_PAD) - gap[i];
					if (deficit > 0) {
						gap[i] += Grid.up10(deficit);
					}
				}
			}
			else {
				int lo = Math.min(i, j);
				int hi = Math.max(i, j);
				int sum = 0;
				for (int k = lo; k < hi; k++) {
					sum += gap[k];
				}
				int deficit = Grid.up10(tw + TEXT_PAD) - sum;
				if (deficit > 0) {
					gap[hi - 1] += Grid.up10(deficit);
				}
			}
		}

		int[] center = new int[n];
		int[] headerY = new int[n];
		for (int k = 0; k < n; k++) {
			Point d = decided == null ? null : decided.get(names.get(k));
			if (d != null) {
				center[k] = d.getX() + widths[k] / 2;
				headerY[k] = d.getY();
			}
			else {
				center[k] = k == 0 ? ORIGIN_X + widths[0] / 2 : center[k - 1] + gap[k - 1];
				headerY[k] = HEADER_Y;
			}
		}

		int base = 0;
		for (int k = 0; k < n; k++) {
			base = Math.max(base, headerY[k] + headerHeight);
		}
		List<Integer> ys = new ArrayList<Integer>();
		for (int m = 0; m < messages.size(); m++) {
			ys.add(base + FIRST_MESSAGE_OFFSET + MESSAGE_STEP * m);
		}
		int bottom = ys.isEmpty() ? base + BODY_TAIL : ys.get(ys.size() - 1) + BODY_TAIL;

		Map<String, Rectangle> headers = new HashMap<String, Rectangle>();
		Map<String, Rectangle> bodies = new HashMap<String, Rectangle>();
		for (int k = 0; k < n; k++) {
			int bodyTop = headerY[k] + headerHeight;
			headers.put(names.get(k), new Rectangle(center[k] - widths[k] / 2, headerY[k], widths[k], headerHeight));
			bodies.put(names.get(k), new Rectangle(center[k] - BODY_WIDTH / 2, bodyTop, BODY_WIDTH, bottom - bodyTop));
		}
		return new Placement(headers, bodies, ys);
	}

	private static double textWidth(String text, TextMeasurer measurer) {
		if (text == null || text.isEmpty()) {
			return 0;
		}
		double w = 0;
		for (String line : text.split("\n", -1)) {
			w = Math.max(w, measurer.width(line));
		}
		return w;
	}
}
