import assert from 'node:assert/strict';
import { test } from 'node:test';
import { parse } from '../src/parse.mjs';
import { prep, unprep } from '../src/prep.mjs';

const HASH_SENTINEL = '\uE000';
const SEMI_SENTINEL = '\uE001';

test('A8: literal U+E000 and U+E001 survive beside an entity', async () => {
  const memberLine = `  +field: string${HASH_SENTINEL}#59;${SEMI_SENTINEL}`;
  const source = `classDiagram\nclass A {\n${memberLine}\n}\n`;
  const prepared = prep(source);
  assert.equal(prepared.text.length, source.length);
  assert.equal(unprep(prepared.text), source);
  const result = await parse(source);

  assert.equal(result.ok, true, 'the member diagram should parse');
  const member = result.classes[0].members[0];
  const startOffset = source.indexOf('+field: string');
  const lineStart = source.lastIndexOf('\n', startOffset) + 1;
  const endOffset = source.indexOf('\n', startOffset);
  assert.deepEqual(member.range, {
    start: { line: 3, col: startOffset - lineStart, offset: startOffset },
    end: { line: 3, col: endOffset - lineStart, offset: endOffset },
  });
  assert.equal(member.text, `+field: string${HASH_SENTINEL}#59;${SEMI_SENTINEL}`);
});

test('A8: normal input keeps its existing source range', async () => {
  const source = 'classDiagram\nclass A {\n  +field: string\n}\n';
  const result = await parse(source);

  assert.equal(result.ok, true);
  assert.deepEqual(result.classes[0].members[0].range, {
    start: { line: 3, col: 2, offset: 25 },
    end: { line: 3, col: 16, offset: 39 },
  });
});
