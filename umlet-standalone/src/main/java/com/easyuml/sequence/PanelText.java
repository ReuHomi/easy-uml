package com.easyuml.sequence;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.easyuml.classdiagram.ElementSpec;

/**
 * 사용자 글이 UMLet 패널 글의 설정·서식으로 읽히지 않게 막는다.
 */
final class PanelText {

	private static final Pattern KEY_VALUE = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*=");
	private static final String[] FORMAT_MARKERS = { "_", "*", "/" };

	private PanelText() {}

	/**
	 * Requires: text != null && name은 모델의 참여자 이름.
	 * Ensures: name에 공백이 있으면 result == text, 그 밖에는 result == text + "\n" + "group=seq-" + name.
	 * Effects: 없음
	 */
	static String withParticipantGroup(String text, String name) {
		if (name.chars().anyMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c))) {
			return text;
		}
		return text + "\ngroup=seq-" + name;
	}

	/**
	 * Requires: specs != null && colors == null 또는 요소 key → {"bg"|"fg" → UMLet 색 값}
	 * Ensures:  result는 specs와 같은 길이·순서이고 요소마다 key·종류·bounds·추가 속성은 그대로
	 *           && colors[key][k]가 있는 요소의 패널 글은 "k=값" 줄을 한 번만 가진다. 있던 줄은 그 자리에서 바꾸고,
	 *              없으면 마지막 줄이 "group=seq-"로 시작할 때 그 앞에, 아니면 맨 끝에 더한다. "bg"를 "fg"보다 먼저 처리한다
	 *           && 그 밖의 요소는 같은 인스턴스
	 * Effects: 없음
	 */
	static List<ElementSpec> withColors(List<ElementSpec> specs, Map<String, Map<String, String>> colors) {
		if (colors == null || colors.isEmpty()) {
			return specs;
		}
		List<ElementSpec> result = new ArrayList<ElementSpec>(specs.size());
		for (ElementSpec spec : specs) {
			Map<String, String> own = colors.get(spec.getKey());
			if (own == null || own.isEmpty()) {
				result.add(spec);
				continue;
			}
			String panel = spec.getPanelAttributes();
			for (String key : new String[] { "bg", "fg" }) {
				if (own.get(key) != null) {
					panel = withSetting(panel, key, own.get(key));
				}
			}
			result.add(new ElementSpec(spec.getKey(), spec.getId(), spec.getBounds(), panel, spec.getAdditionalAttributes()));
		}
		return result;
	}

	private static String withSetting(String panel, String key, String value) {
		String prefix = key + "=";
		List<String> lines = new ArrayList<String>(Arrays.asList(panel.split("\n", -1)));
		int at = -1;
		for (int i = lines.size() - 1; i >= 0; i--) {
			if (lines.get(i).startsWith(prefix)) {
				if (at >= 0) {
					lines.remove(at);
				}
				at = i;
			}
		}
		if (at >= 0) {
			lines.set(at, prefix + value);
		}
		else {
			int last = lines.size() - 1;
			lines.add(lines.get(last).startsWith("group=seq-") ? last : lines.size(), prefix + value);
		}
		return String.join("\n", lines);
	}

	/**
	 * Purpose:  UMLet은 `<<`·`>>`에만 `\` 이스케이프를 지원한다. 나머지는 줄 앞뒤 공백으로 규칙에 걸리지 않게 한다.
	 * Requires: 없음 (null은 빈 글로 본다)
	 * Ensures:  result의 각 줄은 `키=`, `//`, `--`로 시작하지 않고,
	 *           같은 서식 문자(`_`, `*`, `/`)로 시작하고 끝나지 않으며,
	 *           `\` 없는 `<<`·`>>`를 담지 않는다. 줄 수는 text와 같다.
	 * Effects:  없음
	 */
	static String escape(String text) {
		if (text == null || text.isEmpty()) {
			return "";
		}
		String[] lines = text.replace("\r\n", "\n").split("\n", -1);
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < lines.length; i++) {
			if (i > 0) {
				sb.append('\n');
			}
			sb.append(escapeLine(lines[i]));
		}
		return sb.toString();
	}

	static String escapeLine(String line) {
		String s = line.replace("<<", "\\<<").replace(">>", "\\>>");
		if (s.startsWith("//") || s.startsWith("--") || KEY_VALUE.matcher(s).find()) {
			s = " " + s;
		}
		if (wrappedInFormatMarker(s)) {
			s = s + " ";
		}
		return s;
	}

	/** 줄 전체가 같은 서식 문자(`_`, `*`, `/`)로 시작하고 끝나는가 (UMLet StringStyle.analyzeFormatLabels 조건) */
	private static boolean wrappedInFormatMarker(String s) {
		for (String m : FORMAT_MARKERS) {
			if (s.length() > 2 * m.length() && s.startsWith(m) && s.endsWith(m)) {
				return true;
			}
		}
		return false;
	}
}