import assert from 'node:assert/strict';
import { test } from 'node:test';
import { parse } from '../src/parse.mjs';
import { prep } from '../src/prep.mjs';
import { assertNoUnintroducedPrivateUse } from './helpers/private-use-output.mjs';

const LITERAL = '\uE000';

test('entity in a class id and relation endpoint is stable across unrelated PUA comments', async () => {
  const source = 'classDiagram\nclass `A#59;`\nclass B\n`A#59;` --> B : links\n';
  const commented = source.replace('classDiagram\n', `classDiagram\n%% literal ${LITERAL}\n`);
  assert.deepEqual(prep(source).marks, { hash: '\uE000', semi: '\uE001' });
  assert.deepEqual(prep(commented).marks, { hash: '\uE001', semi: '\uE002' });

  const original = await parse(source);
  const withComment = await parse(commented);
  assert.equal(original.ok, true, JSON.stringify(original));
  assert.equal(withComment.ok, true, JSON.stringify(withComment));
  const identity = (result) => ({
    classes: result.classes.map((c) => c.name).sort(),
    relations: result.relations.map((r) => [r.from, r.to]),
  });
  assert.deepEqual(identity(original), { classes: ['A#59;', 'B'], relations: [['A#59;', 'B']] });
  assert.deepEqual(identity(withComment), identity(original));
  assertNoUnintroducedPrivateUse(source, original, 'class entity id');
  assertNoUnintroducedPrivateUse(commented, withComment, 'class entity id with comment');

  // LayoutComments.write appends this exact name; reparsing must retain the same model ID.
  const writtenBack = source.replace('classDiagram\n', 'classDiagram\n%% @layout A#59; 10 20\n');
  const roundTrip = await parse(writtenBack);
  assert.equal(roundTrip.ok, true, JSON.stringify(roundTrip));
  assert.deepEqual(identity(roundTrip), identity(original));
});

test('entity in a sequence participant and message endpoints is stable across unrelated PUA comments', async () => {
  const source = 'sequenceDiagram\nparticipant A#59;\nparticipant B\nA#59;->>B: call\n';
  const commented = source.replace('sequenceDiagram\n', `sequenceDiagram\n%% literal ${LITERAL}\n`);
  assert.deepEqual(prep(source).marks, { hash: '\uE000', semi: '\uE001' });
  assert.deepEqual(prep(commented).marks, { hash: '\uE001', semi: '\uE002' });

  const original = await parse(source);
  const withComment = await parse(commented);
  assert.equal(original.ok, true, JSON.stringify(original));
  assert.equal(withComment.ok, true, JSON.stringify(withComment));
  const identity = (result) => ({
    participants: result.participants.map((p) => p.name).sort(),
    messages: result.statements.filter((s) => s.type === 'message').map((s) => [s.from, s.to]),
  });
  assert.deepEqual(identity(original), { participants: ['A#59;', 'B'], messages: [['A#59;', 'B']] });
  assert.deepEqual(identity(withComment), identity(original));
  assertNoUnintroducedPrivateUse(source, original, 'sequence entity id');
  assertNoUnintroducedPrivateUse(commented, withComment, 'sequence entity id with comment');
});
