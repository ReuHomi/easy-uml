package com.easyuml.sync;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.baselet.control.basics.geom.Point;
import com.easyuml.classdiagram.RelationRoute;
import com.easyuml.classdiagram.RelationRoute.Anchor;
import com.easyuml.classdiagram.RelationRoute.Side;
import com.easyuml.parser.model.Comment;

/**
 * 손으로 바꾼 연결선 경로를 `%% @route` 주석으로 읽고 쓴다. 코드창과 캔버스는 직접 바꾸지 않는다.
 * 형식: docs/contracts/layout-comment.md 8절. 관계 ID: RelationIds.
 */
public final class RouteComments {

	private static final Pattern ROUTE = Pattern.compile("^(\\s*%%\\s*@route\\s+)(.*?)(\\s*)$");
	private static final Pattern ANCHOR = Pattern.compile("(top|bottom|left|right):([0-9]+)");
	private static final Pattern BEND = Pattern.compile("(-?[0-9]+),(-?[0-9]+)");
	private static final Pattern ORDINAL = Pattern.compile("[0-9]+");
	private static final Pattern OTHER_BOX_COMMENT = Pattern.compile(
			"^\\s*%%\\s*@(?:layout\\s+\\S+\\s+-?[0-9]+\\s+-?[0-9]+|size\\s+\\S+\\s+[0-9]+\\s+[0-9]+|font\\s+\\S+\\s+[0-9]+)\\s*$");
	private static final Pattern HEADER = Pattern.compile("^\\s*(?:classDiagram(?:-v2)?|sequenceDiagram)\\s*$");
	private static final int KEY_FIELDS = 6;

	private RouteComments() {}

	/**
	 * Purpose:  파서가 넘긴 주석에서 관계 ID별 경로를 읽는다.
	 * Requires: comments != null && 모든 comment.text != null && comments는 원문 줄 순서
	 * Ensures:  result[id] == id의 첫 유효한 `%% @route` 줄의 경로. id는 공백 하나로 이은 6칸(RelationIds 형식)
	 *           && 형식에 맞지 않는 줄(칸 수, 변 이름, 숫자, Java int 범위)은 결과에 영향을 주지 않음
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Map<String, RelationRoute> read(List<Comment> comments) {
		Objects.requireNonNull(comments, "comments");
		Map<String, RelationRoute> routes = new LinkedHashMap<String, RelationRoute>();
		for (Comment comment : comments) {
			addFirst(routes, Objects.requireNonNull(comment.getText(), "comment.text"));
		}
		return routes;
	}

	/**
	 * Requires: source != null && 줄바꿈은 LF
	 * Ensures:  read(source의 줄을 주석으로 본 목록)과 같다
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Map<String, RelationRoute> read(String source) {
		requireLf(source);
		Map<String, RelationRoute> routes = new LinkedHashMap<String, RelationRoute>();
		for (String line : source.split("\n", -1)) {
			addFirst(routes, line);
		}
		return routes;
	}

	/**
	 * Purpose:  여러 선의 경로를 한꺼번에 적거나 지운다(null은 자동 경로로 되돌림).
	 * Requires: source != null && 줄바꿈은 LF && edits의 키는 RelationIds 형식의 ID
	 *           && 새 줄을 더할 때 유효한 @route·@layout·@size·@font 줄이나 다이어그램 선언 줄이 존재
	 * Ensures:  ∀ (id, r) ∈ edits: r != null이면 read(result)[id] == r, r == null이면 !read(result).containsKey(id)
	 *           && 값이 있는 id의 첫 유효한 줄이 있으면 그 줄의 앞부분(들여쓰기·`%% @route `)을 두고 나머지를 고침
	 *           && 없으면 마지막 유효한 @route 줄 다음, 없으면 마지막 @layout·@size·@font 줄 다음, 그것도 없으면 선언 줄 다음에 더함
	 *           && null인 id는 유효한 줄을 모두 지움 && 그 밖의 원문 줄은 그대로
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static String writeAll(String source, Map<String, RelationRoute> edits) {
		requireLf(source);
		String result = source;
		for (Map.Entry<String, RelationRoute> edit : edits.entrySet()) {
			result = write(result, edit.getKey(), edit.getValue());
		}
		return result;
	}

	/** Ensures: writeAll(source, {id: route})와 같다 */
	public static String write(String source, String id, RelationRoute route) {
		requireLf(source);
		String key = normalizeId(id);
		List<String> lines = new ArrayList<String>();
		for (String line : source.split("\n", -1)) {
			lines.add(line);
		}
		if (route == null) {
			List<String> kept = new ArrayList<String>();
			for (String line : lines) {
				if (!key.equals(validId(line))) {
					kept.add(line);
				}
			}
			return String.join("\n", kept);
		}
		String text = key + " " + format(route);
		for (int i = 0; i < lines.size(); i++) {
			if (key.equals(validId(lines.get(i)))) {
				Matcher m = ROUTE.matcher(CommentSpace.edgesToAscii(lines.get(i)));
				m.matches();
				lines.set(i, lines.get(i).substring(0, m.end(1)) + text);
				return String.join("\n", lines);
			}
		}
		int lastRoute = -1;
		int lastOther = -1;
		int header = -1;
		for (int i = 0; i < lines.size(); i++) {
			if (validId(lines.get(i)) != null) {
				lastRoute = i;
			}
			if (OTHER_BOX_COMMENT.matcher(CommentSpace.edgesToAscii(lines.get(i))).matches()) {
				lastOther = i;
			}
			if (header < 0 && HEADER.matcher(lines.get(i)).matches()) {
				header = i;
			}
		}
		int anchor = lastRoute >= 0 ? lastRoute : lastOther >= 0 ? lastOther : header;
		if (anchor < 0) {
			throw new IllegalArgumentException("주석을 추가할 다이어그램 선언 줄이 없습니다.");
		}
		lines.add(anchor + 1, "%% @route " + text);
		return String.join("\n", lines);
	}

