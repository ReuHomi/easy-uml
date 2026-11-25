package com.easyuml.sync;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.easyuml.parser.model.StyleRule;
import com.easyuml.sync.BoxLook.Aspect;

/**
 * 캔버스에서 바꾼 상자 크기·색·글자 크기를 찾아 코드에 적는다(`%% @size`, `style`, `%% @font`).
 * 캔버스와 코드창은 직접 바꾸지 않는다. 화면 연결은 app 호출부가 맡는다. 사용법은 docs/sync/canvas-styles.md
 */
public final class CanvasStyles {

	private CanvasStyles() {}

	/** 코드에 적을 바뀐 꾸밈. 이름은 모델 name(공백 없음). 값은 바뀐 뒤 BoxLook의 값이다. */
	public static final class Edits {
		final Map<String, int[]> sizes = new LinkedHashMap<String, int[]>();
		final Map<String, Map<Aspect, String>> colors = new LinkedHashMap<String, Map<Aspect, String>>();
		final Map<String, String> fonts = new LinkedHashMap<String, String>();
		/** 참, colors의 이름이 시퀀스 대상(SequenceStyles.targetOf)이다. 그 색은 `style` 문장이 아니라 `%% @style` 줄로 적는다. */
		boolean sequenceColors;

		/** Requires: width, height >= 1, 확대 100% 기준 px */
		public void size(String name, int width, int height) {
			sizes.put(name, new int[] { width, height });
		}

		/** Requires: aspect ∈ {BACKGROUND, FOREGROUND}. value == null은 기본 색 */
		public void color(String name, Aspect aspect, String value) {
			if (aspect != Aspect.BACKGROUND && aspect != Aspect.FOREGROUND) {
				throw new IllegalArgumentException("색이 아니다: " + aspect);
			}
			if (!colors.containsKey(name)) {
				colors.put(name, new LinkedHashMap<Aspect, String>());
			}
			colors.get(name).put(aspect, value);
		}

		/** value == null은 기본 글자 크기 */
		public void font(String name, String value) {
			fonts.put(name, value);
		}

		public boolean isEmpty() {
			return sizes.isEmpty() && colors.isEmpty() && fonts.isEmpty();
		}

		/** Ensures: 이 묶음에 든 (이름, 꾸밈) 쌍 */
		public Map<String, Set<Aspect>> aspects() {
			Map<String, Set<Aspect>> result = new LinkedHashMap<String, Set<Aspect>>();
			for (String name : sizes.keySet()) {
				add(result, name, Aspect.SIZE);
			}
			for (Map.Entry<String, Map<Aspect, String>> e : colors.entrySet()) {
				for (Aspect aspect : e.getValue().keySet()) {
					add(result, e.getKey(), aspect);
				}
			}
			for (String name : fonts.keySet()) {
				add(result, name, Aspect.FONT);
			}
			return result;
		}

		@Override
		public String toString() {
			StringBuilder sb = new StringBuilder();
			for (Map.Entry<String, int[]> e : sizes.entrySet()) {
				sb.append(e.getKey()).append(" size=").append(e.getValue()[0]).append('x').append(e.getValue()[1]).append("; ");
			}
			sb.append("colors=").append(colors).append("; fonts=").append(fonts);
			return sb.toString();
		}
	}

	/** 쓴 결과. 코드에 적지 못한 꾸밈은 missed에 남는다(캔버스에만 있는 편집으로 남겨야 한다). */
	public static final class Result {
		private final String source;
		private final Map<String, Set<Aspect>> missed;

		Result(String source, Map<String, Set<Aspect>> missed) {
			this.source = source;
			this.missed = Collections.unmodifiableMap(missed);
		}

		public String getSource() {
			return source;
		}

		public Map<String, Set<Aspect>> getMissed() {
			return missed;
		}
	}

