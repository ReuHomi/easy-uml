// 수정본 파서가 보내는 날것 위치를 고정된 입력에 대해 확인한다.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { freshDb, loadParsers } from './helpers/official.mjs';
import { attachClassLoc, attachSequenceLoc, fmt } from './helpers/loc.mjs';

const { classParser, sequenceParser } = loadParsers();

test('class: 관계와 기록 배열의 날것 위치', async () => {
  const input = [
    'classDiagram',
    '  class Animal {',
    '    +String name',
    '    +eat() void',
    '  }',
    '  Animal <|-- Dog',
    '  A --> B : uses',
    '  A --> B : uses',
    '  Dog : +bark() void',
    '  style Dog fill:#f9f',
  ].join('\n');
  const db = await freshDb('class');
  const records = attachClassLoc(db);
  classParser.yy = db;
  classParser.parse(input);

  assert.deepEqual(
    db.getRelations().map((r) => [r.id1, r.id2, fmt(r.loc)]),
    [
      ['Animal', 'Dog', '6:2-6:17'],
      ['A', 'B', '7:2-7:16'],
      ['A', 'B', '8:2-8:16'],
    ],
  );
  assert.deepEqual(
    records.map(([kind, key, loc]) => [kind, key, fmt(loc)]),
    [
      ['class-head', 'Animal', '2:2-2:14'],
      ['member', '', '5:0-5:2'],
      ['member', '+eat() void', '4:0-4:15'],
      ['member', '+String name', '3:0-3:16'],
      ['class', 'Animal', '2:2-5:3'],
      ['member-line', 'Dog', '9:2-9:20'],
      ['style', 'Dog', '10:2-10:21'],
    ],
  );
});

test('sequence: 메시지의 날것 위치', async () => {
  const input = [
    'sequenceDiagram',
    '  participant A as Alice',
    '  A->>B: hi',
    '  loop every 1s',
    '    B-->>A: ok',
    '  end',
    '  alt yes',
    '    A->>B: go',
    '  else no',
    '    A-xB: stop',
    '  end',
  ].join('\n');
  const db = await freshDb('sequence');
  attachSequenceLoc(db);
  sequenceParser.yy = db;
  sequenceParser.parse(input);

  assert.deepEqual(
    db.state.records.messages.map((m) => [
      m.type,
      m.from ?? null,
      m.to ?? null,
      typeof m.message === 'string' ? m.message : '',
      fmt(m.loc),
    ]),
    [
      [0, 'A', 'B', 'hi', '3:2-4:0'],
      [10, null, null, 'every 1s', '4:2-6:5'],
      [1, 'B', 'A', 'ok', '5:4-6:0'],
      [11, null, null, '', '4:2-6:5'],
      [12, null, null, 'yes', '7:2-11:5'],
      [0, 'A', 'B', 'go', '8:4-9:0'],
      [13, null, null, 'no', '9:2-9:6'],
      [3, 'A', 'B', 'stop', '10:4-11:0'],
      [14, null, null, '', '7:2-11:5'],
    ],
  );
});

test('class: namespace 안 클래스의 날것 위치', async () => {
  const input = [
    'classDiagram',
    '  namespace Zoo {',
    '    class Animal {',
    '      +String name',
    '    }',
    '    class Keeper',
    '  }',
    '  Keeper --> Animal',
  ].join('\n');
  const db = await freshDb('class');
  const records = attachClassLoc(db);
  classParser.yy = db;
  classParser.parse(input);

  assert.deepEqual(
    db.getRelations().map((r) => [r.id1, r.id2, fmt(r.loc)]),
    [['Keeper', 'Animal', '8:2-8:19']],
  );
  assert.deepEqual(
    records.map(([kind, key, loc]) => [kind, key, fmt(loc)]),
    [
      ['class-head', 'Animal', '3:4-3:16'],
      ['member', '', '5:0-5:4'],
      ['member', '+String name', '4:0-4:18'],
      ['class-head', 'Keeper', '6:4-6:16'],
      ['class', 'Keeper', '6:4-6:16'],
      ['class', 'Animal', '3:4-5:5'],
      ['namespace', 'Zoo', '2:2-7:3'],
    ],
  );
});
