package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import com.baselet.control.StringStyle;

/**
 * 모델 JSON의 글을 UMLet 패널 글 한 줄로 옮기는 함수 모음. 캔버스 접근 없음.
 * 설계: docs/class/design.md 4절
 */
public final class PanelText {

	private static final String VISIBILITY = "+-#~";
	private static final String GUARD = StringStyle.TEXT_GUARD;
	/** UMLet이 설정으로 읽는 줄 모양(KeyValueFacet 등: `키=`로 시작) */
	private static final Pattern KEY_VALUE = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*=");
	/** 줄 전체가 같을 때 지시문이 되는 글: 구분선(SeparatorLineFacet, TextBeforeFirstSeparatorCollectorFacet), 내부 클래스(InnerClassFacet) */
	private static final List<String> WHOLE_LINE_DIRECTIVES = Arrays.asList("-", "--", "-.", "-..", "{innerclass", "innerclass}");
	/** UMLet StringStyle.analyzeFormatLabels가 줄 양끝에서 떼는 서식 문자 */
	private static final String[] FORMAT_MARKERS = { "_", "*", "/" };
	/** 관계 가운데 글 끝의 화살표 표기(LineDescriptionUtils.replaceArrowsWithUtf8Characters) */
	private static final String[] ARROW_ENDS = { " >", " ^", " v" };
	private static final String ARROW_START = "< ";

	private PanelText() {}

	/**
	 * Purpose:  UMLet이 이 줄을 글이 아니라 설정·주석·구분선·내부 클래스 지시문으로 읽는지 판단한다.
	 * Requires: line != null && line에 줄바꿈 없음
	 * Ensures:  result == (line이 `키=`(키: 영문자·`_`로 시작하는 영숫자·`_`)로 시작
	 *                      || line이 `//`로 시작 || line ∈ WHOLE_LINE_DIRECTIVES)
	 * Effects:  없음
	 */
	static boolean isDirective(String line) {
		return line.startsWith("//") || WHOLE_LINE_DIRECTIVES.contains(line) || KEY_VALUE.matcher(line).find();
	}

