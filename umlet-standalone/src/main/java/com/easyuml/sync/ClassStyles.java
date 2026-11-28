package com.easyuml.sync;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.easyuml.classdiagram.ClassColors;
import com.easyuml.classdiagram.ColorText;
import com.easyuml.parser.model.StyleRule;

/**
 * 캔버스에서 바꾼 클래스 색을 Mermaid 표준 `style` 줄로 되쓴다. 코드창과 캔버스는 직접 바꾸지 않는다.
 * 색 결과는 class 영역의 ClassColors(코드 순서, 속성마다 마지막 값)로 확인한다.
 */
public final class ClassStyles {

	/** 배경. UMLet `bg=`에 해당한다(ColorText.colorSettings). */
	public static final String FILL = "fill";
	/** 테두리·글자. UMLet `fg=`에 해당한다. */
	public static final String STROKE = "stroke";

	private static final Pattern HEX = Pattern.compile("#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6})");
	private static final Pattern NAME = Pattern.compile("[A-Za-z][A-Za-z_]*");
	private static final Pattern STYLE_TEXT = Pattern.compile("^(style\\s+\\S+)(\\s+)(.*)$", Pattern.DOTALL);
	/** 문법의 style 대상 토큰 ALPHA(`\w+`, ASCII). mermaid-bridge/grammar/patched/classDiagram.jison의 styleStatement */
	private static final Pattern STYLE_TARGET = Pattern.compile("[A-Za-z0-9_]+");
	/** ALPHA와 길이가 같아 앞 규칙이 먼저 가져가는 낱말. 같은 문법 파일의 어휘 규칙(`"style"`, `"call"[\s]+`, `\s*o` 등) */
	private static final Set<String> NOT_STYLE_TARGETS = new HashSet<String>(Arrays.asList("style", "classDef", "classDiagram", "namespace", "class",
			"cssClass", "callback", "link", "click", "note", "href", "call", "_self", "_blank", "_parent", "_top", "o"));

	private ClassStyles() {}

	/** 되쓴 결과. 원하는 색이 되지 않은 속성(예: classDef가 준 색을 기본으로 되돌림)은 missed에 남는다. */
	public static final class Result {
		private final String source;
		private final Map<String, Set<String>> missed;

		Result(String source, Map<String, Set<String>> missed) {
			this.source = source;
			this.missed = missed;
		}

		public String getSource() {
			return source;
		}

		/** Ensures: 클래스 이름 → 코드에 적지 못한 속성(FILL, STROKE). 모두 적었으면 빈 맵 */
		public Map<String, Set<String>> getMissed() {
			return missed;
		}
	}

	/**
	 * Purpose:  UMLet 색 설정 값(`bg=`·`fg=`의 값)을 Mermaid `style`의 CSS 색으로 옮긴다.
	 *           UMLet 색 이름(RED, DARK_GRAY 등)은 CSS 이름(red, darkgray)으로 적는다.
	 * Requires: 없음
	 * Ensures:  umletColor == null(기본 색)이면 result == null
	 *           && `#` + 16진 3·6자리이면 result == 소문자로 바꾼 값
	 *           && 영문자로 시작하고 영문자·`_`만 있으면 result == `_`를 빼고 소문자로 바꾼 값
	 *           && ColorText.toUmletColor(result)는 UMLet에서 umletColor와 같은 색이다(색 이름은 대소문자 무시)
	 *           && 그 밖(쉼표·공백·`;` 등이 든 값)이면 IllegalArgumentException
	 * Effects:  없음
	 */
	public static String toMermaidColor(String umletColor) {
		if (umletColor == null) {
			return null;
		}
		String value = umletColor.trim();
		if (HEX.matcher(value).matches()) {
			return value.toLowerCase(Locale.ROOT);
		}
		if (NAME.matcher(value).matches()) {
			return value.replace("_", "").toLowerCase(Locale.ROOT);
		}
		throw new IllegalArgumentException("Mermaid 색으로 적을 수 없는 값: " + umletColor);
	}

