package com.easyuml.sync;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 주석을 더할 다이어그램 선언 줄을 찾는다. 브리지(mermaid-bridge/src/parse.mjs의 detect)와 같은 기준이다:
 * 빈 줄과 `%%` 줄을 건너뛴 첫 줄이 `classDiagram`·`classDiagram-v2`·`sequenceDiagram`으로 시작하고
 * 바로 뒤가 줄 끝이거나 낱말이 이어지지 않으면(`;`, 공백, `%%` 등) 선언 줄이다(#106 B10).
 * 예: `sequenceDiagram;participant S`는 선언 줄이다. 주석은 그 다음 줄에 넣고 선언 줄의 글은 바꾸지 않는다.
 * 맨 앞의 머리말(`---` … `---`)은 브리지(mermaid-bridge/src/prep.mjs)처럼 건너뛴다.
 */
final class DiagramDeclaration {

	private static final Pattern CLASS = Pattern.compile("^\\s*classDiagram(?:-v2)?(?![\\w-])");
	private static final Pattern SEQUENCE = Pattern.compile("^\\s*sequenceDiagram(?![\\w-])");
	/** 머리말의 여는 줄·닫는 줄. prep.mjs의 `^-{3}[ \t]*\n…\n-{3}[ \t]*`와 같다. */
	private static final Pattern FRONT_MATTER_FENCE = Pattern.compile("-{3}[ \\t]*");

	private DiagramDeclaration() {}

	/**
	 * Requires: lines는 원문을 "\n"으로 나눈 것(줄 번호 0부터)
	 * Ensures:  s == frontMatterEnd(lines)라 할 때, s번 줄부터 보아
	 *           i == 빈 줄(공백만)과 앞뒤 공백을 뺀 뒤 `%%`로 시작하는 줄을 건너뛴 첫 줄의 번호일 때,
	 *           그 줄이 sequence 선언으로 시작하거나 (sequenceOnly가 아니고) class 선언으로 시작하면 result == i, 아니면 -1
	 *           && 선언 낱말 바로 뒤에 [A-Za-z0-9_-]가 오면 선언으로 보지 않는다(`classDiagram-v2`는 선언)
	 *           && 그 뒤 줄은 보지 않는다. 다른 줄 안이나 뒤에 나오는 `sequenceDiagram` 글자는 선언이 아니다
	 * Effects:  없음
	 */
	static int find(List<String> lines, boolean sequenceOnly) {
		for (int i = frontMatterEnd(lines); i < lines.size(); i++) {
			String trimmed = lines.get(i).trim();
			if (trimmed.isEmpty() || trimmed.startsWith("%%")) {
				continue;
			}
			String line = lines.get(i);
			boolean declared = SEQUENCE.matcher(line).find() || !sequenceOnly && CLASS.matcher(line).find();
			return declared ? i : -1;
		}
		return -1;
	}

	/**
	 * Requires: lines는 원문을 "\n"으로 나눈 것(줄 번호 0부터)
	 * Ensures:  0번 줄과 그 뒤의 어떤 j번 줄(j > 0)이 FRONT_MATTER_FENCE와 통째로 맞으면 result == 그런 첫 j + 1,
	 *           아니면 result == 0 (닫는 줄이 없으면 머리말이 아니다. prep.mjs와 같은 기준)
	 * Effects:  없음
	 */
	private static int frontMatterEnd(List<String> lines) {
		if (lines.isEmpty() || !FRONT_MATTER_FENCE.matcher(lines.get(0)).matches()) {
			return 0;
		}
		for (int j = 1; j < lines.size(); j++) {
			if (FRONT_MATTER_FENCE.matcher(lines.get(j)).matches()) {
				return j + 1;
			}
		}
		return 0;
	}
}
