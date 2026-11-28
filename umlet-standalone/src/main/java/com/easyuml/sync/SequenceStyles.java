package com.easyuml.sync;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.baselet.diagram.draw.helper.theme.Theme.PredefinedColors;
import com.easyuml.classdiagram.ColorText;
import com.easyuml.parser.model.Comment;

/**
 * 캔버스에서 바꾼 시퀀스 요소의 색을 `%% @style <대상> fill:<색>,stroke:<색>` 주석으로 읽고 쓴다.
 * Mermaid 시퀀스 문법에는 style 문장이 없어 주석으로 적는다. 코드창과 캔버스는 직접 바꾸지 않는다.
 * 형식은 docs/contracts/layout-comment.md 9절. 사용법은 docs/sync/canvas-styles.md
 */
public final class SequenceStyles {

	/** 배경. UMLet `bg=`에 해당하며 `fill`로 적는다. */
	public static final String BG = "bg";
	/** 테두리·선·글자. UMLet `fg=`에 해당하며 `stroke`로 적는다. */
	public static final String FG = "fg";

	private static final String[] ASPECTS = { BG, FG };
	private static final String HEAD_PREFIX = "participant:";
	private static final String[] KEY_PREFIXES = { "lifeline:", "message:", "activation:", "frame:", "divider:", "note:" };

	private static final Pattern STYLE = Pattern.compile("^(\\s*%%\\s*@style\\s+)(\\S+)(?:(\\s+)(.*?))?(\\s*)$");
	private static final Pattern LAYOUT = Pattern.compile("^\\s*%%\\s*@layout\\s+\\S+\\s+-?[0-9]+\\s+-?[0-9]+\\s*$");
	private static final Pattern SIZE_OR_FONT = Pattern.compile("^\\s*%%\\s*@(?:size\\s+\\S+\\s+[0-9]+\\s+[0-9]+|font\\s+\\S+\\s+[0-9]+)\\s*$");
	private static final Pattern HEADER = Pattern.compile("^\\s*sequenceDiagram\\s*$");

	private SequenceStyles() {}

	/** 되쓴 결과. 코드에 적지 못한 속성은 missed에 남는다. */
	public static final class Result {
		private final String source;
		private final Map<String, Set<String>> missed;

		Result(String source, Map<String, Set<String>> missed) {
			this.source = source;
			this.missed = Collections.unmodifiableMap(missed);
		}

		public String getSource() {
			return source;
		}

		/** Ensures: 대상 → 코드에 적지 못한 속성(BG, FG). 모두 적었으면 빈 맵 */
		public Map<String, Set<String>> getMissed() {
			return missed;
		}
	}

