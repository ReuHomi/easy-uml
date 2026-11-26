// 위치 보존 전처리.
// 공식 mermaid의 preprocessDiagram은 글자 수를 바꿔 위치를 어긋나게 한다.
// 여기서는 글자 수와 줄 수를 그대로 두고, 고친 문법이 읽을 수 있는 글만 만든다.
// encodeEntities 부분은 mermaid 12.0.0 utils.ts의 동작을 따른다(MIT 라이선스).

// 공식은 엔티티(#…;)를 'ﬂ°…¶ß'로 감싸 글자 수를 늘린다.
// 우리는 '#'와 ';'를 같은 길이의 사용자 영역 문자 하나씩으로 바꾼다.
const HASH = '';
const SEMI = '';
const HASH_ESCAPE = '';
const SEMI_ESCAPE = '';

/**
 * Purpose:  고친 문법에 원문을 넣되, 위치가 원문 기준으로 맞게 한다.
 * Requires: src는 줄바꿈이 \n뿐인 글
 * Ensures:  result.text.length + (앞에서 지운 빈 줄들의 글자 수) == src.length
 *           && result.lineOffset == 앞에서 지운 빈 줄 수
 *           && result.text의 k번째 줄은 src의 (k + lineOffset)번째 줄과 길이가 같다 (줄 1부터)
 * Effects:  없음
 * Contract: docs/contracts/model-json.md
 */
export function prep(src) {
  let t = src;
  // 엔티티 표시에 쓰는 글자를 원문에서 먼저 피신시킨다. 한 글자씩 바꿔 위치는 유지한다.
  t = t.replaceAll(HASH, HASH_ESCAPE).replaceAll(SEMI, SEMI_ESCAPE);
  // 머리말(---)은 지우지 않고 같은 길이의 공백으로 덮는다. 줄바꿈은 남긴다.
  const fm = t.match(/^-{3}[ \t]*\n[\s\S]*?\n-{3}[ \t]*(?=\n|$)/);
  if (fm) t = fm[0].replace(/[^\n]/g, ' ') + t.slice(fm[0].length);
  // 공식 encodeEntities 1·2단계: style·classDef 줄 끝 ';' 하나를 지운다. 우리는 공백으로 바꾼다.
  t = t.replace(/(style|classDef).*:\S*#.*;/g, (s) => s.slice(0, -1) + ' ');
  // 공식 encodeEntities 3단계: 엔티티를 감싼다. 우리는 길이를 바꾸지 않는다.
  t = t.replace(/#\w+;/g, (s) => HASH + s.slice(1, -1) + SEMI);
  // 공식 trimStart 대신, 앞쪽 빈 줄만 떼고 그 수를 기억한다.
  const lead = t.match(/^(?:[ \t]*\n)*/)[0];
  return { text: t.slice(lead.length), lineOffset: (lead.match(/\n/g) || []).length };
}

/**
 * Requires: 없음
 * Ensures:  s가 문자열이면 prep이 넣은 엔티티 표시를 '#', ';'로, 원문 U+E000/U+E001 대체 글자를 원래 글자로 되돌린 결과
 *           문자열이 아니면 result == s
 * Effects:  없음
 */
export function unprep(s) {
  return typeof s === 'string'
    ? s.replace(//g, '#').replace(//g, ';').replace(//g, HASH).replace(//g, SEMI)
    : s;
}
