package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.List;

import com.easyuml.parser.model.Relation;

/**
 * 관계 하나를 UMLet 연결선의 패널 글로 만든다. 캔버스 접근 없음.
 * 설계: docs/class/design.md 6절, 6.1절
 */
public final class RelationTextBuilder {

	private static final String LOLLIPOP = "lollipop";

	private RelationTextBuilder() {}

	/**
	 * Purpose:  연결선 첫 점이 from, 마지막 점이 to이므로 from 쪽 글은 m1, to 쪽 글은 m2에 둔다.
	 *           lollipop 쪽은 인터페이스 이름을 그 끝 글 앞에 붙인다(그쪽엔 상자가 없음).
	 * Requires: relation != null && fromEnd·toEnd·line이 RelationNotation.lineType의 Requires를 만족
	 * Ensures:  result의 줄 == ["lt=" + RelationNotation.lineType(fromEnd, toEnd, line)]
	 *                        ++ (end(from)가 비지 않으면 ["m1=" + end(from)])
	 *                        ++ (end(to)가 비지 않으면 ["m2=" + end(to)])
	 *                        ++ (label != null이면 [PanelText.labelLine(label)])
	 *           end(쪽) == 그 쪽 끝 표시가 lollipop이면 이름과 다중성을 공백으로 이은 것, 아니면 다중성.
	 *           값에는 PanelText.escapeQuotes를 적용. 줄은 "\n"으로 잇고 끝 줄바꿈 없음
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static String panelText(Relation relation) {
		List<String> lines = new ArrayList<String>();
		lines.add("lt=" + RelationNotation.lineType(relation.getFromEnd(), relation.getToEnd(), relation.getLine()));
		addEnd(lines, "m1=", relation.getFromEnd(), relation.getFrom(), relation.getFromCardinality());
		addEnd(lines, "m2=", relation.getToEnd(), relation.getTo(), relation.getToCardinality());
		if (relation.getLabel() != null) {
			lines.add(PanelText.labelLine(relation.getLabel()));
		}
		return String.join("\n", lines);
	}

	private static void addEnd(List<String> lines, String key, String end, String name, String cardinality) {
		List<String> parts = new ArrayList<String>();
		if (LOLLIPOP.equals(end)) {
			parts.add(name);
		}
		if (cardinality != null) {
			parts.add(cardinality);
		}
		if (!parts.isEmpty()) {
			lines.add(key + PanelText.escapeQuotes(String.join(" ", parts)));
		}
	}
}