	/**
	 * Purpose:  클래스마다 바꾼 색을 `style` 줄에 적는다. 그 클래스의 마지막 `style` 줄을 고쳐서 색이 되면 그렇게 하고,
	 *           뒤의 classDef 등에 가려지면 마지막 `style`·`classDef` 문장 다음 줄에 새 `style` 줄을 더한다.
	 *           기본 색으로 되돌리면 그 클래스의 모든 `style` 문장에서 그 속성을 빼고, 속성이 없어진 문장은 지운다.
	 *           이름이 `style` 대상으로 해석되지 않으면(예: 한글 `동물`, #106 A3) 새 `style` 줄을 쓰지 않고 missed로 돌려준다.
	 * Requires: source != null && 줄바꿈은 LF
	 *           && styles == source를 해석한 결과의 styles (range의 offset은 source 기준 UTF-16, 끝 미포함)
	 *           && edits: 클래스 이름 → (FILL|STROKE → CSS 색, null이면 기본 색으로 되돌림). 빠진 속성은 그대로 둠
	 *           && CSS 색은 toMermaidColor의 결과 형식
	 * Ensures:  쓴 문장의 range 원문이 rule.text와 다르면(원문이 해석 뒤에 바뀜) IllegalStateException
	 *           && ClassColors.resolve(result를 해석한 styles)에서 ∀ 이름 n, 속성 p ∉ missed[n]:
	 *              edits[n][p] != null이면 그 색 == ColorText.toUmletColor(edits[n][p]), null이면 그 색이 없다
	 *           && 새로 더한 `style` 줄의 대상 n은 isStyleTarget(n)
	 *           && 이어진 여러 줄을 지워도 줄바꿈 하나를 두 번 지우지 않는다(#106 A4)
	 *           && edits에 없는 클래스의 색과 그 밖의 원문 줄은 그대로
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Result write(String source, List<StyleRule> styles, Map<String, Map<String, String>> edits) {
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(styles, "styles");
		Objects.requireNonNull(edits, "edits");
		if (source.indexOf('\r') >= 0) {
			throw new IllegalArgumentException("줄바꿈은 LF를 사용해야 합니다.");
		}

		Map<Integer, String> newTexts = new HashMap<Integer, String>();
		List<String> appended = new ArrayList<String>();
		Map<String, Set<String>> missed = new LinkedHashMap<String, Set<String>>();

		for (Map.Entry<String, Map<String, String>> edit : edits.entrySet()) {
			String name = edit.getKey();
			Map<String, String> props = edit.getValue();
			if (props.isEmpty()) {
				continue;
			}
			List<Integer> own = new ArrayList<Integer>();
			for (int i = 0; i < styles.size(); i++) {
				if ("style".equals(styles.get(i).getKind()) && styles.get(i).getTargets().contains(name)) {
					own.add(i);
				}
			}
			boolean sets = false;
			for (String value : props.values()) {
				sets |= value != null;
			}
			// 기본 색으로 되돌린 속성은 이 클래스의 모든 style 문장에서 뺀다
			Map<Integer, String> removals = new HashMap<Integer, String>();
			for (int i : own) {
				String text = styles.get(i).getText();
				for (Map.Entry<String, String> p : props.entrySet()) {
					if (p.getValue() == null) {
						text = withProperty(text, p.getKey(), null);
					}
				}
				if (!text.equals(styles.get(i).getText())) {
					removals.put(i, text);
				}
			}

			Map<Integer, String> inPlace = new HashMap<Integer, String>(removals);
			Set<String> notDone = null; // null: 아직 시도하지 않음
			String added = null;
			if (!sets) {
				notDone = unmet(name, props, simulate(styles, inPlace, null));
			}
			else if (!own.isEmpty()) {
				// 마지막 style 문장을 고쳐 본다
				int last = own.get(own.size() - 1);
				String text = inPlace.containsKey(last) ? inPlace.get(last) : styles.get(last).getText();
				for (Map.Entry<String, String> p : props.entrySet()) {
					if (p.getValue() != null) {
						text = withProperty(text, p.getKey(), p.getValue());
					}
				}
				inPlace.put(last, text);
				notDone = unmet(name, props, simulate(styles, inPlace, null));
			}
			if ((notDone == null || containsSet(notDone, props)) && !isStyleTarget(name)) {
				// 새 style 줄이 필요하지만 문법이 이 이름을 대상으로 받지 않는다: 코드를 깨지 않도록 쓰지 않는다(#106 A3)
				inPlace = removals;
				notDone = unmet(name, props, simulate(styles, inPlace, null));
			}
			else if (notDone == null || containsSet(notDone, props)) {
				// 고친 자리 뒤의 classDef에 가려지거나 style 줄이 없다: 맨 뒤에 새 style 줄을 더한다
				StringBuilder line = new StringBuilder("style ").append(name).append(' ');
				boolean first = true;
				for (Map.Entry<String, String> p : props.entrySet()) {
					if (p.getValue() != null) {
						line.append(first ? "" : ",").append(p.getKey()).append(':').append(p.getValue());
						first = false;
					}
				}
				added = line.toString();
				inPlace = removals;
				notDone = unmet(name, props, simulate(styles, inPlace, added));
			}
			newTexts.putAll(inPlace);
			if (added != null) {
				appended.add(added);
			}
			if (!notDone.isEmpty()) {
				missed.put(name, notDone);
			}
		}

		for (int i : newTexts.keySet()) {
			requireSameText(source, styles.get(i));
		}
		return new Result(applyText(source, styles, newTexts, appended), missed);
	}

	/**
	 * Purpose:  `style Dog fill:#f9f,stroke:#333`의 속성 하나를 바꾸거나 뺀다. 다른 속성의 글은 그대로 둔다.
	 * Requires: text는 style 문장 원문 && key는 CSS 속성 이름
	 * Ensures:  value != null이면 key 항목이 하나만 남고 그 값 == value(첫 key 자리, 없으면 맨 끝에 더함)
	 *           && value == null이면 key 항목이 모두 빠진다. 남은 항목이 없으면 result의 속성 부분은 빈 글이다
	 *           && 다른 항목의 글과 순서는 그대로
	 * Effects:  없음
	 */
	static String withProperty(String text, String key, String value) {
		Matcher m = STYLE_TEXT.matcher(text.trim());
		String head = m.matches() ? m.group(1) : text.trim();
		String space = m.matches() ? m.group(2) : " ";
		String props = m.matches() ? m.group(3) : "";
		List<String> items = new ArrayList<String>();
		boolean placed = false;
		if (!props.trim().isEmpty()) {
			for (String item : props.split(",", -1)) {
				int colon = item.indexOf(':');
				String itemKey = colon < 0 ? item.trim() : item.substring(0, colon).trim();
				if (itemKey.equals(key)) {
					if (value != null && !placed) {
						String lead = item.substring(0, item.length() - item.replaceAll("^\\s+", "").length());
						items.add(lead + key + ":" + value);
						placed = true;
					}
				}
				else {
					items.add(item);
				}
			}
		}
		if (value != null && !placed) {
			items.add(key + ":" + value);
		}
		String joined = String.join(",", items);
		return joined.trim().isEmpty() ? head : head + space + joined;
	}

