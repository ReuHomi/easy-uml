import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { test } from 'node:test';

const script = fileURLToPath(new URL('../scripts/check-patch.mjs', import.meta.url));
const bridgeDir = dirname(dirname(fileURLToPath(import.meta.url)));
const gitProbe = spawnSync('git', ['--version'], { encoding: 'utf8' });
const skipReason = gitProbe.error
  ? `git unavailable: ${gitProbe.error.message}`
  : gitProbe.status !== 0
    ? `git unavailable: ${(gitProbe.stderr || gitProbe.stdout || 'git --version failed').trim()}`
    : false;

test('check-patch succeeds when parent Git config sets core.autocrlf=true', { skip: skipReason }, () => {
  const child = spawnSync(process.execPath, [script], {
    cwd: bridgeDir,
    encoding: 'utf8',
    env: {
      ...process.env,
      GIT_CONFIG_COUNT: '1',
      GIT_CONFIG_KEY_0: 'core.autocrlf',
      GIT_CONFIG_VALUE_0: 'true',
    },
  });

  assert.ifError(child.error);
  assert.equal(child.status, 0, `${child.stdout}\n${child.stderr}`);
});
