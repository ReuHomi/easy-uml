package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.easyuml.parser.model.StyleRule;

/**
 * 색 문장(`style`, `classDef`, `cssClass`)을 클래스별 UMLet 색 설정 줄로 모은다. 캔버스 접근 없음.
 * 설계: docs/class/design.md 5절
 */
public final class ClassColors {

	private ClassColors() {}

	/**
	 * Purpose:  Mermaid 화면과 같은 색을 고른다. Mermaid(ClassDB)는 문장을 코드 순서대로 처리하며
	 *           클래스마다 스타일 목록에 덧붙이고, 화면에는 속성마다 마지막 값이 보인다.
	 *           - `style C ...`: C의 목록에 덧붙임
	 *           - `cssClass "C,..." S`: C에 스타일 이름 S를 표시만 함(색은 붙이지 않음).
	 *             줄임 표기 `class C:::S`도 같은 항목으로 옴(styleName == S)
	 *           - `classDef S ...`: 그 시점에 S 표시가 있는 클래스의 목록에 덧붙임.
	 *             뒤에 나오는 `cssClass`에는 적용되지 않음. 같은 이름을 다시 정의하면 앞 정의에 더해짐
	 * Requires: styles != null && 각 항목의 kind ∈ {style, classDef, cssClass}
	 * Ensures:  result의 키 == 위 처리 후 bg나 fg가 하나라도 정해진 클래스 이름들 (처음 정해진 순서)
	 *           && result.get(c) == ["bg=..."]?, ["fg=..."]? 순서이고 각 값은 c의 목록에서 그 속성의 마지막 값
	 *           (값은 ColorText.toUmletColor를 거친 것)
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static Map<String, List<String>> resolve(List<StyleRule> styles) {
		Map<String, Set<String>> tags = new LinkedHashMap<String, Set<String>>();
		Map<String, Map<String, String>> colors = new LinkedHashMap<String, Map<String, String>>();
		for (StyleRule rule : styles) {
			if ("style".equals(rule.getKind())) {
				for (String name : rule.getTargets()) {
					append(colors, name, properties(rule.getText()));
				}
			}
			else if ("cssClass".equals(rule.getKind())) {
				String styleName = rule.getStyleName() != null ? rule.getStyleName() : lastToken(rule.getText());
				for (String name : rule.getTargets()) {
					if (!tags.containsKey(name)) {
						tags.put(name, new HashSet<String>());
					}
					tags.get(name).add(styleName);
				}
			}
			else if ("classDef".equals(rule.getKind())) {
				Map<String, String> props = properties(rule.getText());
				for (String styleName : rule.getTargets()) {
					for (Map.Entry<String, Set<String>> tagged : tags.entrySet()) {
						if (tagged.getValue().contains(styleName)) {
							append(colors, tagged.getKey(), props);
						}
					}
				}
			}
		}

		Map<String, List<String>> result = new LinkedHashMap<String, List<String>>();
		for (Map.Entry<String, Map<String, String>> entry : colors.entrySet()) {
			List<String> lines = new ArrayList<String>();
			for (String key : new String[] { "bg", "fg" }) {
				if (entry.getValue().containsKey(key)) {
					lines.add(key + "=" + entry.getValue().get(key));
				}
			}
			if (!lines.isEmpty()) {
				result.put(entry.getKey(), lines);
			}
		}
		return result;
	}

	/**
	 * Purpose:  `style Dog fill:#f9f` · `classDef warm fill:#fdd` 원문에서 속성 부분을 떼어 bg·fg로 고친다.
	 *           문장 끝의 `;`(`style A fill:#111;`)는 브리지가 받아들이지만 색 값이 아니므로 뗀다.
	 * Requires: text == "<키워드> <대상> <속성 목록>" (공백으로 나뉨)
	 * Ensures:  rest == text의 trim에서 끝의 `;` 하나와 그 앞 공백을 뺀 것,
	 *           result == ColorText.colorSettings(rest의 속성 목록)을 "bg"/"fg" → 값으로 모은 것 (같은 키는 나중 값)
	 * Effects:  없음
	 */
	static Map<String, String> properties(String text) {
		String body = text.trim();
		if (body.endsWith(";")) {
			body = body.substring(0, body.length() - 1).trim();
		}
		String[] parts = body.split("\\s+", 3);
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

	private static void append(Map<String, Map<String, String>> colors, String name, Map<String, String> props) {
		if (props.isEmpty()) {
			return;
		}
		if (!colors.containsKey(name)) {
			colors.put(name, new HashMap<String, String>());
		}
		colors.get(name).putAll(props);
	}
}