	/**
	 * Purpose:  코드에 적힌 꾸밈(before)과 지금 캔버스의 꾸밈(after)을 비교해 사람이 바꾼 것만 고른다.
	 * Requires: before != null && after != null && 값의 크기는 확대 100% 기준 px
	 * Ensures:  ∀ n ∈ after ∩ before, a ∈ Aspect: !before[n].same(after[n], a) ⇔ result.aspects()[n]에 a가 있음,
	 *           그 값은 after[n]의 값
	 *           && before에 없는 이름(방금 새로 그려진 상자)은 result에 없다
	 * Effects:  없음
	 */
	public static Edits changes(Map<String, BoxLook> before, Map<String, BoxLook> after) {
		Objects.requireNonNull(before, "before");
		Edits edits = new Edits();
		for (Map.Entry<String, BoxLook> entry : after.entrySet()) {
			BoxLook old = before.get(entry.getKey());
			BoxLook now = entry.getValue();
			if (old == null || now == null) {
				continue;
			}
			String name = entry.getKey();
			if (!old.same(now, Aspect.SIZE)) {
				edits.size(name, now.getWidth(), now.getHeight());
			}
			if (!old.same(now, Aspect.BACKGROUND)) {
				edits.color(name, Aspect.BACKGROUND, now.getBackground());
			}
			if (!old.same(now, Aspect.FOREGROUND)) {
				edits.color(name, Aspect.FOREGROUND, now.getForeground());
			}
			if (!old.same(now, Aspect.FONT)) {
				edits.font(name, now.getFontSize());
			}
		}
		return edits;
	}

	/**
	 * Purpose:  바뀐 꾸밈을 코드에 적는다. 색은 ClassStyles(`style` 줄), 크기·글자 크기는 BoxComments(`%% @size`·`%% @font`).
	 * Requires: source != null && 줄바꿈은 LF && styles == source를 해석한 결과의 styles (색을 적지 않으면 아무 목록이나 됨)
	 *           && edits != null && 이름은 공백 없는 모델 name
	 * Ensures:  ∀ (n, a) ∈ edits.aspects() \ missed: result를 해석해 그리면 n의 a가 edits의 값이 된다
	 *             (SIZE: BoxComments.readSizes(result)[n], FONT: BoxComments.readFonts(result)[n](null이면 줄 없음),
	 *              색: ClassStyles.write의 Ensures)
	 *           && missed[n]에 a가 있으면 그 꾸밈은 코드에 적지 않았다:
	 *              Mermaid 색으로 옮길 수 없는 값, 정수 아닌 글자 크기, classDef가 준 색을 기본으로 되돌림,
	 *              해석 뒤 바뀐 원문이라 style 문장을 찾지 못함
	 *           && edits가 비면 result.source == source
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Result write(String source, List<StyleRule> styles, Edits edits) {
		Objects.requireNonNull(source, "source");
		if (edits.sequenceColors) {
			return writeSequence(source, edits);
		}
		Map<String, Set<Aspect>> missed = new LinkedHashMap<String, Set<Aspect>>();
		String result = source;

		if (!edits.colors.isEmpty()) {
			Map<String, Map<String, String>> css = new LinkedHashMap<String, Map<String, String>>();
			for (Map.Entry<String, Map<Aspect, String>> e : edits.colors.entrySet()) {
				Map<String, String> props = new LinkedHashMap<String, String>();
				for (Map.Entry<Aspect, String> c : e.getValue().entrySet()) {
					String key = c.getKey() == Aspect.BACKGROUND ? ClassStyles.FILL : ClassStyles.STROKE;
					try {
						props.put(key, ClassStyles.toMermaidColor(c.getValue()));
					}
					catch (IllegalArgumentException ex) {
						add(missed, e.getKey(), c.getKey());
					}
				}
				css.put(e.getKey(), props);
			}
			try {
				ClassStyles.Result written = ClassStyles.write(result, styles, css);
				result = written.getSource();
				for (Map.Entry<String, Set<String>> m : written.getMissed().entrySet()) {
					for (String key : m.getValue()) {
						add(missed, m.getKey(), ClassStyles.FILL.equals(key) ? Aspect.BACKGROUND : Aspect.FOREGROUND);
					}
				}
			}
			catch (IllegalStateException ex) {
				for (Map.Entry<String, Map<Aspect, String>> e : edits.colors.entrySet()) {
					for (Aspect aspect : e.getValue().keySet()) {
						add(missed, e.getKey(), aspect);
					}
				}
			}
		}

		for (Map.Entry<String, int[]> e : edits.sizes.entrySet()) {
			result = BoxComments.writeSize(result, e.getKey(), e.getValue()[0], e.getValue()[1]);
		}

		for (Map.Entry<String, String> e : edits.fonts.entrySet()) {
			Integer size = fontSize(e.getValue());
			if (e.getValue() != null && size == null) {
				add(missed, e.getKey(), Aspect.FONT);
				continue;
			}
			result = BoxComments.writeFont(result, e.getKey(), size);
		}
		return new Result(result, missed);
	}

	/**
	 * Purpose:  코드에 적은 뒤의 "코드에 적힌 꾸밈"을 구한다. 적지 못한 꾸밈은 이전 값으로 두어, 캔버스에만 있는 편집으로 남긴다.
	 * Requires: before != null && after != null && missed != null
	 * Ensures:  result의 키 == after의 키
	 *           && before에 없는 n: result[n] == after[n]
	 *           && 그 밖: ∀ a: a ∈ missed[n]이면 result[n]의 a == before[n]의 a, 아니면 after[n]의 a
	 * Effects:  없음
	 */
	public static Map<String, BoxLook> synced(Map<String, BoxLook> before, Map<String, BoxLook> after, Map<String, Set<Aspect>> missed) {
		Map<String, BoxLook> result = new LinkedHashMap<String, BoxLook>();
		for (Map.Entry<String, BoxLook> entry : after.entrySet()) {
			BoxLook look = entry.getValue();
			BoxLook old = before.get(entry.getKey());
			Set<Aspect> notWritten = missed.get(entry.getKey());
			if (old != null && notWritten != null) {
				for (Aspect aspect : notWritten) {
					look = look.with(old, aspect);
				}
			}
			result.put(entry.getKey(), look);
		}
		return result;
	}

