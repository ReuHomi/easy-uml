package com.easyuml.parser;

import java.util.Objects;
import java.util.stream.Collectors;

import com.easyuml.parser.model.ParseError;
import com.easyuml.parser.model.SourcePos;
import com.easyuml.parser.model.SourceRange;

public final class ErrorText {

	private ErrorText() {}

	/**
	 * Requires: error != null && (source == null || source는 error가 나온 원문)
	 * Ensures:  result == 약속 4절의 화면 문구. 문법 오류에 위치가 있으면
	 *           표시 줄 == range.start.line, 표시 칸 == range.start.col + 1 (둘 다 1부터).
	 *           원문 조각은 range의 끝 미포함 구간이며 source == null이면 쓰지 않는다.
	 * Effects:  없음
	 * Contract: docs/contracts/parser-invocation.md 4절
	 */
	public static String forUser(ParseError error, String source) {
		String message = error.getMessage();
		SourceRange range = error.getRange();
		if (message != null) {
			if (message.startsWith("Parse error")) {
				return syntaxError(error, source);
			}
			if (message.equals("지원하지 않는 다이어그램 종류")) {
				return "첫 줄은 classDiagram 또는 sequenceDiagram이어야 합니다.";
			}
			if (message.startsWith("파서를 시작하지 못했다")) {
				return "파서를 시작하지 못했습니다. Node(22.22.2 이상)가 설치되어 있는지 확인하세요. (" + message + ")";
			}
			if (message.startsWith("파서가 멈췄다") || message.startsWith("파서 응답 시간 초과")) {
				return "파서가 잠시 멈췄습니다. 다음 입력 때 다시 시작합니다.";
			}
		}
		return range == null ? message : range.getStart().getLine() + "번째 줄: " + message;
	}

	private static String syntaxError(ParseError error, String source) {
		SourceRange range = error.getRange();
		String prefix = "";
		if (range != null) {
			SourcePos start = range.getStart();
			prefix = start.getLine() + "번째 줄 " + (start.getCol() + 1) + "칸: ";
		}

		String found = error.getFound();
		String explanation;
		if (found == null || found.equals("EOF")) {
			explanation = "코드가 중간에 끝났습니다.";
		} else {
			String fragment = range != null && source != null ? range.textOf(source) : "";
			explanation = "'" + (fragment.isEmpty() ? found : fragment) + "'을(를) 여기에 쓸 수 없습니다.";
		}

		String expected = error.getExpected().stream()
				.filter(Objects::nonNull)
				.map(ErrorText::expectedWord)
				.filter(Objects::nonNull)
				.distinct()
				.limit(3)
				.collect(Collectors.joining(" 또는 "));
		return prefix + explanation + (expected.isEmpty() ? "" : " 여기에는 " + expected + "이(가) 와야 합니다.");
	}

	private static String expectedWord(String token) {
		switch (token) {
			case "ALPHA":
			case "NUM":
			case "STR":
			case "BQUOTE_STR":
			case "ACTOR":
				return "이름";
			case "NEWLINE":
				return "줄바꿈";
			case "EOF":
				return "코드 끝";
			case "LINE":
				return "'--'";
			case "DOTTED_LINE":
				return "'..'";
			case "AGGREGATION":
			case "EXTENSION":
			case "COMPOSITION":
			case "DEPENDENCY":
			case "LOLLIPOP":
				return "관계 끝 기호(<|, *, o, >, ())";
			case "STRUCT_START":
				return "'{'";
			case "STRUCT_STOP":
				return "'}'";
			case "SOLID_ARROW":
			case "DOTTED_ARROW":
			case "SOLID_OPEN_ARROW":
			case "DOTTED_OPEN_ARROW":
			case "SOLID_CROSS":
			case "DOTTED_CROSS":
			case "SOLID_POINT":
			case "DOTTED_POINT":
				return "화살표(->> 등)";
			case "TXT":
				return "':' 뒤 글";
			case "end":
				return "end";
			default:
				return null;
		}
	}
}
