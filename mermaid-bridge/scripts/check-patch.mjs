// 차이 파일을 원본 문법에 적용한 결과가 저장소의 수정본 문법과 바이트 단위로 같은지 확인한다.
import { execFileSync } from 'node:child_process';
import { copyFileSync, mkdirSync, mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const grammarDir = join(root, 'grammar');
const names = ['classDiagram', 'sequenceDiagram'];

function patchMatches(name) {
  const work = mkdtempSync(join(tmpdir(), 'easy-uml-check-patch-'));
  try {
    const targetDir = join(work, 'mermaid-bridge', 'grammar', 'patched');
    mkdirSync(targetDir, { recursive: true });
    const target = join(targetDir, `${name}.jison`);
    copyFileSync(join(grammarDir, 'upstream', `${name}.jison`), target);
    execFileSync('git', ['apply', join(grammarDir, 'patches', `${name}.diff`)], { cwd: work, stdio: 'inherit' });
    return readFileSync(target).equals(readFileSync(join(grammarDir, 'patched', `${name}.jison`)));
  } catch {
    return false;
  } finally {
    rmSync(work, { recursive: true, force: true });
  }
}

let failed = false;
for (const name of names) {
  const ok = patchMatches(name);
  console.log(`${name}: ${ok ? 'OK' : 'MISMATCH'}`);
  if (!ok) failed = true;
}
if (failed) process.exitCode = 1;
