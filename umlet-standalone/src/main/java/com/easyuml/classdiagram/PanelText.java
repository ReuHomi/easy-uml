package com.easyuml.classdiagram;

import java.util.regex.Pattern;

/**
 * 모델 JSON의 글을 UMLet 패널 글 한 줄로 옮기는 함수 모음. 캔버스 접근 없음.
 * 설계: docs/class/design.md 4절
 */
public final class PanelText {

	private static final String VISIBILITY = "+-#~";
	/** UMLet이 설정으로 읽는 줄 모양(KeyValueFacet: `키=`로 시작) */
	private static final Pattern KEY_VALUE = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*=");
	/** UMLet StringStyle.analyzeFormatLabels가 줄 양끝에서 떼는 서식 문자 */
	private static final String[] FORMAT_MARKERS = { "_", "*", "/" };

	private PanelText() {}

	/**
	 * Purpose:  사용자 글 한 줄이 UMLet 설정(`bg=`, `lt=` 등), 주석(`//`), 구분선(`--`)으로 읽히지 않게 한다.
	 *           UMLet은 이 경우의 이스케이프가 없고 줄을 trim하지 않으므로 앞에 공백 하나를 둔다(sequence 영역과 같은 방법).
	 * Requires: line != null && line에 줄바꿈 없음
	 * Ensures:  line이 `키=`(키: 영문자·`_`로 시작하는 영숫자·`_`), `//`, `--`로 시작하면 result == " " + line,
	 *           아니면 result == line
	 * Effects:  없음
	 */
	static String guardSetting(String line) {
		if (line.startsWith("//") || line.startsWith("--") || KEY_VALUE.matcher(line).find()) {
			return " " + line;
		}
		return line;
	}

	/**
	 * Purpose:  사용자 글의 양끝 서식 문자가 UMLet에서 굵게·기울임·밑줄로 먹히지 않게 한다.
	 *           analyzeFormatLabels는 양끝이 같은 서식 문자일 때만 떼므로 끝에 공백 하나를 둔다.
	 * Requires: text != null
	 * Ensures:  text가 같은 서식 문자(`_`, `*`, `/`)로 시작하고 끝나며 길이 > 2이면 result == text + " ",
	 *           아니면 result == text
	 * Effects:  없음
	 */
	static String guardFormat(String text) {
		for (String m : FORMAT_MARKERS) {
			if (text.length() > 2 * m.length() && text.startsWith(m) && text.endsWith(m)) {
				return text + " ";
			}
		}
		return text;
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
	 * Requires: memberText != null && memberText == memberText.trim() && !memberText.isEmpty()
	 * Ensures:  memberText가 `$`로 끝나면 result == "_" + body + "_",
	 *           `*`로 끝나면 result == "/" + body + "/", 아니면 result == body.
	 *           core == 끝 표시를 뺀 memberText의 trim,
	 *           core[0] ∈ {+,-,#,~}이면 body == guardFormat(escapeQuotes(core[0] + convertGenerics(core[1..]))),
	 *           아니면 body == guardFormat(escapeQuotes(convertGenerics(core))).
	 *           끝 표시가 없으면 result == guardSetting(body)
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static String memberLine(String memberText) {
		char last = memberText.charAt(memberText.length() - 1);
		String wrap = last == '$' ? "_" : last == '*' ? "/" : "";
		String core = wrap.isEmpty() ? memberText : memberText.substring(0, memberText.length() - 1).trim();
		String visibility = !core.isEmpty() && VISIBILITY.indexOf(core.charAt(0)) >= 0 ? core.substring(0, 1) : "";
		String body = guardFormat(escapeQuotes(visibility + convertGenerics(core.substring(visibility.length()))));
		return wrap.isEmpty() ? guardSetting(body) : wrap + body + wrap;
	}

	/**
	 * Purpose:  클래스 이름 줄. Mermaid 화면과 같게 굵게 보인다.
	 * Requires: label != null && !label.isEmpty()
	 * Ensures:  shown == (generic == null ? label : label + "<" + convertGenerics(generic) + ">"),
	 *           result == "*" + guardFormat(escapeQuotes(shown)) + "*"
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static String nameLine(String label, String generic) {
		String shown = generic == null ? label : label + "<" + convertGenerics(generic) + ">";
		return "*" + guardFormat(escapeQuotes(shown)) + "*";
	}

	/**
	 * Purpose:  연결선 가운데 라벨 한 줄. `lt=..` 같은 라벨이 두 번째 선 종류 설정이 되지 않게 한다.
	 * Requires: label != null && label에 줄바꿈 없음
	 * Ensures:  result == guardSetting(guardFormat(escapeQuotes(label)))
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static String labelLine(String label) {
		return guardSetting(guardFormat(escapeQuotes(label)));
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