	/**
	 * Purpose:  `style 이름 ...` 줄의 이름 자리에 쓸 수 있는지. 브리지 문법은 ALPHA(`\w+`, ASCII)만 받고,
	 *           같은 길이로 맞는 예약어는 앞 어휘 규칙이 가져가므로 해석이 실패한다(#106 A3). 한글 대상 지원은 #111 C1
	 * Requires: name != null
	 * Ensures:  result == name이 [A-Za-z0-9_]+에 맞고 NOT_STYLE_TARGETS에 없음
	 * Effects:  없음
	 */
	static boolean isStyleTarget(String name) {
		return STYLE_TARGET.matcher(name).matches() && !NOT_STYLE_TARGETS.contains(name);
	}

	/** Ensures: text가 속성 없는 `style 이름`이면 true */
	private static boolean isEmptyStyle(String text) {
		return !STYLE_TEXT.matcher(text.trim()).matches() || STYLE_TEXT.matcher(text.trim()).replaceAll("$3").trim().isEmpty();
	}

	private static boolean containsSet(Set<String> notDone, Map<String, String> props) {
		for (String key : notDone) {
			if (props.get(key) != null) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Requires: styles는 코드 순서 && changed: 고친 문장의 새 글(빈 style은 지운 것으로 봄) && added: 맨 끝에 더한 style 문장, 없으면 null
	 * Ensures:  result == ClassColors.resolve(그렇게 고친 문장 목록)
	 * Effects:  없음
	 */
	private static Map<String, List<String>> simulate(List<StyleRule> styles, Map<Integer, String> changed, String added) {
		List<StyleRule> rules = new ArrayList<StyleRule>();
		for (int i = 0; i < styles.size(); i++) {
			StyleRule rule = styles.get(i);
			if (changed.containsKey(i)) {
				String text = changed.get(i);
				if (!isEmptyStyle(text)) {
					rules.add(new StyleRule(rule.getKind(), rule.getTargets(), rule.getStyleName(), text, rule.getRange()));
				}
			}
			else {
				rules.add(rule);
			}
		}
		if (added != null) {
			String target = added.trim().split("\\s+")[1];
			rules.add(new StyleRule("style", Collections.singletonList(target), added, null));
		}
		return ClassColors.resolve(rules);
	}

	/** Ensures: props 중 resolved에서 name의 색이 원하는 값이 아닌 속성들 */
	private static Set<String> unmet(String name, Map<String, String> props, Map<String, List<String>> resolved) {
		Map<String, String> now = new HashMap<String, String>();
		List<String> lines = resolved.get(name);
		if (lines != null) {
			for (String line : lines) {
				now.put(line.startsWith("bg=") ? FILL : STROKE, line.substring(3));
			}
		}
		Set<String> result = new LinkedHashSet<String>();
		for (Map.Entry<String, String> p : props.entrySet()) {
			String want = p.getValue() == null ? null : ColorText.toUmletColor(p.getValue());
			if (!Objects.equals(want, now.get(p.getKey()))) {
				result.add(p.getKey());
			}
		}
		return result;
	}

	private static void requireSameText(String source, StyleRule rule) {
		int start = rule.getRange().getStart().getOffset();
		int end = rule.getRange().getEnd().getOffset();
		if (start < 0 || end > source.length() || start > end || !source.substring(start, end).equals(rule.getText())) {
			throw new IllegalStateException("코드가 해석한 글과 달라 style 줄을 고치지 못했다: " + rule.getText());
		}
	}

	/**
	 * Requires: changed의 문장은 requireSameText를 통과함 && styles는 source를 해석한 결과
	 * Ensures:  changed의 각 문장 range를 새 글로 바꾼다. 새 글이 빈 style이면 문장을 지우고,
	 *           그 줄에 그 문장만 있으면 줄째 지운다.
	 *           added가 있으면 마지막 style·classDef 문장의 줄 다음(그 줄을 지웠으면 그 자리)에 같은 들여쓰기로 한 줄씩 더한다.
	 *           그런 문장이 없으면 마지막 비어 있지 않은 줄 다음에 더한다. 그 밖의 글자는 그대로
	 * Effects:  없음
	 */
	private static String applyText(String source, List<StyleRule> styles, Map<Integer, String> changed, List<String> added) {
		List<int[]> spans = new ArrayList<int[]>(); // {start, end, 바꿀 글의 번호}
		List<String> replacements = new ArrayList<String>();

		int anchor = -1;
		for (int i = 0; i < styles.size(); i++) {
			String kind = styles.get(i).getKind();
			if ("style".equals(kind) || "classDef".equals(kind)) {
				anchor = i;
			}
		}
		int insertAt;
		String indent;
		if (anchor >= 0) {
			requireSameText(source, styles.get(anchor));
			int end = styles.get(anchor).getRange().getEnd().getOffset();
			insertAt = lineEnd(source, end);
			indent = indentOf(source, lineStart(source, styles.get(anchor).getRange().getStart().getOffset()));
		}
		else {
			int[] last = lastNonBlankLine(source);
			insertAt = last[1];
			indent = last[2] == 1 ? "" : indentOf(source, last[0]);
		}
		boolean inserted = added.isEmpty();
		List<int[]> deletedLines = new ArrayList<int[]>(); // {줄 시작, 줄 끝(줄바꿈 앞)}

		for (Map.Entry<Integer, String> entry : changed.entrySet()) {
			StyleRule rule = styles.get(entry.getKey());
			int start = rule.getRange().getStart().getOffset();
			int end = rule.getRange().getEnd().getOffset();
			if (!isEmptyStyle(entry.getValue())) {
				spans.add(new int[] { start, end, replacements.size() });
				replacements.add(entry.getValue().trim());
				continue;
			}
			int from = lineStart(source, start);
			int to = lineEnd(source, end);
			boolean wholeLine = source.substring(from, start).trim().isEmpty() && source.substring(end, to).replace(";", "").trim().isEmpty();
			if (!wholeLine) {
				spans.add(new int[] { start, end, replacements.size() });
				replacements.add("");
			}
			else if (!inserted && to == insertAt) {
				spans.add(new int[] { from, to, replacements.size() });
				replacements.add(joinLines(indent, added));
				inserted = true;
			}
			else {
				deletedLines.add(new int[] { from, to });
			}
		}
		for (int[] block : joinAdjacent(deletedLines)) {
			// 줄과 그 줄바꿈을 지운다. 원문 끝까지 이어지면 앞의 줄바꿈을 지운다.
			// 이어진 줄은 한 덩이로 지워야 끝의 두 줄이 같은 줄바꿈을 함께 지우려다 겹치지 않는다(#106 A4)
			spans.add(block[1] < source.length() ? new int[] { block[0], block[1] + 1, replacements.size() } : new int[] { Math.max(0, block[0] - 1), block[1], replacements.size() });
			replacements.add("");
		}
		if (!inserted) {
			spans.add(new int[] { insertAt, insertAt, replacements.size() });
			replacements.add("\n" + joinLines(indent, added));
		}

		Collections.sort(spans, (a, b) -> a[0] != b[0] ? Integer.compare(b[0], a[0]) : Integer.compare(b[1], a[1]));
		StringBuilder result = new StringBuilder(source);
		int limit = Integer.MAX_VALUE;
		for (int[] span : spans) {
			if (span[1] > limit) {
				throw new IllegalStateException("겹치는 style 수정");
			}
			result.replace(span[0], span[1], replacements.get(span[2]));
			limit = span[0];
		}
		return result.toString();
	}

	/**
	 * Requires: lines의 각 항목 == {줄 시작, 줄 끝(줄바꿈 앞)} (원문 offset, 끝 미포함), 서로 다른 줄
	 * Ensures:  result == 줄바꿈 하나로만 떨어진 줄들을 {첫 줄 시작, 마지막 줄 끝}으로 합친 목록(시작 순)
	 * Effects:  없음
	 */
	static List<int[]> joinAdjacent(List<int[]> lines) {
		List<int[]> sorted = new ArrayList<int[]>(lines);
		Collections.sort(sorted, (a, b) -> Integer.compare(a[0], b[0]));
		List<int[]> result = new ArrayList<int[]>();
		for (int[] line : sorted) {
			int[] last = result.isEmpty() ? null : result.get(result.size() - 1);
			if (last != null && line[0] == last[1] + 1) {
				last[1] = line[1];
			}
			else {
				result.add(new int[] { line[0], line[1] });
			}
		}
		return result;
	}

	private static String joinLines(String indent, List<String> lines) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < lines.size(); i++) {
			if (i > 0) {
				sb.append('\n');
			}
			sb.append(indent).append(lines.get(i));
		}
		return sb.toString();
	}

	private static int lineStart(String source, int offset) {
		return source.lastIndexOf('\n', offset - 1) + 1;
	}

	private static int lineEnd(String source, int offset) {
		int newline = source.indexOf('\n', offset);
		return newline < 0 ? source.length() : newline;
	}

	private static String indentOf(String source, int lineStart) {
		int i = lineStart;
		while (i < source.length() && (source.charAt(i) == ' ' || source.charAt(i) == '\t')) {
			i++;
		}
		return source.substring(lineStart, i);
	}

	/** Ensures: {줄 시작, 줄 끝(줄바꿈 앞), 다이어그램 선언 줄이면 1 아니면 0}. 모두 빈 줄이면 원문 끝 */
	private static int[] lastNonBlankLine(String source) {
		int end = source.length();
		while (end > 0) {
			int start = source.lastIndexOf('\n', end - 1) + 1;
			String line = source.substring(start, end);
			if (!line.trim().isEmpty()) {
				boolean header = line.trim().matches("classDiagram(?:-v2)?");
				return new int[] { start, end, header ? 1 : 0 };
			}
			end = Math.max(0, start - 1);
			if (start == 0) {
				break;
			}
		}
		return new int[] { source.length(), source.length(), 1 };
	}
}