	/**
	 * Purpose:  변환기 요소 key에서 `%% @style` 줄의 대상을 꺼낸다. 참여자 머리 상자는 이름, 그 밖은 key 그대로다.
	 * Requires: 없음
	 * Ensures:  key == "participant:" + n 이고 n이 비어 있지 않고 공백이 없으면 result == n
	 *           && key가 "lifeline:", "message:", "activation:", "frame:", "divider:", "note:" 중 하나로 시작하고
	 *              그 뒤가 비어 있지 않고 key에 공백이 없으면 result == key
	 *           && 그 밖(null, class 요소, 공백이 있는 이름)은 result == null
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static String targetOf(String key) {
		if (key == null || hasWhitespace(key)) {
			return null;
		}
		if (key.startsWith(HEAD_PREFIX)) {
			return key.length() > HEAD_PREFIX.length() ? key.substring(HEAD_PREFIX.length()) : null;
		}
		for (String prefix : KEY_PREFIXES) {
			if (key.startsWith(prefix)) {
				return key.length() > prefix.length() ? key : null;
			}
		}
		return null;
	}

	/**
	 * Requires: target가 targetOf의 결과 형식(비어 있지 않고 공백 없음)
	 * Ensures:  targetOf(result) == target. target이 요소 key 접두사로 시작하면 result == target, 아니면 "participant:" + target
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static String keyOf(String target) {
		for (String prefix : KEY_PREFIXES) {
			if (target.startsWith(prefix)) {
				return target;
			}
		}
		return HEAD_PREFIX + target;
	}

	/**
	 * Purpose:  대상마다 색이 실제로 바뀌는 속성. 메시지·구분선은 선(fg)만 바뀐다(배경은 그려지지 않는다).
	 * Requires: target != null
	 * Ensures:  target이 "message:" 또는 "divider:"로 시작하면 result == {FG}, 그 밖은 {BG, FG}
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Set<String> aspectsOf(String target) {
		Set<String> result = new LinkedHashSet<String>();
		if (!(target.startsWith("message:") || target.startsWith("divider:"))) {
			result.add(BG);
		}
		result.add(FG);
		return Collections.unmodifiableSet(result);
	}

	/**
	 * Purpose:  파서가 넘긴 주석에서 요소의 색을 읽는다.
	 * Requires: comments != null && 모든 comment.text != null && comments는 원문 줄 순서
	 * Ensures:  result[대상][BG|FG] == 그 대상의 첫 유효한 `%% @style` 줄의 fill·stroke 값을 UMLet 색으로 바꾼 것
	 *              (ColorText.toUmletColor: 3자리 16진은 6자리, CSS 회색 이름은 UMLet 이름)
	 *           && 유효한 줄 == 형식에 맞고 그 대상에 적용되는 속성(aspectsOf)에 UMLet이 읽는 색(isUmletColor) 값이 있는
	 *              fill·stroke가 하나 이상 있는 줄. 한 줄에 읽는 값과 못 읽는 값이 섞이면 읽는 값만 쓴다(#106 B9)
	 *           && 형식에 맞지 않는 줄, 유효한 값이 없는 줄, 같은 대상의 둘째 유효한 줄부터, 적용되지 않는 속성은 결과에 영향을 주지 않음
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Map<String, Map<String, String>> read(List<Comment> comments) {
		Objects.requireNonNull(comments, "comments");
		Map<String, Map<String, String>> result = new LinkedHashMap<String, Map<String, String>>();
		for (Comment comment : comments) {
			addFirst(result, Objects.requireNonNull(comment.getText(), "comment.text"));
		}
		return result;
	}

	/**
	 * Requires: source != null && 줄바꿈은 LF
	 * Ensures:  read(source의 줄을 주석으로 본 목록)과 같다
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Map<String, Map<String, String>> readSource(String source) {
		requireLf(source);
		Map<String, Map<String, String>> result = new LinkedHashMap<String, Map<String, String>>();
		for (String line : source.split("\n", -1)) {
			addFirst(result, line);
		}
		return result;
	}

	/**
	 * Purpose:  대상 → 색을 요소 key → 색으로 바꿔 변환기에 넘긴다.
	 * Requires: colors != null && 대상은 read가 돌려준 형식
	 * Ensures:  result의 key == keyOf(대상) && 값은 그대로
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Map<String, Map<String, String>> byKey(Map<String, Map<String, String>> colors) {
		Map<String, Map<String, String>> result = new LinkedHashMap<String, Map<String, String>>();
		for (Map.Entry<String, Map<String, String>> entry : colors.entrySet()) {
			result.put(keyOf(entry.getKey()), entry.getValue());
		}
		return result;
	}

	/**
	 * Purpose:  바뀐 색을 원문의 `%% @style` 줄에 적는다. 그 대상의 첫 유효한 줄을 고치고, 없으면 새 줄을 더한다.
	 *           값이 null이면 그 속성을 뺀다(기본 색으로 되돌림). 속성이 하나도 남지 않은 줄은 지운다.
	 * Requires: source != null && 줄바꿈은 LF
	 *           && edits[대상][BG|FG] == UMLet 색 값(bg=·fg= 값의 모양), null이면 기본 색으로 되돌림. 빠진 속성은 그대로 둠
	 *           && 대상은 비어 있지 않고 공백이 없음
	 *           && 새 줄을 더해야 하는데 유효한 @layout·@size·@font·@style 줄이 없으면 `sequenceDiagram` 줄이 존재
	 * Ensures:  ∀ 대상 t, 속성 p ∉ missed[t]: readSource(result)[t][p] == ColorText.toUmletColor(toMermaidColor(edits[t][p])),
	 *              edits[t][p] == null이면 readSource(result)[t]에 p가 없다
	 *           && 새 줄 == `%% @style <대상> fill:<색>,stroke:<색>`(있는 속성만, fill 먼저). 위치는
	 *              같은 종류의 마지막 유효한 줄 다음, 없으면 마지막 유효한 @layout·@size·@font 줄 다음, 그것도 없으면 선언 줄 다음
	 *           && 고친 줄은 들여쓰기·`%% @style` 앞뒤 글과 fill·stroke 밖의 속성(예: stroke-width)을 그대로 둔다
	 *           && 값을 Mermaid 색으로 옮길 수 없거나(ClassStyles.toMermaidColor가 거부) 그 대상에 적용되지 않는 속성은
	 *              원문에 적지 않고 missed에 둔다
	 *           && edits가 비면 result.source == source. 그 밖의 원문 글자와 줄바꿈은 그대로
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Result write(String source, Map<String, Map<String, String>> edits) {
		requireLf(source);
		Objects.requireNonNull(edits, "edits");
		List<String> lines = new ArrayList<String>(Arrays.asList(source.split("\n", -1)));
		Map<String, Set<String>> missed = new LinkedHashMap<String, Set<String>>();
		for (Map.Entry<String, Map<String, String>> edit : edits.entrySet()) {
			String target = edit.getKey();
			requireTarget(target);
			Map<String, String> css = new LinkedHashMap<String, String>();
			for (String aspect : ASPECTS) {
				if (!edit.getValue().containsKey(aspect)) {
					continue;
				}
				String value = edit.getValue().get(aspect);
				if (!aspectsOf(target).contains(aspect)) {
					addMissed(missed, target, aspect);
					continue;
				}
				try {
					css.put(BG.equals(aspect) ? ClassStyles.FILL : ClassStyles.STROKE, value == null ? null : ClassStyles.toMermaidColor(value));
				}
				catch (IllegalArgumentException e) {
					addMissed(missed, target, aspect);
				}
			}
			if (!css.isEmpty()) {
				writeTarget(lines, target, css);
			}
		}
		return new Result(String.join("\n", lines), missed);
	}

	/**
	 * Purpose:  코드에 적힌 색(before)과 지금 캔버스의 색(after)을 비교해 바뀐 속성만 고른다.
	 * Requires: before != null && after != null && 값은 UMLet 색 값, 기본 색은 키가 없음
	 * Ensures:  ∀ t ∈ after ∩ before, p ∈ aspectsOf(t): before[t][p] ≠ after[t][p] ⇔ result[t]에 p가 있음, 그 값은 after[t][p](없으면 null)
	 *           && before에 없는 대상(방금 새로 그려진 요소)은 result에 없다
	 * Effects:  없음
	 */
	public static Map<String, Map<String, String>> changes(Map<String, Map<String, String>> before, Map<String, Map<String, String>> after) {
		Map<String, Map<String, String>> result = new LinkedHashMap<String, Map<String, String>>();
		for (Map.Entry<String, Map<String, String>> entry : after.entrySet()) {
			Map<String, String> old = before.get(entry.getKey());
			if (old == null) {
				continue;
			}
			Map<String, String> diff = new LinkedHashMap<String, String>();
			for (String aspect : ASPECTS) {
				if (aspectsOf(entry.getKey()).contains(aspect) && !Objects.equals(old.get(aspect), entry.getValue().get(aspect))) {
					diff.put(aspect, entry.getValue().get(aspect));
				}
			}
			if (!diff.isEmpty()) {
				result.put(entry.getKey(), diff);
			}
		}
		return result;
	}

