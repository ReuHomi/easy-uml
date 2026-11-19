package com.easyuml.sequence;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.easyuml.classdiagram.TextMeasurer;
import com.easyuml.parser.model.SeqStatement;

/**
 * 참여자 머리 상자 위치 (설계 7절, 9절).
 */
public final class SequenceLayouter {

	static final int ORIGIN_X = 20;
	static final int HEADER_Y = 20;
	static final int BASE_GAP = 160;
	static final int TEXT_PAD = 40;
	static final int SELF_TEXT_PAD = 60;
	static final int HEADER_GAP_MIN = 20;
	private static final int INSERT_HEADER_GAP = 40;

	private SequenceLayouter() {}

	/**
	 * Requires: names, widths, heights는 같은 길이, 참여자 순서. widths[k]는 20의 배수, heights[k]는 10의 배수
	 *           statements의 message에서 from·to는 names 안에 있음, 순서는 문장 순서
	 *           notes는 statements와 같은 길이, 그릴 note 자리만 크기가 계산되어 있음.
	 *           decided의 점은 머리 상자 왼쪽 위, 정수 (확대 100% 기준 절대 px)
	 * Ensures:  H == max(heights). 모든 머리 상자 높이 == H
	 *           decided에 있는 name ⇒ 머리 상자 (x, y) == decided 값
	 *           decided에 없는 k ⇒ 머리 상자 y == 20, 초기 중심 c[k] == (k == 0 ? 설계 7절 2번의 첫 중심 : c[k−1] + gap[k−1])
	 *           gap은 설계 7절 2번 (처음 값 max(160, 올림10((w[k]+w[k+1])/2 + 20)), 메시지 글 너비와 note 폭으로 문장 순서대로 보정)
	 *           위치가 정해진 참여자가 하나라도 있으면, decided에 없는 참여자의 머리 상자는 다른 모든 머리 상자와
	 *           가로로 40 이상 떨어진다. 간격이 40 미만인 상자가 있으면 그 오른쪽 끝의 최댓값 + 40으로 x를 옮기는 일을 반복한다.
	 *           result[name] == (c − w/2, 머리 상자 y, w, H), 확대 100% 기준 절대 px
	 * Effects:  measurer로 글 너비를 읽는다.
	 */
	public static Map<String, Rectangle> place(List<String> names, int[] widths, int[] heights, List<SeqStatement> statements, SequenceNote[] notes,
			Map<String, Point> decided, TextMeasurer measurer) {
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
		int firstCenter = n == 0 ? ORIGIN_X : ORIGIN_X + widths[0] / 2;
		for (int statement = 0; statement < statements.size(); statement++) {
			SeqStatement s = statements.get(statement);
			SequenceNote note = notes[statement];
			if (note != null) {
				int participant = index.get(note.participants.get(0));
				if ("leftOf".equals(note.placement)) {
					if (participant == 0) {
						firstCenter = Math.max(firstCenter, Grid.up10(note.width + 50));
					}
					else {
						widenForNote(gap, participant - 1, note.width);
					}
				}
				else if ("rightOf".equals(note.placement) && participant < n - 1) {
					widenForNote(gap, participant, note.width);
				}
				continue;
			}
			if (!"message".equals(s.getType())) {
				continue;
			}
			int i = index.get(s.getFrom());
			int j = index.get(s.getTo());
			double tw = textWidth(s.getText(), measurer);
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
		boolean[] placed = new boolean[n];
		boolean hasDecided = false;
		for (int k = 0; k < n; k++) {
			Point d = decided == null ? null : decided.get(names.get(k));
			if (d != null) {
				center[k] = d.getX() + widths[k] / 2;
				headerY[k] = d.getY();
				placed[k] = true;
				hasDecided = true;
			}
		}
		for (int k = 0; k < n; k++) {
			if (!placed[k]) {
				center[k] = k == 0 ? firstCenter : center[k - 1] + gap[k - 1];
				headerY[k] = HEADER_Y;
				if (hasDecided) {
					int halfWidth = widths[k] / 2;
					int x = clearHeaderX(center[k] - halfWidth, widths[k], center, widths, placed);
					center[k] = x + halfWidth;
				}
				placed[k] = true;
			}
		}

		Map<String, Rectangle> headers = new HashMap<String, Rectangle>();
		for (int k = 0; k < n; k++) {
			headers.put(names.get(k), new Rectangle(center[k] - widths[k] / 2, headerY[k], widths[k], headerHeight));
		}
		return headers;
	}

	/**
	 * Requires: k는 gap의 유효한 인덱스, width는 note 폭. 모두 확대 100% 기준 px.
	 * Ensures:  gap[k]는 원래 값과 width + 60의 차이가 양수일 때 그 차이를 올림10한 만큼 커진다.
	 * Effects:  gap[k]를 갱신한다.
	 */
	private static void widenForNote(int[] gap, int k, int width) {
		int deficit = width + 60 - gap[k];
		if (deficit > 0) {
			gap[k] += Grid.up10(deficit);
		}
	}

	/**
	 * Requires: placed[j]이면 center[j]와 widths[j]는 j의 머리 상자 중심과 폭. x는 새 머리 상자 왼쪽 끝.
	 *           좌표는 확대 100% 기준 절대 px.
	 * Ensures:  result >= x, [result, result + width)는 placed[j]인 모든 머리 상자와 가로로 40 이상 떨어짐.
	 * Effects:  없음
	 */
	private static int clearHeaderX(int x, int width, int[] center, int[] widths, boolean[] placed) {
		while (true) {
			long nextX = x;
			for (int j = 0; j < placed.length; j++) {
				if (!placed[j]) {
					continue;
				}
				int left = center[j] - widths[j] / 2;
				long after = (long) left + widths[j] + INSERT_HEADER_GAP;
				if (x < after && left < (long) x + width + INSERT_HEADER_GAP) {
					nextX = Math.max(nextX, after);
				}
			}
			if (nextX == x) {
				return x;
			}
			x = Math.toIntExact(nextX);
		}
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
