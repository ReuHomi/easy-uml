// yy.loc가 없는 공식 DB에서도 수정본 파서가 그대로 동작하는지 확인한다.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { freshDb, loadParsers } from './helpers/official.mjs';

const { classParser, sequenceParser } = loadParsers();

test('class: db.loc 없이 파싱된다', async () => {
  const db = await freshDb('class');
  assert.equal(db.loc, undefined);
  classParser.yy = db;
  assert.doesNotThrow(() => classParser.parse('classDiagram\n  A <|-- B\n  class C { +x }'));
  assert.equal(db.getRelations().length, 1);
});

test('sequence: db.loc 없이 파싱된다', async () => {
  const db = await freshDb('sequence');
  assert.equal(db.loc, undefined);
  sequenceParser.yy = db;
  assert.doesNotThrow(() => sequenceParser.parse('sequenceDiagram\n  A->>B: hi\n'));
  assert.equal(db.getMessages().length, 1);
});
