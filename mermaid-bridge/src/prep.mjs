// 위치 보존 전처리.
// 공식 mermaid의 preprocessDiagram은 글자 수를 바꿔 위치를 어긋나게 한다.
// 여기서는 글자 수와 줄 수를 그대로 두고, 고친 문법이 읽을 수 있는 글만 만든다.
// encodeEntities 부분은 mermaid 12.0.0 utils.ts의 동작을 따른다(MIT 라이선스).

// 공식은 엔티티(#…;)를 'ﬂ°…¶ß'로 감싸 글자 수를 늘린다.
// 우리는 '#'와 ';'를 같은 길이의 사용자 영역 문자 하나씩으로 바꾼다.
const PUA_FIRST = 0xe000;
const PUA_LAST = 0xf8ff;

/**
 * Purpose:  입력에 없는 사용자 영역 문자 두 개를 엔티티 표시로 골라 원문 위치를 보존한다.
 * Requires: typeof src == 'string' && 줄바꿈은 \n뿐인 글
 * Ensures:  result.marks.hash, result.marks.semi는 src에 없는 U+E000..U+F8FF의 처음 두 code point
 *           && 기존 전처리 외에는 원문의 다른 문자를 바꾸지 않는다
 *           && result.text.length + (앞에서 지운 빈 줄들의 글자 수) == src.length
 *           && result.lineOffset == 앞에서 지운 빈 줄 수
 *           && result.text의 k번째 줄은 src의 (k + lineOffset)번째 줄과 길이가 같다 (줄 1부터)
 * Effects:  없음
 * Contract: docs/contracts/model-json.md
 */
export function prep(src) {
  const used = new Set(src);
  const marks = {};
  for (let codePoint = PUA_FIRST; codePoint <= PUA_LAST && !marks.semi; codePoint++) {
    const mark = String.fromCharCode(codePoint);
    if (used.has(mark)) continue;
    if (!marks.hash) marks.hash = mark;
    else marks.semi = mark;
  }
  if (!marks.semi) {
    throw new Error('U+E000..U+F8FF에서 엔티티 표시 문자 두 개를 찾지 못했다');
  }

  let t = src;
  // 머리말(---)은 지우지 않고 같은 길이의 공백으로 덮는다. 줄바꿈은 남긴다.
  const fm = t.match(/^-{3}[ \t]*\n[\s\S]*?\n-{3}[ \t]*(?=\n|$)/);
  if (fm) t = fm[0].replace(/[^\n]/g, ' ') + t.slice(fm[0].length);
  // 공식 encodeEntities 1·2단계: style·classDef 줄 끝 ';' 하나를 지운다. 우리는 공백으로 바꾼다.
  t = t.replace(/(style|classDef).*:\S*#.*;/g, (s) => s.slice(0, -1) + ' ');
  // 공식 encodeEntities 3단계: 입력에서 비어 있는 두 문자로 엔티티를 감싼다.
  t = t.replace(/#\w+;/g, (s) => marks.hash + s.slice(1, -1) + marks.semi);
  // 공식 trimStart 대신, 앞쪽 빈 줄만 떼고 그 수를 기억한다.
  const lead = t.match(/^(?:[ \t]*\n)*/)[0];
  return { text: t.slice(lead.length), lineOffset: (lead.match(/\n/g) || []).length, marks };
}

/**
 * Requires: typeof s != 'string' || (marks != null && typeof marks.hash == 'string' && marks.hash.length == 1
 *           && typeof marks.semi == 'string' && marks.semi.length == 1 && marks.hash != marks.semi)
 * Ensures:  typeof s != 'string' => result == s
 *           && typeof s == 'string' => result == s에서 marks.hash를 '#', marks.semi를 ';'로 바꾼 글
 * Effects:  없음
 */
export function unprep(s, marks) {
  return typeof s === 'string' ? s.replaceAll(marks.hash, '#').replaceAll(marks.semi, ';') : s;
}
