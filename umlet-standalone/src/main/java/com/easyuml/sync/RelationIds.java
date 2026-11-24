package com.easyuml.sync;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.easyuml.parser.model.Relation;

/**
 * 관계 ID(docs/contracts/id-rule.md 2절): 묶음 키(from, to, fromEnd, toEnd, line) + 같은 묶음 안의 순번.
 * `%% @route` 줄이 어느 선을 가리키는지 정한다. 캔버스 접근 없음.
 */
public final class RelationIds {

	private static final String LOLLIPOP = "lollipop";

	private RelationIds() {}

	/**
	 * Purpose:  관계마다 코드에 적을 ID를 만든다. 자동 이름이 해석마다 바뀔 수 있는 lollipop 관계는 뺀다(id-rule.md 5절).
	 * Requires: relations != null && 코드 순서(index 오름차순) && 이름에 공백이 없음
	 * Ensures:  어느 끝도 lollipop이 아닌 r마다 result[r.index] == from + " " + to + " " + fromEnd + " " + toEnd + " " + line + " " + n
	 *           (n == 같은 묶음 키를 가진 앞선 관계 수, 0부터) && lollipop이 한쪽이라도 있으면 result에 없다
	 *           && 결과 순서는 relations 순서
	 * Effects:  없음
	 * Contract: docs/contracts/id-rule.md
	 */
	public static Map<Integer, String> of(List<Relation> relations) {
		Map<Integer, String> result = new LinkedHashMap<Integer, String>();
		Map<String, Integer> seen = new HashMap<String, Integer>();
		for (Relation r : relations) {
			String key = r.getFrom() + " " + r.getTo() + " " + r.getFromEnd() + " " + r.getToEnd() + " " + r.getLine();
			Integer n = seen.get(key);
			int ordinal = n == null ? 0 : n;
			seen.put(key, ordinal + 1);
			if (!LOLLIPOP.equals(r.getFromEnd()) && !LOLLIPOP.equals(r.getToEnd())) {
				result.put(r.getIndex(), key + " " + ordinal);
			}
		}
		return result;
	}
}
