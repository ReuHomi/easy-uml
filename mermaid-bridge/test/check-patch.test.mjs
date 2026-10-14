// check-patch.mjs의 checkGrammar가 OK, MISMATCH, ERROR를 구분하는지 확인한다.
// 각 테스트는 grammar 폴더를 임시 폴더에 복사해서 쓴다. 저장소의 파일은 고치지 않는다.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { cpSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { NAMES, checkGrammar } from '../scripts/check-patch.mjs';

const grammarDir = join(dirname(fileURLToPath(import.meta.url)), '..', 'grammar');

function withGrammarCopy(t) {
  const work = mkdtempSync(join(tmpdir(), 'easy-uml-check-patch-test-'));
  t.after(() => rmSync(work, { recursive: true, force: true }));
  const copy = join(work, 'grammar');
  cpSync(grammarDir, copy, { recursive: true });
  return copy;
}

test('check-patch: 그대로 복사한 폴더는 두 문법 모두 OK', (t) => {
  const copy = withGrammarCopy(t);
  for (const name of NAMES) {
    assert.deepEqual(checkGrammar(name, copy), { status: 'OK' });
  }
});

test('check-patch: 수정본 첫 줄이 다르면 MISMATCH, firstDiffLine 1', (t) => {
  const copy = withGrammarCopy(t);
  const path = join(copy, 'patched', 'classDiagram.jison');
  writeFileSync(path, 'X' + readFileSync(path, 'utf8'));
  const result = checkGrammar('classDiagram', copy);
  assert.equal(result.status, 'MISMATCH');
  assert.equal(result.firstDiffLine, 1);
});

test('check-patch: 차이 파일이 없으면 ERROR 파일 없음', (t) => {
  const copy = withGrammarCopy(t);
  rmSync(join(copy, 'patches', 'sequenceDiagram.diff'));
  const result = checkGrammar('sequenceDiagram', copy);
  assert.equal(result.status, 'ERROR');
  assert.ok(result.detail.startsWith('파일 없음:'), result.detail);
});

test('check-patch: 차이 파일이 깨지면 ERROR git apply 실패', (t) => {
  const copy = withGrammarCopy(t);
  writeFileSync(join(copy, 'patches', 'sequenceDiagram.diff'), 'garbage');
  const result = checkGrammar('sequenceDiagram', copy);
  assert.equal(result.status, 'ERROR');
  assert.ok(result.detail.startsWith('git apply 실패:'), result.detail);
});
