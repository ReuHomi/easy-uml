package com.baselet.control;

import java.util.HashSet;
import java.util.Set;

import com.baselet.control.constants.SharedConstants;
import com.baselet.control.enums.FormatLabels;

public class StringStyle {

	public static final String ESCAPE_CHARACTER = "\\";
	private static final String TEMP_REPLACEMENT = "§$§ä%§%ü/,";

	/**
	 * easy-uml #105 B7: 글 보호 표시(폭 없는 공백 U+200B).
	 * 줄 앞이나 끝에 두면 설정·주석·구분선·서식·화살표 표기로 읽히지 않는다(그런 표기는 모두 줄 양끝을 본다).
	 * analyzeFormatLabels가 서식을 뗀 뒤 양끝에서 하나씩 지우므로 그려지거나 폭에 들어가지 않는다.
	 */
	public static final String TEXT_GUARD = "\u200B";

	private final Set<FormatLabels> format;
	private final String stringWithoutMarkup;

	public StringStyle(Set<FormatLabels> format, String stringWithoutMarkup) {
		super();
		this.format = format;
		this.stringWithoutMarkup = stringWithoutMarkup;
	}

	public static String replaceNotEscaped(String line) {
		line = StringStyle.replaceNotEscaped(line, SharedConstants.LEFT_QUOTATION, "\u00AB");
		line = StringStyle.replaceNotEscaped(line, SharedConstants.RIGHT_QUOTATION, "\u00BB");
		return line;
	}

	/**
	 * this method does not use "complex" regular expressions to avoid problems with compiling to GWT
	 */
	public static String replaceNotEscaped(String s, String old, String replacement) {
		s = s.replace(ESCAPE_CHARACTER + old, TEMP_REPLACEMENT);
		s = s.replace(old, replacement);
		s = s.replace(TEMP_REPLACEMENT, old);
		return s;
	}

	public static StringStyle analyzeFormatLabels(String s) {
		Set<FormatLabels> format = new HashSet<FormatLabels>();
		if (s != null && !s.isEmpty()) {
			// As long as any text format applies the loop continues
			boolean matchFound = true;
			while (matchFound) {
				matchFound = false;
				for (FormatLabels formatLabel : FormatLabels.values()) {
					String markup = formatLabel.getValue();
					if (s.startsWith(markup) && s.endsWith(markup) && s.length() > markup.length() * 2) {
						format.add(formatLabel);
						s = s.substring(markup.length(), s.length() - markup.length());
						matchFound = true;
					}
				}
			}
		}
		return new StringStyle(format, removeGuard(s));
	}

	/**
	 * Purpose:  easy-uml #105 B7. 서식을 뗀 뒤 남은 보호 표시를 지운다. 가운데의 U+200B는 사용자 글이므로 둔다.
	 * Requires: 없음 (s == null 허용)
	 * Ensures:  s == null이면 result == null.
	 *           아니면 result == s에서 맨 앞 TEXT_GUARD 하나와 (남은 글의) 맨 끝 TEXT_GUARD 하나를 있으면 뺀 글
	 * Effects:  없음
	 */
	static String removeGuard(String s) {
		if (s == null) {
			return null;
		}
		if (s.startsWith(TEXT_GUARD)) {
			s = s.substring(TEXT_GUARD.length());
		}
		if (s.endsWith(TEXT_GUARD)) {
			s = s.substring(0, s.length() - TEXT_GUARD.length());
		}
		return s;
	}

	public Set<FormatLabels> getFormat() {
		return format;
	}

	public String getStringWithoutMarkup() {
		return stringWithoutMarkup;
	}

	@Override
	public String toString() {
		return "StringStyle [format=" + format + ", stringWithoutMarkup=" + stringWithoutMarkup + "]";
	}

}
