package com.easyuml.sync;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.easyuml.parser.model.Comment;

/**
 * 캔버스에서 바꾼 상자 크기(`%% @size`)와 글자 크기(`%% @font`)를 코드 주석으로 읽고 쓴다.
 * 코드창과 캔버스는 직접 바꾸지 않는다. 형식은 docs/contracts/layout-comment.md 7절.
 */
public final class BoxComments {

	private static final Pattern SIZE = Pattern.compile(
			"^(\\s*%%\\s*@size\\s+)(\\S+)(\\s+)([0-9]+)(\\s+)([0-9]+)(\\s*)$");

	private static final Pattern FONT = Pattern.compile(
			"^(\\s*%%\\s*@font\\s+)(\\S+)(\\s+)([0-9]+)(\\s*)$");

	/** 새 줄을 넣을 자리를 찾을 때만 쓴다. 값 검사는 각 형식의 함수가 한다. */
	private static final Pattern LAYOUT = Pattern.compile(
			"^\\s*%%\\s*@layout\\s+\\S+\\s+-?[0-9]+\\s+-?[0-9]+\\s*$");

	private static final Pattern HEADER = Pattern.compile(
			"^\\s*(?:classDiagram(?:-v2)?|sequenceDiagram)\\s*$");

	private BoxComments() {}

	/**
	 * Purpose:  파서가 넘긴 주석에서 손으로 정한 상자 크기를 읽는다.
	 * Requires: comments != null && 모든 comment.text != null && comments는 원문 줄 순서
	 * Ensures:  result[name] == name의 첫 유효한 `%% @size` 줄의 {너비, 높이}
	 *           && 너비·높이는 확대 100%(grid 10) 기준 px, 1 이상 Java int 범위
	 *           && 형식에 맞지 않거나 0·범위 밖 숫자의 줄은 결과에 영향을 주지 않음
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Map<String, int[]> readSizes(List<Comment> comments) {
		Objects.requireNonNull(comments, "comments");
		Map<String, int[]> sizes = new LinkedHashMap<String, int[]>();
		for (Comment comment : comments) {
			addSize(sizes, Objects.requireNonNull(comment.getText(), "comment.text"));
		}
		return sizes;
	}

	/**
	 * Requires: source != null && 줄바꿈은 LF
	 * Ensures:  readSizes(source의 줄을 주석으로 본 목록)과 같다
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Map<String, int[]> readSizes(String source) {
		requireLf(source);
		Map<String, int[]> sizes = new LinkedHashMap<String, int[]>();
		for (String line : source.split("\n", -1)) {
			addSize(sizes, line);
		}
		return sizes;
	}

	/**
	 * Purpose:  파서가 넘긴 주석에서 손으로 정한 글자 크기를 읽는다.
	 * Requires: comments != null && 모든 comment.text != null && comments는 원문 줄 순서
	 * Ensures:  result[name] == name의 첫 유효한 `%% @font` 줄의 글자 크기(1 이상, UMLet fontsize 값)
	 *           && 형식에 맞지 않거나 0·범위 밖 숫자의 줄은 결과에 영향을 주지 않음
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Map<String, Integer> readFonts(List<Comment> comments) {
		Objects.requireNonNull(comments, "comments");
		Map<String, Integer> fonts = new LinkedHashMap<String, Integer>();
		for (Comment comment : comments) {
			addFont(fonts, Objects.requireNonNull(comment.getText(), "comment.text"));
		}
		return fonts;
	}

	/**
	 * Requires: source != null && 줄바꿈은 LF
	 * Ensures:  readFonts(source의 줄을 주석으로 본 목록)과 같다
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static Map<String, Integer> readFonts(String source) {
		requireLf(source);
		Map<String, Integer> fonts = new LinkedHashMap<String, Integer>();
		for (String line : source.split("\n", -1)) {
			addFont(fonts, line);
		}
		return fonts;
	}

	/**
	 * Purpose:  손으로 바꾼 상자 하나의 크기를 원문에 기록한다.
	 * Requires: source != null && 줄바꿈은 LF && name은 공백 없는 비어 있지 않은 모델 name
	 *           && width >= 1 && height >= 1 (확대 100% 기준 px)
	 *           && 유효한 @layout·@size·@font 줄이 없으면 다이어그램 선언 줄이 존재
	 * Ensures:  readSizes(result)[name] == {width, height}
	 *           && name의 첫 유효한 @size 줄이 있으면 그 줄의 숫자만 바뀜
	 *           && 없으면 한 줄을 더함: 마지막 유효한 @size 줄 다음, 없으면 마지막 유효한 @layout·@font 줄 다음,
	 *              그것도 없으면 다이어그램 선언 줄 다음
	 *           && 그 밖의 원문 글자와 줄바꿈은 그대로
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static String writeSize(String source, String name, int width, int height) {
		requireLf(source);
		requireName(name);
		if (width < 1 || height < 1) {
			throw new IllegalArgumentException("크기는 1 이상이어야 한다: " + width + "x" + height);
		}
		String[] lines = source.split("\n", -1);
		for (int i = 0; i < lines.length; i++) {
			Matcher m = SIZE.matcher(CommentSpace.edgesToAscii(lines[i]));
			if (m.matches() && parseSize(m) != null && name.equals(m.group(2))) {
				lines[i] = lines[i].substring(0, m.start(4)) + width + lines[i].substring(m.end(4), m.start(6)) + height + lines[i].substring(m.end(6));
				return String.join("\n", lines);
			}
		}
		return insertAfter(lines, anchor(lines, SIZE), "%% @size " + name + " " + width + " " + height);
	}

	/**
	 * Purpose:  손으로 바꾼 상자 하나의 글자 크기를 원문에 기록한다. null은 기본 글자 크기로 되돌린 것이다.
	 * Requires: source != null && 줄바꿈은 LF && name은 공백 없는 비어 있지 않은 모델 name
	 *           && (size == null || size >= 1)
	 *           && size != null이고 유효한 @layout·@size·@font 줄이 없으면 다이어그램 선언 줄이 존재
	 * Ensures:  size != null이면 readFonts(result)[name] == size. 첫 유효한 줄이 있으면 숫자만 바꾸고,
	 *              없으면 마지막 유효한 @font 줄 다음(없으면 마지막 유효한 @layout·@size 줄 다음, 그것도 없으면 선언 줄 다음)에 한 줄을 더함
	 *           && size == null이면 name의 유효한 @font 줄을 모두 지우므로 !readFonts(result).containsKey(name)
	 *           && 그 밖의 원문 글자와 줄바꿈은 그대로
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static String writeFont(String source, String name, Integer size) {
		requireLf(source);
		requireName(name);
		if (size != null && size < 1) {
			throw new IllegalArgumentException("글자 크기는 1 이상이어야 한다: " + size);
		}
		String[] lines = source.split("\n", -1);
		if (size == null) {
			StringBuilder kept = new StringBuilder(source.length());
			boolean first = true;
			for (String line : lines) {
				Matcher m = FONT.matcher(CommentSpace.edgesToAscii(line));
				if (m.matches() && parseFont(m) != null && name.equals(m.group(2))) {
					continue;
				}
				if (!first) {
					kept.append('\n');
				}
				kept.append(line);
				first = false;
			}
			return kept.toString();
		}
		for (int i = 0; i < lines.length; i++) {
			Matcher m = FONT.matcher(CommentSpace.edgesToAscii(lines[i]));
			if (m.matches() && parseFont(m) != null && name.equals(m.group(2))) {
				lines[i] = lines[i].substring(0, m.start(4)) + size + lines[i].substring(m.end(4));
				return String.join("\n", lines);
			}
		}
		return insertAfter(lines, anchor(lines, FONT), "%% @font " + name + " " + size);
	}

	/**
	 * Requires: lines는 원문을 "\n"으로 나눈 것
	 * Ensures:  result == same 형식의 마지막 유효한 줄 번호(0부터), 없으면 마지막 유효한 @layout·@size·@font 줄,
	 *           그것도 없으면 첫 다이어그램 선언 줄. 모두 없으면 -1
	 * Effects:  없음
	 */
	private static int anchor(String[] lines, Pattern same) {
		int lastSame = -1;
		int lastAny = -1;
		int header = -1;
		for (int i = 0; i < lines.length; i++) {
			boolean size = isValid(SIZE, lines[i]);
			boolean font = isValid(FONT, lines[i]);
			if ((same == SIZE && size) || (same == FONT && font)) {
				lastSame = i;
			}
			if (size || font || LAYOUT.matcher(CommentSpace.edgesToAscii(lines[i])).matches()) {
				lastAny = i;
			}
			if (header < 0 && HEADER.matcher(lines[i]).matches()) {
				header = i;
			}
		}
		return lastSame >= 0 ? lastSame : lastAny >= 0 ? lastAny : header;
	}

