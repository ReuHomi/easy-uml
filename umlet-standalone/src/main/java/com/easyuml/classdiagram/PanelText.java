package com.easyuml.classdiagram;

/**
 * 모델 JSON의 글을 UMLet 패널 글 한 줄로 옮기는 함수 모음. 캔버스 접근 없음.
 * 설계: docs/class/design.md 4절
 */
public final class PanelText {

	private static final String VISIBILITY = "+-#~";

	private PanelText() {}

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
	 *           core[0] ∈ {+,-,#,~}이면 body == escapeQuotes(core[0] + convertGenerics(core[1..])),
	 *           아니면 body == escapeQuotes(convertGenerics(core))
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static String memberLine(String memberText) {
		char last = memberText.charAt(memberText.length() - 1);
		String wrap = last == '$' ? "_" : last == '*' ? "/" : "";
		String core = wrap.isEmpty() ? memberText : memberText.substring(0, memberText.length() - 1).trim();
		String visibility = !core.isEmpty() && VISIBILITY.indexOf(core.charAt(0)) >= 0 ? core.substring(0, 1) : "";
		return wrap + escapeQuotes(visibility + convertGenerics(core.substring(visibility.length()))) + wrap;
	}

	/**
	 * Purpose:  클래스 이름 줄. Mermaid 화면과 같게 굵게 보인다.
	 * Requires: label != null && !label.isEmpty()
	 * Ensures:  generic == null이면 result == "*" + escapeQuotes(label) + "*",
	 *           아니면 result == "*" + escapeQuotes(label + "<" + convertGenerics(generic) + ">") + "*"
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static String nameLine(String label, String generic) {
		String shown = generic == null ? label : label + "<" + convertGenerics(generic) + ">";
		return "*" + escapeQuotes(shown) + "*";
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