	/**
	 * Purpose:  시퀀스 다이어그램에서 사람이 바꾼 것을 고른다. 크기·글자 크기는 changes와 같고, 요소 색은 SequenceStyles.changes로 고른다.
	 * Requires: before != null && after != null && colorsBefore != null && colorsAfter != null
	 *           && 색 맵은 대상(SequenceStyles.targetOf) → {bg|fg → UMLet 색 값}, 기본 색은 키가 없음
	 * Ensures:  result.aspects()의 크기·글자 크기 부분 == changes(before, after).aspects()
	 *           && ∀ 대상 t, 속성 p: result가 t의 p 색을 가짐 ⇔ SequenceStyles.changes(colorsBefore, colorsAfter)[t]에 p가 있음, 그 값은 같음
	 *           && write(source, styles, result)는 그 색을 `%% @style` 줄로 적는다
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Edits sequenceChanges(Map<String, BoxLook> before, Map<String, BoxLook> after,
			Map<String, Map<String, String>> colorsBefore, Map<String, Map<String, String>> colorsAfter) {
		Edits edits = changes(before, after);
		edits.sequenceColors = true;
		for (Map.Entry<String, Map<String, String>> entry : SequenceStyles.changes(colorsBefore, colorsAfter).entrySet()) {
			for (Map.Entry<String, String> color : entry.getValue().entrySet()) {
				edits.color(entry.getKey(), SequenceStyles.BG.equals(color.getKey()) ? Aspect.BACKGROUND : Aspect.FOREGROUND, color.getValue());
			}
		}
		return edits;
	}

	/**
	 * Purpose:  시퀀스 색을 코드에 적은 뒤의 "코드에 적힌 색"을 구한다. 적지 못한 색은 이전 값으로 두어, 캔버스에만 있는 편집으로 남긴다.
	 * Requires: before != null && after != null && missed != null
	 * Ensures:  result의 키 == after의 키
	 *           && before에 없는 대상: result[t] == after[t]
	 *           && 그 밖: ∀ 속성 p: p ∈ missed[t]이면 result[t]의 p == before[t]의 p(없으면 없음), 아니면 after[t]의 p
	 * Effects:  없음
	 */
	public static Map<String, Map<String, String>> syncedColors(Map<String, Map<String, String>> before,
			Map<String, Map<String, String>> after, Map<String, Set<Aspect>> missed) {
		Map<String, Map<String, String>> result = new LinkedHashMap<String, Map<String, String>>();
		for (Map.Entry<String, Map<String, String>> entry : after.entrySet()) {
			Map<String, String> colors = new LinkedHashMap<String, String>(entry.getValue());
			Map<String, String> old = before.get(entry.getKey());
			Set<Aspect> notWritten = missed.get(entry.getKey());
			if (old != null && notWritten != null) {
				for (Aspect aspect : notWritten) {
					String key = aspect == Aspect.BACKGROUND ? SequenceStyles.BG : SequenceStyles.FG;
					if (old.containsKey(key)) {
						colors.put(key, old.get(key));
					}
					else {
						colors.remove(key);
					}
				}
			}
			result.put(entry.getKey(), colors);
		}
		return result;
	}

