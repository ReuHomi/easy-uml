// 요청 한 줄 → 응답 객체. 입출력은 main.mjs가 맡는다.
// 형식은 docs/parser/bridge-protocol.md를 따른다.
import { parse, SCHEMA, BRIDGE_VERSION, MERMAID_VERSION } from './parse.mjs';
import { loadParsers } from './db.mjs';

/**
 * Purpose:  요청 한 줄에 대한 응답 객체를 만든다. 어떤 입력에도 예외를 밖으로 던지지 않는다.
 * Requires: typeof line == 'string'
 * Ensures:  result.op ∈ {'hello','parse','error'}
 *           && 요청이 JSON 객체이고 id가 정수이면 result.id == 요청.id, 아니면 result.id == null
 *           && 요청이 {op:'parse', text:string}이면 result.result == await parse(text)
 * Effects:  없음 (parse의 효과 제외)
 * Contract: docs/parser/bridge-protocol.md
 */
export async function handleLine(line) {
  let req;
  try {
    req = JSON.parse(line);
  } catch {
    return { id: null, op: 'error', message: '요청이 JSON이 아니다' };
  }
  const id = req && typeof req === 'object' && Number.isInteger(req.id) ? req.id : null;
  if (id === null) return { id: null, op: 'error', message: 'id는 정수여야 한다' };
  if (req.op === 'hello') {
    return { id, op: 'hello', bridge: BRIDGE_VERSION, mermaid: MERMAID_VERSION, schema: SCHEMA };
  }
  if (req.op === 'parse') {
    if (typeof req.text !== 'string') return { id, op: 'error', message: 'text는 문자열이어야 한다' };
    const t0 = process.hrtime.bigint();
    try {
      const result = await parse(req.text);
      const ms = Number((process.hrtime.bigint() - t0) / 1000000n);
      return { id, op: 'parse', ms, result };
    } catch (e) {
      // 문법 오류는 parse가 결과로 돌려준다. 여기 오는 것은 브리지 자체의 결함이다.
      process.stderr.write('[bridge] internal error: ' + (e && e.stack ? e.stack : e) + '\n');
      return { id, op: 'error', message: '브리지 내부 오류: ' + (e && e.message ? e.message : String(e)) };
    }
  }
  return { id, op: 'error', message: '알 수 없는 op: ' + String(req.op) };
}

/**
 * Purpose:  시작할 때 한 번 불러 고친 문법 파서를 읽고 두 종류를 한 번씩 해석해 둔다.
 *           첫 요청의 지연을 줄이고, dist/가 없으면 요청을 받기 전에 실패하게 한다.
 * Requires: 없음
 * Ensures:  정상 종료하면 이후 parse 요청에 dist/ 관련 오류가 나지 않는다
 * Effects:  dist/의 파일을 읽는다. 없으면 Error를 던진다
 */
export async function warmUp() {
  try {
    loadParsers();
  } catch (e) {
    throw new Error('dist/의 파서가 없다. npm run build:grammar를 먼저 실행한다. (' + e.message + ')');
  }
  await parse('classDiagram\n  class A');
  await parse('sequenceDiagram\n  A->>B: x');
}
