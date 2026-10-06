// 수정본 문법(grammar/patched)을 jison으로 컴파일해 dist/에 CommonJS 파서를 쓴다.
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import jison from 'jison';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const targets = [
  ['classDiagram.jison', 'classParser.cjs'],
  ['sequenceDiagram.jison', 'sequenceParser.cjs'],
];

const distDir = join(root, 'dist');
mkdirSync(distDir, { recursive: true });

for (const [grammarName, outName] of targets) {
  const grammar = readFileSync(join(root, 'grammar', 'patched', grammarName), 'utf8');
  // Mermaid 빌드 설정과 같은 옵션만 쓴다.
  const source = new jison.Generator(grammar, { moduleType: 'commonjs', 'token-stack': true }).generate();
  const outPath = join(distDir, outName);
  writeFileSync(outPath, source);
  console.log(outPath);
}
