import assert from 'node:assert/strict';
import { test } from 'node:test';
import { parse } from '../src/parse.mjs';
import { prep, unprep } from '../src/prep.mjs';

const E000 = '\uE000';
const E001 = '\uE001';
const E002 = '\uE002';
const E003 = '\uE003';
const E004 = '\uE004';
const E005 = '\uE005';

test('A8: private-use literals and an adjacent entity survive class fields and labels', async () => {
  const classSource = `classDiagram\nclass Duck["label${E000}#59;${E001}${E002}${E003}"] {\n  +field: string${E000}#59;${E001}\n}\nclass Goose\nDuck --> Goose : relation${E000}${E001}\n`;
  const prepared = prep(classSource);

  assert.deepEqual(prepared.marks, { hash: E004, semi: E005 });
  assert.equal(prepared.text.length, classSource.length);
  assert.equal(unprep(prepared.text, prepared.marks), classSource);

  const result = await parse(classSource);
  assert.equal(result.ok, true, 'the class diagram should parse');
  const duck = result.classes.find((c) => c.name === 'Duck');
  assert.equal(duck.label, `label${E000}#59;${E001}${E002}${E003}`);
  assert.equal(duck.members[0].text, `+field: string${E000}#59;${E001}`);
  assert.equal(result.relations[0].label, `relation${E000}${E001}`);

  const sequenceSource = `sequenceDiagram\nparticipant A as participant ${E000}${E001}${E002}${E003}\nparticipant B\nA->>B: message ${E000}${E001}${E002}${E003}\n`;
  const sequence = await parse(sequenceSource);
  assert.equal(sequence.ok, true, 'the sequence diagram should parse');
  assert.equal(sequence.participants.find((p) => p.name === 'A').label, `participant ${E000}${E001}${E002}${E003}`);
  assert.equal(sequence.statements.find((s) => s.type === 'message').text, `message ${E000}${E001}${E002}${E003}`);
});

test('A8: identifiers containing literal U+E000 and U+E002 stay distinct', async () => {
  const left = `A${E000}`;
  const right = `A${E002}`;
  const quotedLeft = `\`${left}\``;
  const quotedRight = `\`${right}\``;
  const classSource = `classDiagram\nclass ${quotedLeft}\nclass ${quotedRight}\n${quotedLeft} --> ${quotedRight} : links\n`;
  const classResult = await parse(classSource);

  assert.equal(classResult.ok, true, JSON.stringify(classResult));
  assert.deepEqual(classResult.classes.map((c) => c.name).sort(), [left, right].sort());
  assert.equal(classResult.relations.length, 1);
  assert.equal(classResult.relations[0].from, left);
  assert.equal(classResult.relations[0].to, right);
  assert.notEqual(classResult.relations[0].from, classResult.relations[0].to);

  const sequenceSource = `sequenceDiagram\nparticipant ${left}\nparticipant ${right}\n${left}->>${right}: call\n`;
  const sequenceResult = await parse(sequenceSource);

  assert.equal(sequenceResult.ok, true);
  assert.deepEqual(sequenceResult.participants.map((p) => p.name).sort(), [left, right].sort());
  const message = sequenceResult.statements.find((s) => s.type === 'message');
  assert.equal(message.from, left);
  assert.equal(message.to, right);
  assert.notEqual(message.from, message.to);
});

test('prep selects the first two unused private-use code points without changing other literals', () => {
  const source = `classDiagram\nclass A${E000}${E002}\n`;
  const prepared = prep(source);

  assert.deepEqual(prepared.marks, { hash: E001, semi: E003 });
  assert.ok(prepared.text.includes(`${E000}${E002}`));
  assert.equal(unprep(prepared.text, prepared.marks), prepared.text);
});

test('prep reports exhausted private-use marks as a parse error', async () => {
  const rangeSize = 0xf8ff - 0xe000 + 1;
  const allPrivateUse = Array.from({ length: rangeSize }, (_, i) => String.fromCharCode(0xe000 + i)).join('');
  const source = `classDiagram\n${allPrivateUse}`;
  const message = /U\+E000\.\.U\+F8FF에서 엔티티 표시 문자 두 개를 찾지 못했다/;

  assert.throws(() => prep(source), message);
  const result = await parse(source);
  assert.equal(result.ok, false);
  assert.match(result.errors[0].message, message);
  assert.equal(result.errors[0].range, null);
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
