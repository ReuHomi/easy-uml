package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.List;

/**
 * Mermaid 색 문장을 UMLet 색 설정 줄로 옮기는 함수 모음. 캔버스 접근 없음.
 * 설계: docs/class/design.md 5절
 */
public final class ColorText {

	private static final java.util.Map<String, String> UMLET_GRAYS = new java.util.HashMap<String, String>();
	static {
		UMLET_GRAYS.put("darkgray", "dark_gray");
		UMLET_GRAYS.put("darkgrey", "dark_gray");
		UMLET_GRAYS.put("lightgray", "light_gray");
		UMLET_GRAYS.put("lightgrey", "light_gray");
		UMLET_GRAYS.put("grey", "gray");
	}

	private ColorText() {}

	/**
	 * Purpose:  UMLet은 색을 Integer.decode로 읽어 `#f9f`를 `0x000f9f`로 해석한다(ColorOwn.java:41).
	 *           그래서 3자리 16진 색은 6자리로 늘린다.
	 * Requires: color != null
	 * Ensures:  color가 `#` + 16진 3자리이면 result == `#` + 각 자리를 두 번 쓴 6자리(소문자),
	 *           `#` + 16진 6자리이면 result == color의 소문자,
	 *           CSS 회색 이름(darkgray·darkgrey·lightgray·lightgrey·grey, 대소문자 무시)이면
	 *           UMLet 색 이름(dark_gray·light_gray·gray). UMLet은 `_` 없는 이름을 색으로 읽지 못한다(Theme.forString),
	 *           그 밖(색 이름 등)이면 result == color
	 * Effects:  없음
	 */
	public static String toUmletColor(String color) {
		String gray = UMLET_GRAYS.get(color.toLowerCase(java.util.Locale.ROOT));
		if (gray != null) {
			return gray;
		}
		if (isHex(color, 3)) {
			StringBuilder sb = new StringBuilder("#");
			for (int i = 1; i < 4; i++) {
				char c = Character.toLowerCase(color.charAt(i));
				sb.append(c).append(c);
			}
			return sb.toString();
		}
		if (isHex(color, 6)) {
			return color.toLowerCase();
		}
		return color;
	}

	private static boolean isHex(String s, int digits) {
		if (s.length() != digits + 1 || s.charAt(0) != '#') {
			return false;
		}
		for (int i = 1; i < s.length(); i++) {
			if (Character.digit(s.charAt(i), 16) < 0) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Purpose:  Mermaid 속성 목록(`fill:#f9f,stroke:#333,stroke-width:4px`)에서 1차가 쓰는 색만 고른다.
	 * Requires: properties != null
	 * Ensures:  result는 properties를 `,`로 나눈 항목 중 이름(앞뒤 공백 제거)이 `fill`인 것마다
	 *           "bg=" + toUmletColor(값), `stroke`인 것마다 "fg=" + toUmletColor(값)을
	 *           원문 순서대로 담는다. 그 밖의 속성과 `:`가 없는 항목은 빠진다.
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static List<String> colorSettings(String properties) {
		List<String> result = new ArrayList<String>();
		for (String item : properties.split(",")) {
			int colon = item.indexOf(':');
			if (colon < 0) {
				continue;
			}
			String key = item.substring(0, colon).trim();
			String value = toUmletColor(item.substring(colon + 1).trim());
			if (key.equals("fill")) {
				result.add("bg=" + value);
			}
			else if (key.equals("stroke")) {
				result.add("fg=" + value);
			}
		}
		return result;
	}
}
