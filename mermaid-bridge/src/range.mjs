// 위치 계산. 모든 range는 약속 문서 1절의 기준을 따른다.
// line은 1부터, col은 0부터, offset은 원문 첫 글자부터 센 UTF-16 순번, end는 미포함.

const isWs = (c) => c === ' ' || c === '\t' || c === '\n';

/**
 * Purpose:  원문 하나에 대한 위치 계산 함수 묶음을 만든다.
 * Requires: src는 줄바꿈이 \n뿐인 원문. lineOffset >= 0 (prep이 앞에서 지운 빈 줄 수)
 * Ensures:  result.fromLoc, fromOffsets, lineRange, text, lines를 가진 객체
 * Effects:  없음
 * Contract: docs/contracts/model-json.md
 */
export function makeRanger(src, lineOffset) {
  const lines = src.split('\n');
  const start = [0];
  for (const l of lines) start.push(start[start.length - 1] + l.length + 1);
  const pos = (line, col) => ({ line, col, offset: start[line - 1] + col });

  const lineOf = (o) => {
    let lo = 0;
    let hi = lines.length - 1;
    while (lo < hi) {
      const m = (lo + hi + 1) >> 1;
      if (start[m] <= o) lo = m;
      else hi = m - 1;
    }
    return lo + 1;
  };

  /**
   * Requires: 0 <= a <= b <= src.length (UTF-16 순번)
   * Ensures:  result.start.offset == a && result.end.offset == b
   *           && 각 끝의 offset == (그 line이 시작하는 순번) + col
   * Effects:  없음
   */
  function fromOffsets(a, b) {
    const la = lineOf(a);
    const lb = lineOf(Math.max(a, b));
    return { start: pos(la, a - start[la - 1]), end: pos(lb, b - start[lb - 1]) };
  }

  /**
   * Purpose:  Jison 날것 위치(prep 글 기준)를 원문 기준 range로 바꾸고 앞뒤 공백·줄바꿈을 걷어 낸다.
   * Requires: l == null 이거나 l.first_line, l.last_line >= 1 (줄 1부터), first_column, last_column >= 0 (칸 0부터, 끝 미포함)
   * Ensures:  l == null => result == null
   *           l != null => src.slice(result.start.offset, result.end.offset)의 앞뒤에 공백·탭·줄바꿈이 없다
   * Effects:  없음
   */
  function fromLoc(l) {
    if (!l) return null;
    let a = start[l.first_line + lineOffset - 1] + l.first_column;
    let b = start[l.last_line + lineOffset - 1] + l.last_column;
    while (a < b && isWs(src[a])) a++;
    while (b > a && isWs(src[b - 1])) b--;
    return fromOffsets(a, b);
  }

  /**
   * Requires: 1 <= n <= lines.length (줄 1부터)
   * Ensures:  result는 n번째 줄에서 앞뒤 공백을 뺀 구간
   * Effects:  없음
   */
  function lineRange(n) {
    const a0 = start[n - 1];
    const s = lines[n - 1];
    return fromOffsets(a0 + (s.length - s.trimStart().length), a0 + s.trimEnd().length);
  }

  const text = (r) => src.slice(r.start.offset, r.end.offset);

  return { fromLoc, fromOffsets, lineRange, text, lines };
}