	private static void addFirst(Map<String, Map<String, String>> result, String line) {
		Matcher m = STYLE.matcher(CommentSpace.edgesToAscii(line));
		if (!m.matches() || result.containsKey(m.group(2))) {
			return;
		}
		Map<String, String> colors = colorsOf(m.group(2), m.group(4));
		if (!colors.isEmpty()) {
			result.put(m.group(2), colors);
		}
	}

	/**
	 * Ensures: props(`fill:#f3dfaf,stroke:#333`)에서 target에 적용되고 UMLet이 읽는 색(isUmletColor)인 fill·stroke만
	 *          UMLet 색으로 모은 맵. 그런 속성이 없으면 빈 맵
	 */
	private static Map<String, String> colorsOf(String target, String props) {
		Map<String, String> result = new LinkedHashMap<String, String>();
		if (props == null) {
			return result;
		}
		Set<String> allowed = aspectsOf(target);
		for (String setting : ColorText.colorSettings(props)) {
			int eq = setting.indexOf('=');
			String key = setting.substring(0, eq);
			String value = setting.substring(eq + 1);
			if (allowed.contains(key) && isUmletColor(value)) {
				result.put(key, value);
			}
		}
		return result;
	}

	/**
	 * Requires: lines는 원문을 "\n"으로 나눈 것 && css: fill·stroke → CSS 색, null은 그 속성을 뺌 && 비어 있지 않음
	 * Effects:  lines를 고친다(줄 고치기·지우기·더하기)
	 */
	private static void writeTarget(List<String> lines, String target, Map<String, String> css) {
		List<Integer> own = new ArrayList<Integer>();
		int first = -1;
		for (int i = 0; i < lines.size(); i++) {
			Matcher m = STYLE.matcher(CommentSpace.edgesToAscii(lines.get(i)));
			if (m.matches() && target.equals(m.group(2))) {
				own.add(i);
				if (first < 0 && !colorsOf(target, m.group(4)).isEmpty()) {
					first = i;
				}
			}
		}
		boolean sets = false;
		for (String value : css.values()) {
			sets |= value != null;
		}

		TreeMap<Integer, String> changed = new TreeMap<Integer, String>(); // 줄 번호 → 새 줄, null이면 지움
		for (int i : own) {
			Matcher m = STYLE.matcher(CommentSpace.edgesToAscii(lines.get(i)));
			m.matches();
			boolean hadProps = m.group(4) != null && !m.group(4).isEmpty();
			if (!hadProps) {
				continue;
			}
			String head = "style " + target;
			String text = head + " " + m.group(4);
			for (Map.Entry<String, String> p : css.entrySet()) {
				if (p.getValue() == null || i == first) {
					text = ClassStyles.withProperty(text, p.getKey(), p.getValue());
				}
			}
			String props = text.substring(head.length()).trim();
			String original = lines.get(i);
			String line = props.isEmpty() ? null : original.substring(0, m.end(1)) + target + m.group(3) + props + original.substring(m.start(5));
			if (line == null || !line.equals(lines.get(i))) {
				changed.put(i, line);
			}
		}
		for (Map.Entry<Integer, String> entry : changed.descendingMap().entrySet()) {
			if (entry.getValue() == null) {
				lines.remove((int) entry.getKey());
			}
			else {
				lines.set(entry.getKey(), entry.getValue());
			}
		}
		if (sets && first < 0) {
			StringBuilder line = new StringBuilder("%% @style ").append(target).append(' ');
			boolean firstItem = true;
			for (Map.Entry<String, String> p : css.entrySet()) {
				if (p.getValue() != null) {
					line.append(firstItem ? "" : ",").append(p.getKey()).append(':').append(p.getValue());
					firstItem = false;
				}
			}
			int anchor = anchor(lines);
			if (anchor < 0) {
				throw new IllegalArgumentException("주석을 추가할 다이어그램 선언 줄이 없습니다.");
			}
			lines.add(anchor + 1, line.toString());
		}
	}

