package com.easyuml.classdiagram;

/**
 * 모델 JSON 관계 표시를 UMLet Relation의 `lt=` 값으로 옮긴다. 캔버스 접근 없음.
 * 설계: docs/class/design.md 6절
 */
public final class RelationNotation {

	private RelationNotation() {}

	/**
	 * Purpose:  연결선 첫 점이 from 상자, 마지막 점이 to 상자이므로
	 *           fromEnd는 UMLet 왼쪽 화살표, toEnd는 오른쪽 화살표가 된다.
	 *           `dotted`는 UMLet `.`(LineType.DASHED)로 옮긴다. Mermaid `..`의 화면과 같다.
	 * Requires: fromEnd, toEnd ∈ {none, extension, composition, aggregation, dependency, lollipop}
	 *           && line ∈ {solid, dotted}
	 * Ensures:  result == left(fromEnd) + (line == solid ? "-" : ".") + right(toEnd)
	 *           left:  none "", extension "<<", composition "<<<<<", aggregation "<<<<", dependency "<", lollipop "()"
	 *           right: none "", extension ">>", composition ">>>>>", aggregation ">>>>", dependency ">", lollipop "()"
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 * @throws IllegalArgumentException Requires를 어기는 값
	 */
	public static String lineType(String fromEnd, String toEnd, String line) {
		return leftArrow(fromEnd) + lineStroke(line) + rightArrow(toEnd);
	}

	private static String lineStroke(String line) {
		if ("solid".equals(line)) {
			return "-";
		}
		if ("dotted".equals(line)) {
			return ".";
		}
		throw new IllegalArgumentException("line: " + line);
	}

	private static String leftArrow(String end) {
		String right = rightArrow(end);
		if (right.equals("()")) {
			return right;
		}
		return right.replace('>', '<');
	}

	private static String rightArrow(String end) {
		if ("none".equals(end)) {
			return "";
		}
		if ("extension".equals(end)) {
			return ">>";
		}
		if ("composition".equals(end)) {
			return ">>>>>";
		}
		if ("aggregation".equals(end)) {
			return ">>>>";
		}
		if ("dependency".equals(end)) {
			return ">";
		}
		if ("lollipop".equals(end)) {
			return "()";
		}
		throw new IllegalArgumentException("end: " + end);
	}
}
