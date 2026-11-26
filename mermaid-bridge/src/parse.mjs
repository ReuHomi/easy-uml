// 브리지의 단일 입구: 원문 → 모델 JSON 객체.
import { prep, unprep } from './prep.mjs';
import { makeRanger } from './range.mjs';
import { freshDb, loadParsers } from './db.mjs';
import { classModel, SCHEMA } from './class.mjs';
import { sequenceModel } from './sequence.mjs';

export { SCHEMA };
export const BRIDGE_VERSION = '1.0.0';
export const MERMAID_VERSION = '12.0.0';

const failure = (message, range, expected, found) => ({
  schema: SCHEMA,
  ok: false,
  errors: [{ message, range, expected, found }],
});

// 주석·빈 줄을 건너뛴 첫 줄로 종류를 정한다.
function detect(text) {
  for (const l of text.split('\n')) {
    const t = l.trim();
    if (!t || t.startsWith('%%')) continue;
    if (/^classDiagram(-v2)?\b/.test(t)) return 'class';
    if (/^sequenceDiagram\b/.test(t)) return 'sequence';
    return null;
  }
  return null;
}

/**
 * Purpose:  Jison 오류를 약속 문서 7절의 오류 결과로 바꾼다.
 * Requires: e는 Jison parse 예외(e.hash가 있을 수 있음). ranger, lineOffset, marks는 parse와 같은 값
 * Ensures:  result.ok == false && result.errors.length == 1
 *           && message·expected·found의 표시 문자는 marks로 복원 && range는 원문 기준
 * Effects:  없음
 * Contract: docs/contracts/model-json.md
 */
function errorResult(e, ranger, lineOffset, marks) {
  const h = e.hash || {};
  let range = null;
  // '->>-' 토큰 오류는 위치 대신 그 줄 전체를 범위로 준다(약속 예시를 만든 시험용 브리지와 같은 동작).
  if (h.loc && h.text !== '->>-') range = ranger.fromLoc(h.loc);
  else if (typeof h.line === 'number') range = ranger.lineRange(h.line + 1 + lineOffset);
  const message = unprep(String(e.message).split('\n')[0], marks).replace(/on line (\d+)/, (m, n) => 'on line ' + (+n + lineOffset));
  return failure(
    message,
    range,
    (h.expected || []).map((x) => unprep(x.replace(/^'|'$/g, ''), marks)),
    h.token ? unprep(String(h.token).replace(/^'|'$/g, ''), marks) : null,
  );
}

/**
 * Purpose:  코드창 글 하나를 해석한다. 문법 오류는 예외가 아니라 ok:false 결과로 돌려준다.
 * Requires: typeof src == 'string'
 * Ensures:  result.schema == SCHEMA
 *           && (result.ok == true  => result.kind ∈ {'class','sequence'})
 *           && (result.ok == false => result.errors.length >= 1)
 *           && src에 '\r' 또는 사용 가능한 사용자 영역 표시 문자 부족이 있으면 result.ok == false
 *           && 모든 range는 src 기준 (줄 1부터, 칸 0부터, offset UTF-16, 끝 미포함)
 * Effects:  mermaid 내부 상태를 읽는다. 호출마다 새 DB를 쓴다
 * Contract: docs/contracts/model-json.md
 */
export async function parse(src) {
  if (src.includes('\r')) return failure('줄바꿈은 \\n만 허용한다', null, [], null);
  let prepared;
  try {
    prepared = prep(src);
  } catch (e) {
    return failure(e instanceof Error ? e.message : String(e), null, [], null);
  }
  const { text, lineOffset, marks } = prepared;
  const ranger = makeRanger(src, lineOffset);
  const kind = detect(text);
  if (!kind) return failure('지원하지 않는 다이어그램 종류', null, ['classDiagram', 'sequenceDiagram'], null);
  const db = await freshDb(kind);
  const parsers = loadParsers();
  try {
    return kind === 'class'
      ? classModel(db, parsers.class, text, ranger, marks)
      : sequenceModel(db, parsers.sequence, text, ranger, marks);
  } catch (e) {
    return errorResult(e, ranger, lineOffset, marks);
  }
}
