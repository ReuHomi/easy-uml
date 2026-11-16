package com.easyuml.sync;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.baselet.control.basics.geom.Point;
import com.easyuml.parser.model.Comment;

public final class LayoutComments {

	private static final Pattern LAYOUT = Pattern.compile(
			"^(\\s*%%\\s*@layout\\s+)(\\S+)(\\s+)(-?[0-9]+)(\\s+)(-?[0-9]+)(\\s*)$");

	private static final Pattern HEADER = Pattern.compile(
			"^\\s*(?:classDiagram|sequenceDiagram)\\s*$");

	private LayoutComments() {}

	/**
	 * Purpose: 파서가 전달한 주석에서 고정 위치를 읽는다.
	 * Requires: comments != null && 모든 comment와 comment.text != null
	 *           && comments는 원문 줄 순서
	 *           && 형식에 맞는 좌표는 Java int 범위
	 * Ensures: result[name] == name의 첫 유효한 배치 주석의 좌표
	 *           && 좌표는 상자 왼쪽 위, 확대 100% 기준 절대 px
	 *           && 형식에 맞지 않는 주석은 결과에 영향을 주지 않음
	 * Effects: 없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Map<String, Point> readComments(List<Comment> comments) {
		Objects.requireNonNull(comments, "comments");
		Map<String, Point> positions = new LinkedHashMap<String, Point>();
		for (Comment comment : comments) {
			addFirst(positions,
					Objects.requireNonNull(comment.getText(), "comment.text"));
		}
		return positions;
	}

	/**
	 * Purpose: 되쓰기 결과를 포함한 Mermaid 원문에서 고정 위치를 읽는다.
	 * Requires: source != null && 줄바꿈은 LF
	 *           && 형식에 맞는 좌표는 Java int 범위
	 * Ensures: result[name] == name의 첫 유효한 배치 주석의 좌표
	 *           && 좌표는 상자 왼쪽 위, 확대 100% 기준 절대 px
	 *           && 형식에 맞지 않는 줄은 결과에 영향을 주지 않음
	 * Effects: 없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Map<String, Point> readSource(String source) {
		requireLf(source);
		Map<String, Point> positions = new LinkedHashMap<String, Point>();
		for (String line : source.split("\n", -1)) {
			addFirst(positions, line);
		}
		return positions;
	}

	/**
	 * Purpose: 손으로 옮긴 상자 하나의 위치를 원문에 기록한다.
	 * Requires: source != null && 줄바꿈은 LF
	 *           && name은 공백 없는 비어 있지 않은 모델 name
	 *           && position != null
	 *           && position은 상자 왼쪽 위, 확대 100% 기준 절대 px
	 *           && 기존 배치 주석이 없으면 다이어그램 선언 줄이 존재
	 *           && 형식에 맞는 기존 좌표는 Java int 범위
	 * Ensures: readSource(result)[name] == position
	 *           && 기존 name 줄이 있으면 첫 유효한 줄의 숫자만 변경
	 *           && 없으면 마지막 유효한 배치 주석 다음에 한 줄 추가
	 *           && 배치 주석도 없으면 다이어그램 선언 다음에 한 줄 추가
	 *           && 그 밖의 기존 문자와 줄바꿈은 그대로 보존
	 * Effects: 없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static String write(String source, String name, Point position) {
		requireLf(source);
		requireName(name);
		Objects.requireNonNull(position, "position");

		String[] lines = source.split("\n", -1);
		int lastLayout = -1;
		int header = -1;

		for (int i = 0; i < lines.length; i++) {
			Matcher matcher = LAYOUT.matcher(lines[i]);
			if (matcher.matches()) {
				parsePoint(matcher);
				lastLayout = i;
				if (name.equals(matcher.group(2))) {
					lines[i] = matcher.group(1) + matcher.group(2)
							+ matcher.group(3) + position.getX()
							+ matcher.group(5) + position.getY()
							+ matcher.group(7);
					return String.join("\n", lines);
				}
			}
			if (header < 0 && HEADER.matcher(lines[i]).matches()) {
				header = i;
			}
		}

		int anchor = lastLayout >= 0 ? lastLayout : header;
		if (anchor < 0) {
			throw new IllegalArgumentException(
					"배치 주석을 추가할 다이어그램 선언 줄이 없습니다.");
		}

		String added = "%% @layout " + name + " "
				+ position.getX() + " " + position.getY();

		StringBuilder result = new StringBuilder(source.length() + added.length() + 1);
		for (int i = 0; i < lines.length; i++) {
			if (i > 0) {
				result.append('\n');
			}
			result.append(lines[i]);
			if (i == anchor) {
				result.append('\n').append(added);
			}
		}
		return result.toString();
	}

	private static void addFirst(Map<String, Point> positions, String line) {
		Matcher matcher = LAYOUT.matcher(line);
		if (matcher.matches()) {
			Point point = parsePoint(matcher);
			String name = matcher.group(2);
			if (!positions.containsKey(name)) {
				positions.put(name, point);
			}
		}
	}

	/**
	 * Requires: matcher.matches() == true && 좌표는 Java int 범위
	 * Ensures: result == 주석의 상자 왼쪽 위, 확대 100% 기준 절대 px
	 * Effects: 없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	private static Point parsePoint(Matcher matcher) {
		return new Point(Integer.parseInt(matcher.group(4)),
				Integer.parseInt(matcher.group(6)));
	}

	private static void requireLf(String source) {
		Objects.requireNonNull(source, "source");
		if (source.indexOf('\r') >= 0) {
			throw new IllegalArgumentException("줄바꿈은 LF를 사용해야 합니다.");
		}
	}

	private static void requireName(String name) {
		Objects.requireNonNull(name, "name");
		if (name.isEmpty() || Pattern.compile("\\s").matcher(name).find()) {
			throw new IllegalArgumentException("name은 공백 없이 입력해야 합니다.");
		}
	}
}
