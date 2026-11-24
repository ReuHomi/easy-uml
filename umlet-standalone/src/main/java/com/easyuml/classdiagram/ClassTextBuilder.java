package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.List;

import com.easyuml.parser.model.ClassNode;
import com.easyuml.parser.model.Member;

/**
 * 클래스 하나를 UMLet 클래스 상자의 패널 글로 만든다. 캔버스 접근 없음.
 * 설계: docs/class/design.md 4절
 */
public final class ClassTextBuilder {

	private ClassTextBuilder() {}

	/**
	 * Purpose:  Mermaid 화면과 같은 칸 모양을 만든다. 멤버가 있으면 한쪽이 비어도 field·method 두 칸을 둔다.
	 * Requires: node != null && colors != null (ClassColors.resolve 결과 중 이 클래스 것과 "fontsize=" 설정 줄, 없으면 빈 목록)
	 * Ensures:  result의 줄 == annotations 각각의 PanelText.annotationLine
	 *                        ++ [PanelText.nameLine(label, generic)]
	 *                        ++ (members가 비면 [] 아니면 ["--"] ++ field 줄 ++ ["--"] ++ method 줄)
	 *                        ++ colors
	 *           멤버 줄은 PanelText.memberLine(text)이고 원문 순서를 지킨다. 줄은 "\n"으로 잇고 끝 줄바꿈 없음
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static String panelText(ClassNode node, List<String> colors) {
		List<String> lines = new ArrayList<String>();
		for (String annotation : node.getAnnotations()) {
			lines.add(PanelText.annotationLine(annotation));
		}
		lines.add(PanelText.nameLine(node.getLabel(), node.getGeneric()));

		if (!node.getMembers().isEmpty()) {
			lines.add("--");
			addMembers(lines, node.getMembers(), "field");
			lines.add("--");
			addMembers(lines, node.getMembers(), "method");
		}
		lines.addAll(colors);
		return String.join("\n", lines);
	}

	private static void addMembers(List<String> lines, List<Member> members, String kind) {
		for (Member member : members) {
			if (kind.equals(member.getKind())) {
				lines.add(PanelText.memberLine(member.getText()));
			}
		}
	}
}
