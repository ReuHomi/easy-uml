package com.easyuml.sync;

/**
 * 주석 줄 앞뒤 공백의 규칙을 브리지와 맞춘다(#106 B11). 브리지(mermaid-bridge/src/comments.mjs)는
 * JavaScript `\s`로 주석 줄을 찾고 `trim()`으로 앞뒤 공백을 지운다. 그래서 U+00A0 같은 Unicode 공백으로 들여쓴
 * `%% @layout` 줄도 주석으로 읽는다. Java 정규식의 `\s`는 ASCII 공백만 보므로, 줄 앞뒤의 JavaScript 공백을
 * 같은 길이의 ASCII 공백으로 바꾼 글에 기존 정규식을 맞춘다. 길이가 같으므로 맞춘 자리(start·end)는 원문에서도 같다.
 */
final class CommentSpace {

	private CommentSpace() {}

	/**
	 * Requires: 없음
	 * Ensures:  result == c가 JavaScript `\s`(ECMAScript WhiteSpace·LineTerminator)에 드는 글자.
	 *           Java Character.isWhitespace와 달리 U+00A0·U+2007·U+202F·U+FEFF를 넣는다
	 * Effects:  없음
	 */
	static boolean isSpace(char c) {
		switch (c) {
			case '\t':
			case '\n':
			case '\u000B':
			case '\f':
			case '\r':
			case ' ':
			case '\u00A0':
			case '\u1680':
			case '\u2028':
			case '\u2029':
			case '\u202F':
			case '\u205F':
			case '\u3000':
			case '\uFEFF':
				return true;
			default:
				return c >= '\u2000' && c <= '\u200A';
		}
	}

	/**
	 * Purpose:  `%% @layout` 등 주석 정규식에 넣기 전에 줄 앞뒤 공백을 브리지 기준으로 맞춘다.
	 * Requires: line != null
	 * Ensures:  result.length() == line.length()
	 *           && 줄 앞에서 이어지는 isSpace 글자와 줄 끝에서 이어지는 isSpace 글자 중 ASCII가 아닌 것은 ' '
	 *           && 그 밖의 글자(줄 가운데의 U+00A0 포함)는 그대로
	 *           && 바꿀 글자가 없으면 result == line(같은 객체)
	 * Effects:  없음
	 */
	static String edgesToAscii(String line) {
		int n = line.length();
		int start = 0;
		while (start < n && isSpace(line.charAt(start))) {
			start++;
		}
		int end = n;
		while (end > start && isSpace(line.charAt(end - 1))) {
			end--;
		}
		if (!hasNonAscii(line, 0, start) && !hasNonAscii(line, end, n)) {
			return line;
		}
		char[] chars = line.toCharArray();
		for (int i = 0; i < n; i++) {
			if ((i < start || i >= end) && chars[i] > 0x7F) {
				chars[i] = ' ';
			}
		}
		return new String(chars);
	}

	private static boolean hasNonAscii(String line, int from, int to) {
		for (int i = from; i < to; i++) {
			if (line.charAt(i) > 0x7F) {
				return true;
			}
		}
		return false;
	}
}
