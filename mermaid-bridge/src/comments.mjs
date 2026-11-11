/**
 * Purpose:  %% 주석 줄을 해석 없이 원문 그대로 넘긴다. %%{ 로 시작하는 설정 줄은 주석이 아니다.
 * Requires: ranger == makeRanger(src, …)
 * Ensures:  result의 각 원소 c에 대해 c.text == ranger.text(c.range) && c.text가 '%%'로 시작
 *           && result는 줄 순서
 * Effects:  없음
 * Contract: docs/contracts/model-json.md
 */
export function extractComments(ranger) {
  const out = [];
  ranger.lines.forEach((l, i) => {
    if (/^\s*%%(?!\{)/.test(l)) out.push({ text: l.trim(), range: ranger.lineRange(i + 1) });
  });
  return out;
}
