package com.easyuml.sync;

import java.util.LinkedHashMap;
import java.util.Map;

import com.baselet.control.basics.geom.Point;

/**
 * 캔버스에서 사람이 옮긴 상자를 찾아 배치 주석으로 바꾼다.
 * 캔버스와 코드창은 직접 바꾸지 않는다. 화면 연결은 app 호출부가 맡는다.
 */
public final class CanvasMoves {

	static final String CLASS_PREFIX = "class:";
	static final String PARTICIPANT_PREFIX = "participant:";
	private static final int DEFAULT_GRID = 10;

	private CanvasMoves() {}

	/**
	 * Purpose:  요소 명세 key에서 배치 주석에 적을 이름을 꺼낸다. 위치를 적는 요소는 클래스 상자와 시퀀스 머리 상자뿐이다.
	 * Requires: 없음
	 * Ensures:  key == "class:" + n 또는 "participant:" + n 이고 n이 비어 있지 않고 공백이 없으면 result == n
	 *           && 그 밖(null, "relation:", "lifeline:", "message:" 등)은 result == null
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static String layoutName(String key) {
		if (key == null) {
			return null;
		}
		String name;
		if (key.startsWith(CLASS_PREFIX)) {
			name = key.substring(CLASS_PREFIX.length());
		}
		else if (key.startsWith(PARTICIPANT_PREFIX)) {
			name = key.substring(PARTICIPANT_PREFIX.length());
		}
		else {
			return null;
		}
		if (name.isEmpty() || !name.equals(name.replaceAll("\\s", ""))) {
			return null;
		}
		return name;
	}

	/**
	 * Purpose:  화면에 보이는 상자 위치를 배치 주석 좌표로 바꾼다.
	 * Requires: gridSize > 0
	 *           && (localX, localY) == 상자 왼쪽 위, 현재 확대 배율의 DrawPanel 안 px
	 *           && (originX, originY) == DrawPanel.getOriginAtDefaultZoom() (확대 100% 기준 px)
	 * Ensures:  result == (round(localX · 10 / gridSize) + originX, round(localY · 10 / gridSize) + originY)
	 *           && result는 상자 왼쪽 위, 확대 100%(grid 10) 기준 절대 px
	 *           && gridSize == 10이면 result == (localX + originX, localY + originY)
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Point toLayoutPoint(int localX, int localY, int gridSize, int originX, int originY) {
		if (gridSize <= 0) {
			throw new IllegalArgumentException("gridSize는 양수여야 한다: " + gridSize);
		}
		return new Point(scale(localX, gridSize) + originX, scale(localY, gridSize) + originY);
	}

	/**
	 * Purpose:  직전 위치와 지금 위치를 비교해 사람이 옮긴 상자만 고른다.
	 * Requires: before != null && after != null
	 *           && 두 맵의 값은 상자 왼쪽 위, 확대 100% 기준 절대 px
	 * Ensures:  result의 key == { n ∈ after | n ∈ before && after[n] ≠ before[n] } (after 순서)
	 *           && result[n] == after[n]
	 *           && before에 없는 이름(방금 새로 그려진 상자)은 result에 없다
	 * Effects:  없음
	 */
	public static Map<String, Point> moved(Map<String, Point> before, Map<String, Point> after) {
		Map<String, Point> result = new LinkedHashMap<String, Point>();
		for (Map.Entry<String, Point> entry : after.entrySet()) {
			Point old = before.get(entry.getKey());
			Point now = entry.getValue();
			if (old != null && now != null && (old.getX() != now.getX() || old.getY() != now.getY())) {
				result.put(entry.getKey(), now);
			}
		}
		return result;
	}

	/**
	 * Purpose:  옮긴 상자들의 위치를 원문 배치 주석에 차례로 기록한다.
	 * Requires: source != null && 줄바꿈은 LF && moves != null
	 *           && moves의 key는 공백 없는 모델 이름, 값은 상자 왼쪽 위, 확대 100% 기준 절대 px
	 *           && moves가 비어 있지 않고 원문에 배치 주석이 없으면 다이어그램 선언 줄이 존재
	 * Ensures:  ∀ n ∈ moves: LayoutComments.readSource(result)[n] == moves[n]
	 *           && moves가 비어 있으면 result == source
	 *           && 그 밖의 원문 줄은 LayoutComments.write 규칙대로 보존
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static String writeAll(String source, Map<String, Point> moves) {
		String result = source;
		for (Map.Entry<String, Point> entry : moves.entrySet()) {
			result = LayoutComments.write(result, entry.getKey(), entry.getValue());
		}
		return result;
	}

	private static int scale(int value, int gridSize) {
		if (gridSize == DEFAULT_GRID) {
			return value;
		}
		return (int) Math.round((double) value * DEFAULT_GRID / gridSize);
	}
}
