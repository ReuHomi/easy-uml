// 시퀀스 다이어그램: 고친 문법으로 해석하고, 공식 SequenceDB + 위치를 모델 JSON으로 바꾼다.
import { unprep } from './prep.mjs';
import { extractComments } from './comments.mjs';
import { SCHEMA } from './class.mjs';

// SequenceDB LINETYPE 번호 → 약속 문서 5절 이름
const LT = {
  0: 'solid', 1: 'dotted', 3: 'solid_cross', 4: 'dotted_cross', 5: 'solid_open', 6: 'dotted_open',
  24: 'solid_point', 25: 'dotted_point', 33: 'bidirectional_solid', 34: 'bidirectional_dotted',
};
const BLOCK_START = { 10: 'loop', 12: 'alt', 15: 'opt', 19: 'par', 32: 'par_over', 22: 'rect', 27: 'critical', 30: 'break' };
const BLOCK_DIVIDER = { 13: 'alt', 20: 'par', 28: 'critical' };
const BLOCK_END = { 11: 'loop', 14: 'alt', 16: 'opt', 21: 'par', 23: 'rect', 29: 'critical', 31: 'break' };
const PLACEMENT = { 0: 'leftOf', 1: 'rightOf', 2: 'over' };
const NOTE = 2;
const ACTIVE_START = 17;
const ACTIVE_END = 18;
const AUTONUMBER = 26;
// apply 인자 type → 약속 문서 9절 unsupported.feature
const UNSUPPORTED = {
  boxStart: 'box', createParticipant: 'create', destroyParticipant: 'destroy',
  addLinks: 'links', addALink: 'link', addProperties: 'properties', addDetails: 'details',
  sequenceIndex: 'autonumber',
};

/**
 * Purpose:  시퀀스 코드 → 모델 JSON. 문법 오류는 예외로 던진다(parse.mjs가 오류 결과로 바꾼다).
 * Requires: db는 freshDb('sequence'). parser는 dist/sequenceParser.cjs의 parser.
 *           text == prep(src).text && marks == prep(src).marks
 *           && ranger == makeRanger(src, prep(src).lineOffset)
 * Ensures:  result.ok == true && result.kind == 'sequence'
 *           && statements는 코드 순서 && 모든 range는 원문(src) 기준
 *           && participant·statement의 모든 이름은 marks로 복원
 *           && participant label과 message text의 표시 문자도 marks로 복원
 * Effects:  db(loc, apply 포함)와 parser.yy를 바꾼다
 * Contract: docs/contracts/model-json.md
 */
export function sequenceModel(db, parser, text, ranger, marks) {
  const R = ranger;
  const unsupported = [];

  // 고친 문법은 문장 객체에 yy.loc(값, 위치)로 위치를 준다. 객체에 loc 속성으로 붙인다.
  db.loc = (v, l) => {
    for (const o of Array.isArray(v) ? v : [v]) {
      if (o && typeof o === 'object' && !Array.isArray(o) && !o.loc) o.loc = l;
    }
  };
  // apply가 만든 메시지 기록에 문장의 위치를 옮겨 붙인다.
  const orig = db.apply.bind(db);
  db.apply = (p) => {
    if (Array.isArray(p)) return p.forEach((x) => db.apply(x));
    if (UNSUPPORTED[p.type] && p.loc) unsupported.push({ feature: UNSUPPORTED[p.type], range: R.fromLoc(p.loc) });
    const n = db.state.records.messages.length;
    orig(p);
    for (const m of db.state.records.messages.slice(n)) m.loc = p.loc;
    if (p.type === 'addParticipant' || p.type === 'createParticipant') {
      const a = db.state.records.actors.get(p.actor);
      if (a && !a.loc) {
        a.loc = p.loc;
        a.declared = !!p.draw;
      }
    }
  };
  parser.yy = db;
  parser.parse(text);

  const participants = [...db.state.records.actors.values()].map((a) => ({
    name: unprep(a.name, marks),
    label: unprep(typeof a.description === 'string' ? a.description : a.description?.text ?? a.name, marks),
    type: a.type,
    declared: !!a.declared,
    range: R.fromLoc(a.loc),
  }));

  const statements = [];
  for (const m of db.state.records.messages) {
    const r = R.fromLoc(m.loc);
    const t = m.type;
    const msg = typeof m.message === 'string' ? unprep(m.message, marks) : '';
    if (t === AUTONUMBER) continue;
    if (t === NOTE) {
      statements.push({
        type: 'note', placement: PLACEMENT[m.placement] ?? null,
        participants: [...new Set([m.from, m.to].filter(Boolean).map((name) => unprep(name, marks)))], text: msg, range: r,
      });
      continue;
    }
    if (t === ACTIVE_START || t === ACTIVE_END) {
      statements.push({ type: t === ACTIVE_START ? 'activate' : 'deactivate', participant: unprep(m.from, marks), range: r });
      continue;
    }
    // 블록 줄은 문장 위치가 블록 전체를 덮으므로, 그 블록의 첫 줄·끝 줄만 범위로 준다.
    if (BLOCK_START[t]) {
      statements.push({ type: 'blockStart', block: BLOCK_START[t], text: msg, range: R.lineRange(r.start.line) });
      continue;
    }
    if (BLOCK_DIVIDER[t]) {
      statements.push({ type: 'blockDivider', block: BLOCK_DIVIDER[t], text: msg, range: R.lineRange(r.start.line) });
      continue;
    }
    if (BLOCK_END[t]) {
      statements.push({ type: 'blockEnd', block: BLOCK_END[t], range: R.lineRange(r.end.line) });
      continue;
    }
    statements.push({
      type: 'message', from: unprep(m.from, marks), to: unprep(m.to, marks),
      lineType: LT[t] ?? 'type_' + t, text: msg, range: r,
    });
  }

  return {
    schema: SCHEMA,
    ok: true,
    kind: 'sequence',
    participants,
    statements,
    comments: extractComments(R),
    unsupported,
  };
}
