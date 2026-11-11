// 성능 목표: 클래스 50개(멤버 3개씩, 관계 49개)를 1초 안에 해석한다. 첫 해석(준비)은 재지 않는다.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { parse } from '../src/parse.mjs';

test('클래스 50개 1초 안', async () => {
  let s = 'classDiagram\n';
  for (let i = 0; i < 50; i++) s += `  class C${i} {\n    +String name${i}\n    -int count\n    +run(x) void\n  }\n`;
  for (let i = 1; i < 50; i++) s += `  C${i - 1} <|-- C${i}\n`;
  await parse('classDiagram\n  class W');
  const t0 = performance.now();
  const r = await parse(s);
  const ms = performance.now() - t0;
  assert.equal(r.ok, true);
  assert.equal(r.classes.length, 50);
  assert.equal(r.relations.length, 49);
  assert.ok(ms < 1000, ms.toFixed(0) + 'ms');
});
