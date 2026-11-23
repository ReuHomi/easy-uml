package com.easyuml.sequence;

import java.util.regex.Pattern;

/**
 * 사용자 글이 UMLet 패널 글의 설정·서식으로 읽히지 않게 막는다.
 */
final class PanelText {

	private static final Pattern KEY_VALUE = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*=");
	private static final String[] FORMAT_MARKERS = { "_", "*", "/" };

	private PanelText() {}

	/**
	 * Requires: text != null && name은 모델의 참여자 이름.
	 * Ensures: name에 공백이 있으면 result == text, 그 밖에는 result == text + "\n" + "group=seq-" + name.
	 * Effects: 없음
	 */
	static String withParticipantGroup(String text, String name) {
		if (name.chars().anyMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c))) {
			return text;
		}
		return text + "\ngroup=seq-" + name;
	}

	/**
	 * Purpose:  UMLet은 `<<`·`>>`에만 `\` 이스케이프를 지원한다. 나머지는 줄 앞뒤 공백으로 규칙에 걸리지 않게 한다.
	 * Requires: 없음 (null은 빈 글로 본다)
	 * Ensures:  result의 각 줄은 `키=`, `//`, `--`로 시작하지 않고,
	 *           같은 서식 문자(`_`, `*`, `/`)로 시작하고 끝나지 않으며,
	 *           `\` 없는 `<<`·`>>`를 담지 않는다. 줄 수는 text와 같다.
	 * Effects:  없음
	 */
	static String escape(String text) {
		if (text == null || text.isEmpty()) {
			return "";
		}
		String[] lines = text.replace("\r\n", "\n").split("\n", -1);
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < lines.length; i++) {
			if (i > 0) {
				sb.append('\n');
			}
			sb.append(escapeLine(lines[i]));
		}
		return sb.toString();
	}

	static String escapeLine(String line) {
		String s = line.replace("<<", "\\<<").replace(">>", "\\>>");
		if (s.startsWith("//") || s.startsWith("--") || KEY_VALUE.matcher(s).find()) {
			s = " " + s;
		}
		if (wrappedInFormatMarker(s)) {
			s = s + " ";
		}
		return s;
	}

	/** 줄 전체가 같은 서식 문자(`_`, `*`, `/`)로 시작하고 끝나는가 (UMLet StringStyle.analyzeFormatLabels 조건) */
	private static boolean wrappedInFormatMarker(String s) {
		for (String m : FORMAT_MARKERS) {
			if (s.length() > 2 * m.length() && s.startsWith(m) && s.endsWith(m)) {
				return true;
			}
		}
		return false;
	}
}