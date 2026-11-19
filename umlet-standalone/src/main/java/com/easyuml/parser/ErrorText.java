package com.easyuml.parser;

import java.util.Objects;
import java.util.stream.Collectors;

import com.easyuml.parser.model.ParseError;
import com.easyuml.parser.model.SourcePos;
import com.easyuml.parser.model.SourceRange;

public final class ErrorText {

	private ErrorText() {}

	/**
	 * Purpose:  코드창 상태 줄에 보일 한국어 안내를 만든다.
	 *           range는 틀린 낱말이 아니라 그 바로 앞 낱말을 가리킨다(진짜 파서 직접 확인 결과).
	 *           그래서 문법 오류는 "'<앞 낱말>' 다음에 <기대 낱말><조사> 와야 합니다." 꼴로 안내한다.
	 * Requires: error != null && (source == null || source는 error가 나온 원문)
	 * Ensures:  result == 아래 규칙 중 위에서부터 처음 맞는 것의 문구.
	 *           1. message가 "Parse error"로 시작: 앞부분 + [끝남 문장 + " "] + 안내 문장
	 *              앞부분 == (range != null ? range.start.line + "번째 줄 " + (range.start.col + 1) + "칸: " : "")
	 *                (줄은 1부터, 칸은 0부터 받아 1부터로 보임)
	 *              끝남 문장 == "코드가 중간에 끝났습니다." (found == null || found가 "EOF"로 시작할 때만)
	 *              조각 == (range != null && source != null && range.textOf(source)가 비지 않음
	 *                       ? range.textOf(source) (끝 미포함 구간)
	 *                       : (끝남 ? null : found)). 끝남이면 found를 조각으로 쓰지 않는다
	 *              목록 == expected를 말 바꾸기 표로 바꾸고, 표에 없는 낱말은 버리고, 중복을 뺀 앞 3개를 " 또는 "로 이음
	 *              조사 == 목록의 마지막 글자가 받침 있는 한글이면 "이", 받침 없는 한글이면 "가", 그 밖이면 "이(가)"
	 *              안내 문장 == 조각 있음, 목록 있음: "'<조각>' 다음에 <목록><조사> 와야 합니다."
	 *                          조각 있음, 목록 없음: "'<조각>' 다음을 이해하지 못했습니다."
	 *                          조각 없음, 목록 있음: "여기에는 <목록><조사> 와야 합니다."
	 *                          조각 없음, 목록 없음: "이 부분을 이해하지 못했습니다."
	 *           2. message == "지원하지 않는 다이어그램 종류": "첫 줄은 classDiagram 또는 sequenceDiagram이어야 합니다."
	 *           3. message가 "파서를 시작하지 못했다"로 시작: 안내 + " (" + message + ")"
	 *           4. message가 "파서가 멈췄다" 또는 "파서 응답 시간 초과"로 시작: "파서가 잠시 멈췄습니다. 다음 입력 때 다시 시작합니다."
	 *           5. 그 밖: (range != null ? range.start.line + "번째 줄: " + message : message)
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
		boolean ended = found == null || found.startsWith("EOF");

		String fragment = ended ? null : found;
		if (range != null && source != null) {
			String text = range.textOf(source);
			if (!text.isEmpty()) {
				fragment = text;
			}
		}

		String expected = error.getExpected().stream()
				.filter(Objects::nonNull)
				.map(ErrorText::expectedWord)
				.filter(Objects::nonNull)
				.distinct()
				.limit(3)
				.collect(Collectors.joining(" 또는 "));

		String guide;
		if (fragment != null) {
			guide = expected.isEmpty() ? "'" + fragment + "' 다음을 이해하지 못했습니다."
					: "'" + fragment + "' 다음에 " + expected + subjectParticle(expected) + " 와야 합니다.";
		} else {
			guide = expected.isEmpty() ? "이 부분을 이해하지 못했습니다." : "여기에는 " + expected + subjectParticle(expected) + " 와야 합니다.";
		}
		return prefix + (ended ? "코드가 중간에 끝났습니다. " : "") + guide;
	}

	/**
	 * Requires: word != null && !word.isEmpty()
	 * Ensures:  c == word의 마지막 글자일 때
	 *           ('가' <= c <= '힣' && (c - '가') % 28 != 0) ==> result == "이"
	 *           ('가' <= c <= '힣' && (c - '가') % 28 == 0) ==> result == "가"
	 *           그 밖 ==> result == "이(가)"
	 * Effects:  없음
	 */
	static String subjectParticle(String word) {
		char last = word.charAt(word.length() - 1);
		if (last < '\uAC00' || last > '\uD7A3') {
			return "이(가)";
		}
		return (last - '\uAC00') % 28 == 0 ? "가" : "이";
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
			case "MEMBER":
				return "멤버";
			default:
				return null;
		}
	}
}