	/** Ensures: 마지막 유효한 @style 줄 번호(0부터), 없으면 마지막 유효한 @layout·@size·@font 줄, 그것도 없으면 첫 선언 줄. 모두 없으면 -1 */
	private static int anchor(List<String> lines) {
		int lastStyle = -1;
		int lastAny = -1;
		int header = -1;
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i);
			Matcher m = STYLE.matcher(CommentSpace.edgesToAscii(line));
			boolean style = m.matches() && !colorsOf(m.group(2), m.group(4)).isEmpty();
			if (style) {
				lastStyle = i;
			}
			if (style || LAYOUT.matcher(CommentSpace.edgesToAscii(line)).matches() || SIZE_OR_FONT.matcher(CommentSpace.edgesToAscii(line)).matches()) {
				lastAny = i;
			}
			if (header < 0 && HEADER.matcher(line).matches()) {
				header = i;
			}
		}
		return lastStyle >= 0 ? lastStyle : lastAny >= 0 ? lastAny : header;
	}

	/**
	 * Purpose:  UMLet이 `bg=`·`fg=` 값으로 읽는 색인지. 못 읽는 값(예: `notacolor`)은 UMLet이 버려 색이 없어지므로,
	 *           그런 줄이 같은 대상의 뒤 줄을 가리지 않게 한다(#106 B9)
	 * Requires: 없음
	 * Ensures:  result == value가 Theme.PredefinedColors 이름(대소문자 무시)이거나 Integer.decode가 읽는 수(예: `#ff0000`).
	 *           Theme.forString과 같은 기준
	 * Effects:  없음
	 */
	static boolean isUmletColor(String value) {
		if (value == null || value.isEmpty()) {
			return false;
		}
		for (PredefinedColors color : PredefinedColors.values()) {
			if (color.name().equalsIgnoreCase(value)) {
				return true;
			}
		}
		try {
			Integer.decode(value);
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	private static void addMissed(Map<String, Set<String>> missed, String target, String aspect) {
		if (!missed.containsKey(target)) {
			missed.put(target, new LinkedHashSet<String>());
		}
		missed.get(target).add(aspect);
	}

	private static boolean hasWhitespace(String text) {
		return Pattern.compile("\\s").matcher(text).find();
	}

	private static void requireTarget(String target) {
		Objects.requireNonNull(target, "target");
		if (target.isEmpty() || hasWhitespace(target)) {
			throw new IllegalArgumentException("대상은 공백 없이 입력해야 합니다.");
		}
	}

	private static void requireLf(String source) {
		Objects.requireNonNull(source, "source");
		if (source.indexOf('\r') >= 0) {
			throw new IllegalArgumentException("줄바꿈은 LF를 사용해야 합니다.");
		}
	}
}
