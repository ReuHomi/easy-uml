// 약속 예시 전부: 브리지 결과 == 예시 .json (docs/contracts/model-json.md 10절)
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';
import { parse } from '../src/parse.mjs';
import { assertNoUnintroducedPrivateUse } from './helpers/private-use-output.mjs';

const dir = fileURLToPath(new URL('../../docs/contracts/examples/', import.meta.url));
const names = fs.readdirSync(dir).filter((f) => f.endsWith('.mmd')).map((f) => f.slice(0, -4)).sort();

test('예시 쌍이 9개 이상 있다', () => {
  assert.ok(names.length >= 9, '예시 수: ' + names.length);
});

for (const name of names) {
  test('예시 ' + name, async () => {
    const src = fs.readFileSync(dir + name + '.mmd', 'utf8');
    const expected = JSON.parse(fs.readFileSync(dir + name + '.json', 'utf8'));
    const result = await parse(src);
    assert.deepStrictEqual(result, expected);
    assertNoUnintroducedPrivateUse(src, result, `contract ${name}`);
  });
}