	/**
	 * Requires: text != null
	 * Ensures:  result == (text가 같은 서식 문자(`_`, `*`, `/`)로 시작하고 끝나며 길이 > 2)
	 *           (analyzeFormatLabels가 서식으로 떼는 조건)
	 * Effects:  없음
	 */
	static boolean isFormatWrapped(String text) {
		for (String m : FORMAT_MARKERS) {
			if (text.length() > 2 * m.length() && text.startsWith(m) && text.endsWith(m)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Purpose:  사용자 글 body를 서식 wrap으로 감싼 한 줄을 만든다. 그 줄이 지시문이 되거나 body의 양끝이
	 *           서식으로 먹히면 body 앞에 보호 표시(StringStyle.TEXT_GUARD)를 둔다.
	 *           보호 표시는 UMLet이 서식을 뗀 뒤 지우므로 그려지지 않는다(StringStyle.removeGuard).
	 * Requires: wrap ∈ {"", "_", "*", "/"} && body != null && body에 줄바꿈 없음
	 * Ensures:  needs == isDirective(wrap + body + wrap) || isFormatWrapped(body),
	 *           result == wrap + (needs ? GUARD + body : body) + wrap
	 * Effects:  없음
	 */
	static String guardedLine(String wrap, String body) {
		boolean needs = isDirective(wrap + body + wrap) || isFormatWrapped(body);
		return wrap + (needs ? GUARD + body : body) + wrap;
	}

	/**
	 * Purpose:  관계 가운데 글 한 줄. guardedLine에 더해 양끝의 화살표 표기(`< `, ` >`, ` ^`, ` v`)가
	 *           삼각형으로 바뀌지 않게 그 쪽에 보호 표시를 둔다.
	 * Requires: text != null && text에 줄바꿈 없음
	 * Ensures:  g == guardedLine("", text),
	 *           start == (g가 `< `로 시작하면 GUARD 아니면 ""), end == (g가 ARROW_ENDS 중 하나로 끝나면 GUARD 아니면 ""),
	 *           result == start + g + end
	 * Effects:  없음
	 */
	static String guardedLabelLine(String text) {
		String g = guardedLine("", text);
		String start = g.startsWith(ARROW_START) ? GUARD : "";
		String end = "";
		for (String arrow : ARROW_ENDS) {
			if (g.endsWith(arrow)) {
				end = GUARD;
			}
		}
		return start + g + end;
	}

	/**
	 * Purpose:  사용자 글의 `<<`·`>>`가 UMLet에서 «·»로 바뀌지 않게 막는다.
	 *           UMLet은 `\<<`·`\>>`만 이스케이프로 인정한다(StringStyle.replaceNotEscaped).
	 * Requires: text != null
	 * Ensures:  StringStyle.replaceNotEscaped(result) == text
	 *           && result에서 `\`를 뺀 글 == text (앞에 `\`가 붙은 곳은 `<<`·`>>` 앞뿐)
	 * Effects:  없음
	 */
	public static String escapeQuotes(String text) {
		StringBuilder sb = new StringBuilder(text.length() + 8);
		int i = 0;
		while (i < text.length()) {
			if (i + 1 < text.length() && isQuotePair(text.charAt(i), text.charAt(i + 1))) {
				sb.append('\\').append(text.charAt(i)).append(text.charAt(i + 1));
				i += 2;
			}
			else {
				sb.append(text.charAt(i));
				i++;
			}
		}
		return sb.toString();
	}

	private static boolean isQuotePair(char a, char b) {
		return a == b && (a == '<' || a == '>');
	}

	/**
	 * Purpose:  Mermaid 제네릭 표기 `~T~`를 화면 표기 `<T>`로 바꾼다. 중첩(`List~List~int~~`)을 지원한다.
	 *           멤버 맨 앞의 package 가시성 `~`는 구분하지 않으므로, 멤버 글은 memberLine이 가시성을 뗀 뒤 넘긴다.
	 * Requires: text != null
	 * Ensures:  result에 `~`가 없음 (짝이 맞지 않는 마지막 `~`도 `<`로 바뀜)
	 *           && 그 밖의 글자는 순서와 값이 그대로
	 *           && `~`의 짝이 맞으면 result의 `<`·`>` 개수가 같음
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static String convertGenerics(String text) {
		StringBuilder sb = new StringBuilder(text.length());
		int depth = 0;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c != '~') {
				sb.append(c);
				continue;
			}
			boolean closes = depth > 0 && (i + 1 == text.length() || !isIdentifierStart(text.charAt(i + 1)));
			if (closes) {
				sb.append('>');
				depth--;
			}
			else {
				sb.append('<');
				depth++;
			}
		}
		return sb.toString();
	}

	private static boolean isIdentifierStart(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	/**
	 * Purpose:  멤버 글(model-json `members[].text`) 하나를 패널 글 한 줄로 옮긴다.
	 *           끝의 `$`(static)는 밑줄, `*`(abstract)는 기울임으로 바꾼다.
	 *           맨 앞의 가시성 표시(`+ - # ~`)는 제네릭 변환에서 뺀다. `~int count`의 `~`는 package 가시성이다.
	 * Requires: memberText != null && memberText == memberText.trim() && !memberText.isEmpty() && memberText에 줄바꿈 없음
	 * Ensures:  wrap == (memberText가 `$`로 끝나면 "_", `*`로 끝나면 "/", 아니면 ""),
	 *           core == 끝 표시를 뺀 memberText의 trim,
	 *           core[0] ∈ {+,-,#,~}이면 body == escapeQuotes(core[0] + convertGenerics(core[1..])),
	 *           아니면 body == escapeQuotes(convertGenerics(core)),
	 *           result == guardedLine(wrap, body)
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static String memberLine(String memberText) {
		char last = memberText.charAt(memberText.length() - 1);
		String wrap = last == '$' ? "_" : last == '*' ? "/" : "";
		String core = wrap.isEmpty() ? memberText : memberText.substring(0, memberText.length() - 1).trim();
		String visibility = !core.isEmpty() && VISIBILITY.indexOf(core.charAt(0)) >= 0 ? core.substring(0, 1) : "";
		String body = escapeQuotes(visibility + convertGenerics(core.substring(visibility.length())));
		return guardedLine(wrap, body);
	}

	/**
	 * Purpose:  클래스 이름. Mermaid 화면과 같게 굵게 보인다. 여러 줄 라벨은 줄마다 굵게 감싸고 따로 보호한다.
	 * Requires: label != null && !label.isEmpty()
	 * Ensures:  shown == (generic == null ? label : label + "<" + convertGenerics(generic) + ">"),
	 *           shown을 "\n"으로 나눈 줄 s마다 line(s) == (s가 비면 "" 아니면 guardedLine("*", escapeQuotes(s))),
	 *           result == line들을 "\n"으로 이은 것 (줄 수 == shown의 줄 수)
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static String nameLine(String label, String generic) {
		String shown = generic == null ? label : label + "<" + convertGenerics(generic) + ">";
		List<String> lines = new ArrayList<String>();
		for (String s : shown.split("\n", -1)) {
			lines.add(s.isEmpty() ? "" : guardedLine("*", escapeQuotes(s)));
		}
		return String.join("\n", lines);
	}

	/**
	 * Purpose:  연결선 가운데 라벨. `lt=..` 같은 라벨이 두 번째 선 종류 설정이 되거나, 끝 글자가 화살표로 바뀌지 않게 한다.
	 * Requires: label != null
	 * Ensures:  label을 "\n"으로 나눈 줄 s마다 line(s) == guardedLabelLine(escapeQuotes(s)),
	 *           result == line들을 "\n"으로 이은 것 (줄 수 == label의 줄 수)
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static String labelLine(String label) {
		List<String> lines = new ArrayList<String>();
		for (String s : label.split("\n", -1)) {
			lines.add(guardedLabelLine(escapeQuotes(s)));
		}
		return String.join("\n", lines);
	}

	/**
	 * Requires: annotation != null (꺾쇠를 뺀 값, model-json `annotations[]`)
	 * Ensures:  result == "<<" + escapeQuotes(annotation) + ">>"
	 * Effects:  없음
	 */
	public static String annotationLine(String annotation) {
		return "<<" + escapeQuotes(annotation) + ">>";
	}
}