	/** Ensures: "<변>:<거리> [x,y ...] <변>:<거리>" (변 이름은 소문자) */
	static String format(RelationRoute route) {
		StringBuilder sb = new StringBuilder(anchorText(route.getFrom()));
		for (Point p : route.getBends()) {
			sb.append(' ').append(p.getX()).append(',').append(p.getY());
		}
		return sb.append(' ').append(anchorText(route.getTo())).toString();
	}

	private static String anchorText(Anchor anchor) {
		return anchor.getSide().name().toLowerCase(Locale.ROOT) + ":" + anchor.getOffset();
	}

	private static void addFirst(Map<String, RelationRoute> routes, String line) {
		String id = validId(line);
		if (id != null && !routes.containsKey(id)) {
			routes.put(id, parse(line));
		}
	}

	/** Ensures: line이 유효한 @route 줄이면 그 관계 ID(공백 하나로 이음), 아니면 null */
	private static String validId(String line) {
		return parse(line) == null ? null : idOf(tokens(line));
	}

	private static String[] tokens(String line) {
		Matcher m = ROUTE.matcher(CommentSpace.edgesToAscii(line));
		if (!m.matches() || m.group(2).trim().isEmpty()) {
			return null;
		}
		return m.group(2).trim().split("\\s+");
	}

	private static String idOf(String[] tokens) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < KEY_FIELDS; i++) {
			sb.append(i == 0 ? "" : " ").append(tokens[i]);
		}
		return sb.toString();
	}

	/** Ensures: 유효한 @route 줄의 경로, 아니면 null */
	private static RelationRoute parse(String line) {
		String[] t = tokens(line);
		if (t == null || t.length < KEY_FIELDS + 2 || !ORDINAL.matcher(t[KEY_FIELDS - 1]).matches()) {
			return null;
		}
		try {
			Anchor from = anchor(t[KEY_FIELDS]);
			Anchor to = anchor(t[t.length - 1]);
			if (from == null || to == null) {
				return null;
			}
			List<Point> bends = new ArrayList<Point>();
			for (int i = KEY_FIELDS + 1; i < t.length - 1; i++) {
				Matcher m = BEND.matcher(t[i]);
				if (!m.matches()) {
					return null;
				}
				bends.add(new Point(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))));
			}
			Integer.parseInt(t[KEY_FIELDS - 1]);
			return new RelationRoute(from, bends, to);
		}
		catch (NumberFormatException e) {
			return null;
		}
	}

	private static Anchor anchor(String token) {
		Matcher m = ANCHOR.matcher(token);
		if (!m.matches()) {
			return null;
		}
		return new Anchor(Side.valueOf(m.group(1).toUpperCase(Locale.ROOT)), Integer.parseInt(m.group(2)));
	}

	private static String normalizeId(String id) {
		Objects.requireNonNull(id, "id");
		String[] t = id.trim().split("\\s+");
		if (t.length != KEY_FIELDS || !ORDINAL.matcher(t[KEY_FIELDS - 1]).matches()) {
			throw new IllegalArgumentException("관계 ID는 공백으로 나뉜 6칸이어야 한다: " + id);
		}
		return idOf(t);
	}

	private static void requireLf(String source) {
		Objects.requireNonNull(source, "source");
		if (source.indexOf('\r') >= 0) {
			throw new IllegalArgumentException("줄바꿈은 LF를 사용해야 합니다.");
		}
	}
}
