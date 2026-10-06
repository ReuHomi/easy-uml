// 공식 mermaid 문서의 예제마다 공식 DB와 수정본 파서가 채운 DB가 같은지 비교한다.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { extractExamples, freshDb, loadParsers, officialDb, officialLikePrep, summarize } from './helpers/official.mjs';

const fixtures = join(dirname(fileURLToPath(import.meta.url)), 'fixtures');
const { classParser, sequenceParser } = loadParsers();

const cases = [
  { kind: 'class', parser: classParser, md: 'classDiagram.md', keyword: 'classDiagram' },
  { kind: 'sequence', parser: sequenceParser, md: 'sequenceDiagram.md', keyword: 'sequenceDiagram' },
];

for (const { kind, parser, md, keyword } of cases) {
  test(`${kind}: 공식 문서 예제 38개가 공식 DB와 같다`, async () => {
    const examples = extractExamples(join(fixtures, md), keyword);
    assert.equal(examples.length, 38);
    let matched = 0;
    for (const example of examples) {
      const expected = summarize(kind, await officialDb(example));
      const db = await freshDb(kind);
      parser.yy = db;
      parser.parse(officialLikePrep(example));
      const actual = summarize(kind, db);
      const head = example.split('\n').slice(0, 2).join('\n');
      assert.equal(actual, expected, `예제 불일치:\n${head}`);
      matched++;
    }
    console.log(`${kind}: ${matched}/${examples.length} 일치`);
  });
}