	/** Ensures: 색은 SequenceStyles.write로, 크기·글자 크기는 write와 같게 적는다. missed는 둘을 합친 것 */
	private static Result writeSequence(String source, Edits edits) {
		Map<String, Map<String, String>> colors = new LinkedHashMap<String, Map<String, String>>();
		for (Map.Entry<String, Map<Aspect, String>> e : edits.colors.entrySet()) {
			Map<String, String> props = new LinkedHashMap<String, String>();
			for (Map.Entry<Aspect, String> c : e.getValue().entrySet()) {
				props.put(c.getKey() == Aspect.BACKGROUND ? SequenceStyles.BG : SequenceStyles.FG, c.getValue());
			}
			colors.put(e.getKey(), props);
		}
		Map<String, Set<Aspect>> missed = new LinkedHashMap<String, Set<Aspect>>();
		SequenceStyles.Result colored = SequenceStyles.write(source, colors);
		for (Map.Entry<String, Set<String>> m : colored.getMissed().entrySet()) {
			for (String key : m.getValue()) {
				add(missed, m.getKey(), SequenceStyles.BG.equals(key) ? Aspect.BACKGROUND : Aspect.FOREGROUND);
			}
		}
		Edits rest = new Edits();
		rest.sizes.putAll(edits.sizes);
		rest.fonts.putAll(edits.fonts);
		Result others = write(colored.getSource(), Collections.<StyleRule> emptyList(), rest);
		for (Map.Entry<String, Set<Aspect>> m : others.getMissed().entrySet()) {
			for (Aspect aspect : m.getValue()) {
				add(missed, m.getKey(), aspect);
			}
		}
		return new Result(others.getSource(), missed);
	}

	/** Ensures: value가 1 이상 정수 글이면 그 값, 아니면 null */
	static Integer fontSize(String value) {
		if (value == null) {
			return null;
		}
		try {
			int size = Integer.parseInt(value.trim());
			return size >= 1 ? size : null;
		}
		catch (NumberFormatException e) {
			return null;
		}
	}

	private static void add(Map<String, Set<Aspect>> map, String name, Aspect aspect) {
		if (!map.containsKey(name)) {
			map.put(name, EnumSet.noneOf(Aspect.class));
		}
		map.get(name).add(aspect);
	}
}
