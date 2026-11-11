// 공식 mermaid 12.0.0과 고친 문법 파서를 준비한다.
// 공식 DB(ClassDB, SequenceDB)는 그대로 쓰고, 해석만 고친 문법 파서로 한다.
import { createRequire } from 'node:module';
import { JSDOM } from 'jsdom';

const require = createRequire(import.meta.url);

// mermaid는 import될 때 window와 document를 찾는다. 그래서 import 전에 만든다.
const dom = new JSDOM('<!doctype html><body></body>');
globalThis.window = dom.window;
globalThis.document = dom.window.document;

const { default: mermaid } = await import('mermaid');
mermaid.initialize({ startOnLoad: false });

let parsers = null;

/**
 * Purpose:  npm run build:grammar가 만든 dist/의 파서 두 개를 한 번만 읽는다.
 * Requires: dist/classParser.cjs, dist/sequenceParser.cjs가 있다
 * Ensures:  result.class, result.sequence는 Jison parser 객체
 * Effects:  처음 한 번 파일을 읽는다
 */
export function loadParsers() {
  if (!parsers) {
    parsers = {
      class: require('../dist/classParser.cjs').parser,
      sequence: require('../dist/sequenceParser.cjs').parser,
    };
  }
  return parsers;
}

/**
 * Purpose:  비어 있는 공식 DB를 얻는다. mermaid는 DB를 직접 만드는 공개 함수가 없어서,
 *           짧은 코드를 한 번 해석해 DB를 얻고 비운다. 이 우회는 이 함수 한 곳에만 둔다.
 * Requires: kind == 'class' || kind == 'sequence'
 * Ensures:  result는 clear()된 공식 DB
 * Effects:  mermaid 내부 상태를 읽는다
 */
export async function freshDb(kind) {
  const seed = kind === 'class' ? 'classDiagram\n  class Tmp' : 'sequenceDiagram\n  A->>B: x';
  const d = await mermaid.mermaidAPI.getDiagramFromText(seed);
  d.db.clear();
  return d.db;
}
