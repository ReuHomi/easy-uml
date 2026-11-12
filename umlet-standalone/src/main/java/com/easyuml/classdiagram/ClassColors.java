package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.easyuml.parser.model.StyleRule;

/**
 * 색 문장(`style`, `classDef`, `cssClass`)을 클래스별 UMLet 색 설정 줄로 모은다. 캔버스 접근 없음.
 * 설계: docs/class/design.md 5절
 */
public final class ClassColors {

	private ClassColors() {}

	/**
	 * Purpose:  Mermaid 화면과 같은 색을 고른다. Mermaid는 `style`(요소에 직접 붙는 스타일)을
	 *           `classDef`보다 늘 앞세운다(코드 순서와 무관, Mermaid 11.16 렌더링으로 확인).
	 * Requires: styles != null && 각 항목의 kind ∈ {style, classDef, cssClass}
	 * Ensures:  result의 키 == 색이 하나라도 정해진 클래스 이름들.
	 *           result.get(c) == ["bg=..."]?, ["fg=..."]? 순서의 목록이고 각 값은
	 *             c를 대상으로 하는 `style` 문장 중 그 속성을 가진 마지막 문장의 값,
	 *             그런 문장이 없으면 c에 `cssClass`로 붙은 스타일 중 그 속성을 가진 마지막 것의 값
	 *           (값은 ColorText.toUmletColor를 거친 것)
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static Map<String, List<String>> resolve(List<StyleRule> styles) {
		Map<String, Map<String, String>> classDefs = new HashMap<String, Map<String, String>>();
		for (StyleRule rule : styles) {
			if ("classDef".equals(rule.getKind())) {
				Map<String, String> props = properties(rule.getText());
				for (String name : rule.getTargets()) {
					classDefs.put(name, props);
				}
			}
		}

		Map<String, Map<String, String>> fromClass = new LinkedHashMap<String, Map<String, String>>();
		Map<String, Map<String, String>> fromStyle = new LinkedHashMap<String, Map<String, String>>();
		for (StyleRule rule : styles) {
			if ("cssClass".equals(rule.getKind())) {
				Map<String, String> props = classDefs.get(lastToken(rule.getText()));
				if (props != null) {
					putAll(fromClass, rule.getTargets(), props);
				}
			}
			else if ("style".equals(rule.getKind())) {
				putAll(fromStyle, rule.getTargets(), properties(rule.getText()));
			}
		}

		Map<String, List<String>> result = new LinkedHashMap<String, List<String>>();
		for (String name : union(fromClass, fromStyle)) {
			Map<String, String> merged = new HashMap<String, String>();
			copy(fromClass.get(name), merged);
			copy(fromStyle.get(name), merged);
			List<String> lines = new ArrayList<String>();
			for (String key : new String[] { "bg", "fg" }) {
				if (merged.containsKey(key)) {
					lines.add(key + "=" + merged.get(key));
				}
			}
			if (!lines.isEmpty()) {
				result.put(name, lines);
			}
		}
		return result;
	}

	/**
	 * Purpose:  `style Dog fill:#f9f` · `classDef warm fill:#fdd` 원문에서 속성 부분을 떼어 bg·fg로 고친다.
	 * Requires: text == "<키워드> <대상> <속성 목록>" (공백으로 나뉨)
	 * Ensures:  result == ColorText.colorSettings(속성 목록)을 "bg"/"fg" → 값으로 모은 것 (같은 키는 나중 값)
	 * Effects:  없음
	 */
	static Map<String, String> properties(String text) {
		String[] parts = text.trim().split("\\s+", 3);
		Map<String, String> result = new HashMap<String, String>();
		if (parts.length < 3) {
			return result;
		}
		for (String setting : ColorText.colorSettings(parts[2])) {
			int eq = setting.indexOf('=');
			result.put(setting.substring(0, eq), setting.substring(eq + 1));
		}
		return result;
	}

	private static String lastToken(String text) {
		String[] parts = text.trim().split("\\s+");
		return parts[parts.length - 1];
	}

	private static void putAll(Map<String, Map<String, String>> target, List<String> names, Map<String, String> props) {
		for (String name : names) {
			Map<String, String> current = target.get(name);
			if (current == null) {
				current = new HashMap<String, String>();
				target.put(name, current);
			}
			current.putAll(props);
		}
	}

	private static void copy(Map<String, String> from, Map<String, String> to) {
		if (from != null) {
			to.putAll(from);
		}
	}

	private static List<String> union(Map<String, ?> a, Map<String, ?> b) {
		List<String> names = new ArrayList<String>(a.keySet());
		for (String name : b.keySet()) {
			if (!names.contains(name)) {
				names.add(name);
			}
		}
		return names;
	}
}
