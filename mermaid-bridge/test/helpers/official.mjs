// 공식 mermaid 12.0.0 DB와 컴파일된 수정본 파서를 같은 조건으로 돌리기 위한 테스트 도우미.
import { readFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { JSDOM } from 'jsdom';

// mermaid는 import 시점에 브라우저 전역을 찾으므로 import보다 먼저 넣는다.
const dom = new JSDOM('<!DOCTYPE html><html><body></body></html>');
globalThis.window = dom.window;
globalThis.document = dom.window.document;

const { default: mermaid } = await import('mermaid');
mermaid.initialize({ startOnLoad: false });

const root = join(dirname(fileURLToPath(import.meta.url)), '..', '..');

const seedCode = {
  class: 'classDiagram\n  class Tmp',
  sequence: 'sequenceDiagram\n  A->>B: x',
};

export async function freshDb(kind) {
  const diagram = await mermaid.mermaidAPI.getDiagramFromText(seedCode[kind]);
  const db = diagram.db;
  db.clear();
  return db;
}

export async function officialDb(code) {
  const diagram = await mermaid.mermaidAPI.getDiagramFromText(code);
  return diagram.db;
}

export function loadParsers() {
  const require = createRequire(import.meta.url);
  return {
    classParser: require(join(root, 'dist', 'classParser.cjs')).parser,
    sequenceParser: require(join(root, 'dist', 'sequenceParser.cjs')).parser,
  };
}

// 출처: mermaid 12.0.0 packages/mermaid/src/utils.ts의 encodeEntities (MIT License, Copyright (c) 2014 - 2022 Knut Sveidqvist)
function encodeEntities(text) {
  let txt = text;
  txt = txt.replace(/style.*:\S*#.*;/g, (s) => s.substring(0, s.length - 1));
  txt = txt.replace(/classDef.*:\S*#.*;/g, (s) => s.substring(0, s.length - 1));
  txt = txt.replace(/#\w+;/g, (s) => {
    const inner = s.substring(1, s.length - 1);
    return /^\+?\d+$/.test(inner) ? 'ﬂ°°' + inner + '¶ß' : 'ﬂ°' + inner + '¶ß';
  });
  return txt;
}

/**
 * Purpose:  공식 getDiagramFromText가 파서에 넘기는 글과 같은 글을 만든다. 비교 테스트 전용.
 * Requires: typeof code === 'string'
 * Ensures:  result === trimStart(encodeEntities(dropFrontmatter(normalizeEol(code)))) + '\n'
 *           위치는 보존하지 않는다(줄·칸이 원문과 달라질 수 있음).
 * Effects:  없음
 */
export function officialLikePrep(code) {
  let text = code.replace(/\r\n|\r/g, '\n');
  const frontmatter = /^-{3}\s*\n[\s\S]*?\n-{3}\s*\n/;
  if (frontmatter.test(text)) text = text.replace(frontmatter, '');
  text = encodeEntities(text);
  return text.trimStart() + '\n';
}

function dropLoc(key, value) {
  if (key === 'loc') return undefined;
  if (value instanceof Map) return [...value.values()];
  return value;
}

/**
 * Purpose:  공식 DB와 우리 파서가 채운 DB를 비교할 수 있게 같은 모양의 JSON으로 줄인다.
 * Requires: kind ∈ {'class', 'sequence'} && db는 그 종류의 공식 DB
 * Ensures:  result는 JSON 문자열이고, 키 이름이 'loc'인 값과 그 밖의 위치 정보를 담지 않는다.
 *           Map은 값 배열(삽입 순서)로 바뀐다.
 * Effects:  db를 읽기만 한다.
 */
export function summarize(kind, db) {
  if (kind === 'class') {
    const classes = [...db.getClasses().values()].map((c) => ({
      id: c.id,
      label: c.label,
      members: c.members.map((m) => m.text),
      methods: c.methods.map((m) => m.text),
      annotations: c.annotations,
      type: c.type,
      cssClasses: c.cssClasses,
      styles: c.styles,
    }));
    const relations = db.getRelations().map((r) => ({
      id1: r.id1,
      id2: r.id2,
      title: r.title,
      relation: r.relation,
      relationTitle1: r.relationTitle1,
      relationTitle2: r.relationTitle2,
    }));
    const notes = [...db.getNotes().values()].map((n) => ({ text: n.text }));
    return JSON.stringify({ classes, relations, notes }, dropLoc);
  }
  const actors = [...db.getActors().values()].map((a) => ({
    name: a.name,
    description: a.description,
    type: a.type,
  }));
  const messages = db.getMessages().map((m) => ({
    from: m.from,
    to: m.to,
    message: m.message,
    type: m.type,
  }));
  const notes = db.state.records.notes.length;
  return JSON.stringify({ actors, messages, notes }, dropLoc);
}

export function extractExamples(mdPath, keyword) {
  const text = readFileSync(mdPath, 'utf8');
  const blocks = [...text.matchAll(/```mermaid(?:-example)?\n([\s\S]*?)```/g)].map((m) => m[1]);
  return [...new Set(blocks.filter((b) => b.includes(keyword)))];
}
