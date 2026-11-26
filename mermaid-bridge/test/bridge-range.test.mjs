// 위치 규칙 (docs/contracts/model-json.md 1절): 줄 1부터, 칸 0부터, offset UTF-16, 끝 미포함
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';
import { parse } from '../src/parse.mjs';
import { prep } from '../src/prep.mjs';

function ranges(o, out = []) {
  if (Array.isArray(o)) o.forEach((x) => ranges(x, out));
  else if (o && typeof o === 'object') {
    if (o.start && o.end && 'offset' in o.start) out.push(o);
    else Object.values(o).forEach((x) => ranges(x, out));
  }
  return out;
}

function checkRanges(src, result) {
  const lines = src.split('\n');
  const lineStart = [0];
  for (const l of lines) lineStart.push(lineStart[lineStart.length - 1] + l.length + 1);
  for (const r of ranges(result)) {
    for (const p of [r.start, r.end]) {
      assert.ok(p.line >= 1 && p.col >= 0);
      assert.equal(p.offset, lineStart[p.line - 1] + p.col);
    }
    assert.ok(r.start.offset <= r.end.offset);
    const t = src.slice(r.start.offset, r.end.offset);
    assert.ok(t.length > 0, '빈 범위');
    assert.equal(t, t.trim(), '앞뒤 공백: ' + JSON.stringify(t));
  }
}

const dir = fileURLToPath(new URL('../../docs/contracts/examples/', import.meta.url));
for (const f of fs.readdirSync(dir).filter((f) => f.endsWith('.mmd')).sort()) {
  test('예시 위치 규칙: ' + f, async () => {
    const src = fs.readFileSync(dir + f, 'utf8');
    checkRanges(src, await parse(src));
  });
}

test('prep은 글자 수와 줄 길이를 바꾸지 않는다', () => {
  const src = '\n\n---\ntitle: T\n---\nclassDiagram\n  class A\n  A : +f(#35;x) int\n  style A fill:#f9f;\n';
  const { text, lineOffset, marks } = prep(src);
  assert.deepEqual(marks, { hash: '\uE000', semi: '\uE001' });
  assert.equal(lineOffset, 2);
  const a = src.split('\n').slice(lineOffset);
  const b = text.split('\n');
  assert.equal(b.length, a.length);
  b.forEach((l, i) => assert.equal(l.length, a[i].length, '줄 ' + (i + 1 + lineOffset)));
});

test('머리말·앞 빈 줄·엔티티·한글이 있어도 위치가 원문 기준이다', async () => {
  const src = '---\ntitle: 제목\n---\n\nclassDiagram\n  class 동물 {\n    +이름 String\n  }\n  동물 : +f(#35;) int\n  동물 <|-- 개\n';
  const r = await parse(src);
  assert.equal(r.ok, true);
  checkRanges(src, r);
  const rel = r.relations[0];
  assert.equal(src.slice(rel.range.start.offset, rel.range.end.offset), '동물 <|-- 개');
  const m = r.classes.find((c) => c.name === '동물').members.map((x) => x.text);
  assert.deepEqual(m, ['+이름 String', '+f(#35;) int']);
});

test('\\r이 있으면 오류 결과', async () => {
  const r = await parse('classDiagram\r\n  class A\r\n');
  assert.equal(r.ok, false);
  assert.equal(r.errors[0].range, null);
});

test('문법 오류의 위치는 원문 기준이다 (앞 빈 줄 포함)', async () => {
  const src = '\n\nclassDiagram\n  class A\n  A <|-- \n';
  const r = await parse(src);
  assert.equal(r.ok, false);
  checkRanges(src, r);
  assert.ok(r.errors[0].range === null || r.errors[0].range.start.line >= 3);
});
