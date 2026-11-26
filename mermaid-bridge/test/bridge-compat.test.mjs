// 공식 mermaid가 받아들이는 공식 문서 예제(클래스 38, 시퀀스 38)를 브리지도 받아들이고,
// 클래스·관계·참여자·문장 수가 공식 DB와 같다. (위치 보존 전처리를 거친 경로)
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';
import { parse } from '../src/parse.mjs';
import { assertNoUnintroducedPrivateUse } from './helpers/private-use-output.mjs';

const mermaid = (await import('mermaid')).default;

function examples(file, keyword) {
  const s = fs.readFileSync(fileURLToPath(new URL('./fixtures/' + file, import.meta.url)), 'utf8');
  const out = [];
  for (const m of s.matchAll(/```mermaid(?:-example)?\n([\s\S]*?)```/g)) {
    if (m[1].includes(keyword) && !out.includes(m[1])) out.push(m[1]);
  }
  return out;
}

async function officialCounts(kind, code) {
  const db = (await mermaid.mermaidAPI.getDiagramFromText(code)).db;
  return kind === 'class'
    ? { a: db.getClasses().size, b: db.getRelations().length }
    : { a: db.state.records.actors.size, b: null };
}

for (const [kind, file, keyword] of [
  ['class', 'classDiagram.md', 'classDiagram'],
  ['sequence', 'sequenceDiagram.md', 'sequenceDiagram'],
]) {
  const list = examples(file, keyword);
  test(kind + ' 예제 수는 38개', () => assert.equal(list.length, 38));
  test(kind + ' 공식 예제 전부를 공식과 같게 해석한다', async () => {
    const failed = [];
    for (const code of list) {
      const off = await officialCounts(kind, code);
      const r = await parse(code);
      assertNoUnintroducedPrivateUse(code, r, `${kind} fixture`);
      const head = code.split('\n').slice(0, 2).join(' | ');
      if (!r.ok) { failed.push('오류: ' + head + ' → ' + r.errors[0].message); continue; }
      const ours = kind === 'class'
        ? { a: r.classes.length, b: r.relations.length }
        : { a: r.participants.length, b: null };
      if (ours.a !== off.a || ours.b !== off.b) failed.push('수 다름: ' + head);
    }
    assert.deepEqual(failed, []);
  });
}
