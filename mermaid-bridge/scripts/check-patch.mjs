// 차이 파일을 원본 문법에 적용한 결과가 저장소의 수정본 문법과 같은지 확인한다.
// 명령줄 종료 코드: OK 0, MISMATCH 1, ERROR 2 (가장 나쁜 결과를 따른다).
import { spawnSync } from 'node:child_process';
import { copyFileSync, existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

export const NAMES = ['classDiagram', 'sequenceDiagram'];

const EXIT_CODES = { OK: 0, MISMATCH: 1, ERROR: 2 };

/**
 * Purpose:  upstream/<name>.jison + patches/<name>.diff 적용 결과가 patched/<name>.jison과 같은지 판정한다.
 * Requires: typeof name === 'string' && grammarDir는 upstream/, patches/, patched/를 둘 grammar 폴더 경로
 * Ensures:  result는 아래 셋 중 하나이고, 예외를 던지지 않는다.
 *           { status: 'OK' }  ⇔ 적용 결과의 줄 배열 == 수정본의 줄 배열
 *           { status: 'MISMATCH', firstDiffLine, expected, actual }
 *             firstDiffLine == 처음 달라진 줄 번호(1부터), expected == 적용 결과의 그 줄,
 *             actual == 수정본의 그 줄. 줄이 없으면 '(없음)'
 *           { status: 'ERROR', detail }
 *             세 파일 중 없는 것이 있으면 detail == '파일 없음: <경로>'
 *             git apply가 실패하면 detail == 'git apply 실패: <git 오류 출력>'
 * Effects:  grammarDir의 파일을 읽는다. 운영체제 임시 폴더에 폴더를 만들고, 성공·실패와 관계없이 지운다.
 *           git 실행 파일을 호출한다.
 */
export function checkGrammar(name, grammarDir) {
  const upstream = join(grammarDir, 'upstream', `${name}.jison`);
  const patch = resolve(grammarDir, 'patches', `${name}.diff`);
  const patched = join(grammarDir, 'patched', `${name}.jison`);
  for (const path of [upstream, patch, patched]) {
    if (!existsSync(path)) return { status: 'ERROR', detail: `파일 없음: ${path}` };
  }

  let work;
  try {
    work = mkdtempSync(join(tmpdir(), 'easy-uml-check-patch-'));
    const targetDir = join(work, 'mermaid-bridge', 'grammar', 'patched');
    mkdirSync(targetDir, { recursive: true });
    const target = join(targetDir, `${name}.jison`);
    copyFileSync(upstream, target);

    const git = spawnSync('git', ['-c', 'core.autocrlf=false', 'apply', patch], { cwd: work, encoding: 'utf8' });
    if (git.error || git.status !== 0) {
      const output = git.error ? git.error.message : (git.stderr || git.stdout).trim();
      return { status: 'ERROR', detail: `git apply 실패: ${output}` };
    }

    return compareLines(readFileSync(target, 'utf8'), readFileSync(patched, 'utf8'));
  } catch (err) {
    return { status: 'ERROR', detail: String(err?.message ?? err) };
  } finally {
    if (work) rmSync(work, { recursive: true, force: true });
  }
}

function compareLines(applied, patched) {
  const expectedLines = applied.split('\n');
  const actualLines = patched.split('\n');
  const length = Math.max(expectedLines.length, actualLines.length);
  for (let i = 0; i < length; i++) {
    if (expectedLines[i] !== actualLines[i]) {
      return {
        status: 'MISMATCH',
        firstDiffLine: i + 1,
        expected: expectedLines[i] ?? '(없음)',
        actual: actualLines[i] ?? '(없음)',
      };
    }
  }
  return { status: 'OK' };
}

function formatResult(name, result) {
  if (result.status === 'OK') return `${name}: OK`;
  if (result.status === 'MISMATCH') {
    return [
      `${name}: MISMATCH (patched ${result.firstDiffLine}번째 줄)`,
      `  기대: ${result.expected}`,
      `  실제: ${result.actual}`,
    ].join('\n');
  }
  return `${name}: ERROR ${result.detail}`;
}

function main() {
  const grammarDir = join(dirname(fileURLToPath(import.meta.url)), '..', 'grammar');
  let exitCode = EXIT_CODES.OK;
  for (const name of NAMES) {
    const result = checkGrammar(name, grammarDir);
    console.log(formatResult(name, result));
    exitCode = Math.max(exitCode, EXIT_CODES[result.status]);
  }
  process.exitCode = exitCode;
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main();
}
