package com.easyuml.classdiagram;

/**
 * 상자 패널 글 → 상자 크기. 캔버스 접근 없음.
 * 설계: docs/class/design.md 7절
 */
public final class BoxSizer {

	static final int MIN_WIDTH = 80;
	static final int MIN_HEIGHT = 30;
	/** 손으로 정한 상자 한 변(`%% @size`)의 최댓값. 좌표 합이 int를 넘지 않게 한다. */
	static final int MAX_SIDE = 10000;

	/** UMLet DrawHandler.getDistanceBorderToText(), getDistanceBetweenTextLines(), SeparatorLineFacet.Y_SPACE */
	private static final double BORDER_TO_TEXT = 5;
	private static final double BETWEEN_LINES = 3;
	private static final double SEPARATOR_SPACE = 5;
	/** 글꼴 측정 차이로 UMLet이 줄을 접지 않게 두는 여유 */
	private static final double WIDTH_SLACK = 10;

	private BoxSizer() {}

	/**
	 * Purpose:  UMLet 클래스 상자(valign=top)가 글을 다 보이고 줄을 접지 않는 크기.
	 *           세로는 UMLet TextPrintFacet·SeparatorLineFacet의 줄 위치 계산을 따른다.
	 * Requires: panelText는 ClassTextBuilder.panelText의 결과 && measurer != null
	 * Ensures:  n = 글 줄 수("--"·"bg="·"fg="·"fontsize=" 줄 제외), s = "--" 줄 수, wMax = 글 줄 너비의 최댓값일 때
	 *           result[0] == max(80, ceil10(wMax + 2·5 + 10)),
	 *           result[1] == max(30, ceil10(5 + n·(lineHeight + 3) + 5·s - 3 + 5))
	 *           (result[0]: 너비, result[1]: 높이, 확대 100% 기준 px, 10의 배수)
	 * Effects:  없음
	 */
	public static int[] size(String panelText, TextMeasurer measurer) {
		int textLines = 0;
		int separators = 0;
		double maxWidth = 0;
		for (String line : panelText.split("\n", -1)) {
			if (line.equals("--")) {
				separators++;
			}
			else if (!isSetting(line)) {
				textLines++;
				maxWidth = Math.max(maxWidth, measurer.width(line));
			}
		}
		double width = maxWidth + 2 * BORDER_TO_TEXT + WIDTH_SLACK;
		double height = BORDER_TO_TEXT + textLines * (measurer.lineHeight() + BETWEEN_LINES) + separators * SEPARATOR_SPACE - BETWEEN_LINES + BORDER_TO_TEXT;
		return new int[] { Math.max(MIN_WIDTH, ceil10(width)), Math.max(MIN_HEIGHT, ceil10(height)) };
	}

	private static boolean isSetting(String line) {
		return line.startsWith("bg=") || line.startsWith("fg=") || line.startsWith("fontsize=");
	}

	/**
	 * Requires: 없음
	 * Ensures:  value를 10의 배수로 올린 값. int 범위를 넘으면 그 범위 안의 가장 가까운 10의 배수
	 *           (Integer.MAX_VALUE 쪽 2147483640, Integer.MIN_VALUE 쪽 -2147483640)
	 * Effects:  없음
	 */
	static int ceil10(double value) {
		long tens = (long) Math.ceil(value / 10 - 1e-9);
		long limit = Integer.MAX_VALUE / 10;
		return (int) (Math.max(-limit, Math.min(limit, tens)) * 10);
	}

	/**
	 * Purpose:  손으로 정한 상자 한 변(`%% @size`)을 상자 크기 계산에 쓸 값으로 바꾼다.
	 * Requires: 없음
	 * Ensures:  result == min(ceil10(side), MAX_SIDE) (10의 배수, MAX_SIDE 이하)
	 * Effects:  없음
	 */
	static int manualSide(int side) {
		return Math.min(ceil10(side), MAX_SIDE);
	}
}
