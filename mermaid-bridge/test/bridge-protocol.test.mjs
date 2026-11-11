// 보조 프로그램 입출력 (docs/parser/bridge-protocol.md)
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { handleLine } from '../src/server.mjs';
import { parse } from '../src/parse.mjs';

test('hello', async () => {
  assert.deepEqual(await handleLine('{"id":1,"op":"hello"}'),
    { id: 1, op: 'hello', bridge: '1.0.0', mermaid: '12.0.0', schema: 1 });
});

test('parse 응답의 result는 parse()와 같다', async () => {
  const text = 'classDiagram\n  class A\n  A <|-- B';
  const res = await handleLine(JSON.stringify({ id: 7, op: 'parse', text }));
  assert.equal(res.id, 7);
  assert.equal(res.op, 'parse');
  assert.ok(Number.isInteger(res.ms) && res.ms >= 0);
  assert.deepEqual(res.result, await parse(text));
});

test('잘못된 요청은 op error', async () => {
  assert.deepEqual(await handleLine('not json'), { id: null, op: 'error', message: '요청이 JSON이 아니다' });
  assert.deepEqual(await handleLine('{"op":"hello"}'), { id: null, op: 'error', message: 'id는 정수여야 한다' });
  assert.deepEqual(await handleLine('{"id":3,"op":"nope"}'), { id: 3, op: 'error', message: '알 수 없는 op: nope' });
  assert.deepEqual(await handleLine('{"id":4,"op":"parse","text":5}'), { id: 4, op: 'error', message: 'text는 문자열이어야 한다' });
});

test('보조 프로그램: 한 줄 요청 → 한 줄 응답, 입력이 닫히면 0으로 끝난다', async () => {
  const main = fileURLToPath(new URL('../src/main.mjs', import.meta.url));
  const child = spawn(process.execPath, [main], { stdio: ['pipe', 'pipe', 'pipe'] });
  let out = '';
  child.stdout.setEncoding('utf8');
  child.stdout.on('data', (d) => { out += d; });
  const lines = [
    { id: 1, op: 'hello' },
    { id: 2, op: 'parse', text: 'sequenceDiagram\n  A->>B: 안녕\n  B-->>A: 응답' },
    { id: 3, op: 'parse', text: 'classDiagram\n  class A {\n' },
  ];
  child.stdin.write(lines.map((l) => JSON.stringify(l)).join('\n') + '\n');
  child.stdin.end();
  const code = await new Promise((resolve) => child.on('close', resolve));
  assert.equal(code, 0);
  const res = out.trim().split('\n').map((l) => JSON.parse(l));
  assert.deepEqual(res.map((r) => [r.id, r.op]), [[1, 'hello'], [2, 'parse'], [3, 'parse']]);
  assert.equal(res[1].result.ok, true);
  assert.equal(res[1].result.statements[0].text, '안녕');
  assert.equal(res[2].result.ok, false);
});