	private static boolean isValid(Pattern pattern, String line) {
		Matcher m = pattern.matcher(CommentSpace.edgesToAscii(line));
		if (!m.matches()) {
			return false;
		}
		return pattern == SIZE ? parseSize(m) != null : parseFont(m) != null;
	}

	private static String insertAfter(String[] lines, int anchor, String added) {
		if (anchor < 0) {
			throw new IllegalArgumentException("주석을 추가할 다이어그램 선언 줄이 없습니다.");
		}
		StringBuilder result = new StringBuilder();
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

	private static void addSize(Map<String, int[]> sizes, String line) {
		Matcher m = SIZE.matcher(CommentSpace.edgesToAscii(line));
		if (m.matches()) {
			int[] size = parseSize(m);
			if (size != null && !sizes.containsKey(m.group(2))) {
				sizes.put(m.group(2), size);
			}
		}
	}

	private static void addFont(Map<String, Integer> fonts, String line) {
		Matcher m = FONT.matcher(CommentSpace.edgesToAscii(line));
		if (m.matches()) {
			Integer font = parseFont(m);
			if (font != null && !fonts.containsKey(m.group(2))) {
				fonts.put(m.group(2), font);
			}
		}
	}

	/** Ensures: {너비, 높이}. 0이거나 Java int 범위를 넘으면 null */
	private static int[] parseSize(Matcher m) {
		try {
			int width = Integer.parseInt(m.group(4));
			int height = Integer.parseInt(m.group(6));
			return width >= 1 && height >= 1 ? new int[] { width, height } : null;
		}
		catch (NumberFormatException e) {
			return null;
		}
	}

	/** Ensures: 글자 크기. 0이거나 Java int 범위를 넘으면 null */
	private static Integer parseFont(Matcher m) {
		try {
			int size = Integer.parseInt(m.group(4));
			return size >= 1 ? size : null;
		}
		catch (NumberFormatException e) {
			return null;
		}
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
