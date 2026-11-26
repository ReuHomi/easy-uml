// 클래스 다이어그램: 고친 문법으로 해석하고, 공식 ClassDB + 위치 기록을 모델 JSON으로 바꾼다.
import { unprep } from './prep.mjs';
import { extractComments } from './comments.mjs';

export const SCHEMA = 1;

// ClassDB relation.type 번호 → 약속 문서 4절의 끝 모양 이름
const REL = { 0: 'aggregation', 1: 'extension', 2: 'composition', 3: 'dependency', 4: 'lollipop' };

// 'Animal~T~' → 'Animal', '`A B`' → 'A B'
const baseName = (k) => String(k).trim().replace(/~.*$/, '').replace(/^`|`$/g, '');

const contains = (o, i) => o.start.offset <= i.start.offset && i.end.offset <= o.end.offset;

function toMember(range, raw) {
  const t = raw.trim();
  return {
    kind: t.includes('(') ? 'method' : 'field',
    visibility: '+-#~'.includes(t[0]) ? t[0] : '',
    text: t,
    range,
  };
}

/**
 * Purpose:  클래스 코드 → 모델 JSON. 문법 오류는 예외로 던진다(parse.mjs가 오류 결과로 바꾼다).
 * Requires: db는 freshDb('class'). parser는 dist/classParser.cjs의 parser.
 *           text == prep(src).text && marks == prep(src).marks
 *           && ranger == makeRanger(src, prep(src).lineOffset)
 * Ensures:  result.ok == true && result.kind == 'class'
 *           && 모든 range는 원문(src) 기준 (줄 1부터, 칸 0부터, offset UTF-16, 끝 미포함)
 *           && DB에서 온 class·namespace·relation·style 이름은 marks로 복원
 *           && label도 marks로 복원 && 원문 범위에서 얻은 member·style text는 그대로
 *           && relations[i].index == i
 *           && styles는 코드 순서(range.start.offset 오름차순)
 *           && lollipop 관계의 from·to는 Mermaid 내부 id(interfaceN)가 아니라 코드에 적힌 이름
 * Effects:  db와 parser.yy를 바꾼다
 * Contract: docs/contracts/model-json.md
 */
export function classModel(db, parser, text, ranger, marks) {
  const ev = [];
  db.loc = (kind, key, l) => {
    if (kind === 'relation') key.loc = l;
    else ev.push({ kind, key, l });
  };
  parser.yy = db;
  parser.parse(text);

  const R = ranger;
  const by = (k) => ev.filter((e) => e.kind === k);
  const stmts = by('class').map((e) => ({ name: baseName(e.key), r: R.fromLoc(e.l) }));
  const heads = by('class-head').map((e) => ({ name: baseName(e.key), r: R.fromLoc(e.l) }));
  const mems = by('member').filter((e) => String(e.key).trim()).map((e) => ({ r: R.fromLoc(e.l) }));
  const memLines = by('member-line').map((e) => ({ name: baseName(e.key), r: R.fromLoc(e.l) }));
  const first = (arr, n) => {
    const x = arr.filter((a) => a.name === n).sort((a, b) => a.r.start.offset - b.r.start.offset)[0];
    return x ? x.r : null;
  };

  const classes = [...db.getClasses().values()].map((c) => {
    const head = first(heads, c.id);
    const stmt = first(stmts, c.id);
    const members = [];
    for (const s of stmts.filter((s) => s.name === c.id)) {
      for (const m of mems) if (contains(s.r, m.r)) members.push(toMember(m.r, R.text(m.r)));
    }
    for (const m of memLines.filter((m) => m.name === c.id)) {
      const t = R.text(m.r);
      members.push(toMember(m.r, t.slice(t.indexOf(':') + 1)));
    }
    members.sort((a, b) => a.range.start.offset - b.range.start.offset);
    return {
      name: unprep(c.id, marks),
      label: unprep(c.label, marks),
      generic: unprep(c.type || null, marks),
      annotations: [...(c.annotations || [])].map((name) => unprep(name, marks)),
      namespace: unprep(c.parent || null, marks),
      declared: !!head,
      range: { head, statement: stmt },
      members,
    };
  });

  // lollipop: Mermaid는 인터페이스 쪽 이름을 클래스로 만들지 않고 interfaceN id로 바꾼다.
  // db.interfaces의 label에 원래 이름이 있으므로 되돌린다. (약속 문서 4절)
  const iface = new Map((db.interfaces || []).map((i) => [i.id, i.label]));
  const nm = (n) => (iface.has(n) ? iface.get(n) : n);

  const relations = db.getRelations().map((x, i) => ({
    index: i,
    from: unprep(nm(x.id1), marks),
    to: unprep(nm(x.id2), marks),
    fromEnd: REL[x.relation.type1] ?? 'none',
    toEnd: REL[x.relation.type2] ?? 'none',
    line: x.relation.lineType === 1 ? 'dotted' : 'solid',
    label: x.title ? unprep(x.title, marks) : null,
    fromCardinality: x.relationTitle1 && x.relationTitle1 !== 'none' ? unprep(x.relationTitle1, marks) : null,
    toCardinality: x.relationTitle2 && x.relationTitle2 !== 'none' ? unprep(x.relationTitle2, marks) : null,
    range: R.fromLoc(x.loc),
  }));

  // 줄임 표기 `class Dog:::warm`은 cssClass 항목으로 넘긴다. 범위는 `:::warm` 부분만이다. (약속 문서 4절)
  // styleName: cssClass 문장은 원문의 마지막 낱말, 줄임 표기는 문법이 준 이름이다.
  const styles = ev
    .filter((e) => ['style', 'cssClass', 'classDef', 'cssClassInline'].includes(e.kind))
    .map((e) => {
      const r = R.fromLoc(e.l);
      const text = R.text(r);
      if (e.kind === 'cssClassInline') {
        return {
          kind: 'cssClass', targets: [unprep(baseName(e.key[0]), marks)],
          styleName: unprep(String(e.key[1]), marks), text, range: r,
        };
      }
      const rawTargets = Array.isArray(e.key)
        ? e.key
        : String(e.key).replace(/^"|"$/g, '').split(',').map((s) => s.trim());
      const targets = rawTargets.map((name) => unprep(name, marks));
      const styleName = e.kind === 'cssClass' ? unprep(text.split(/\s+/).pop(), marks) : null;
      return { kind: e.kind, targets, styleName, text, range: r };
    })
    .sort((a, b) => a.range.start.offset - b.range.start.offset);

  const namespaces = by('namespace').map((e) => ({ name: unprep(String(e.key), marks), range: R.fromLoc(e.l) }));

  const dirEv = by('direction')[0];
  const direction = dirEv ? (String(dirEv.key).match(/direction\s+(TB|BT|RL|LR)/) || [])[1] || null : null;

  // note·click은 해석은 되지만 그리지 않는다. 문장 시작부터 그 줄 끝까지를 범위로 준다.
  const unsupported = ev
    .filter((e) => ['note', 'click'].includes(e.kind))
    .map((e) => {
      const r = R.fromLoc(e.l);
      return { feature: e.kind, range: R.fromOffsets(r.start.offset, R.lineRange(r.end.line).end.offset) };
    });

  return {
    schema: SCHEMA,
    ok: true,
    kind: 'class',
    direction,
    classes,
    relations,
    namespaces,
    styles,
    comments: extractComments(R),
    unsupported,
  };
}
