import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { createReadStream, createWriteStream } from 'node:fs';
import {
  closeSync, copyFileSync, mkdirSync, mkdtempSync, openSync,
  readFileSync, readdirSync, realpathSync, renameSync, rmSync, statSync, writeFileSync,
} from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
import { pipeline } from 'node:stream/promises';

const nodeRelease = 'node-v22.22.2-win-x64';
const nodeZipName = nodeRelease + '.zip';
const nodeDist = 'https://nodejs.org/dist/v22.22.2/';
// 공식 SHASUMS256.txt에 기록된 이 버전의 Windows x64 ZIP 해시.
const nodeZipSha256 = '7c93e9d92bf68c07182b471aa187e35ee6cd08ef0f24ab060dfff605fcc1c57c';
const packageName = 'easy-uml-win';
const mavenCommand = 'mvn -B -pl umlet-standalone -am clean install -P checks';

// Node 22.22.2의 Windows cpSync는 한글 경로에서 폴더를 복사하다 종료할 수 있다.
function copyDirectory(source, destination) {
  mkdirSync(destination);
  for (const entry of readdirSync(source, { withFileTypes: true })) {
    const from = join(source, entry.name);
    const to = join(destination, entry.name);
    if (entry.isDirectory()) {
      copyDirectory(from, to);
    } else if (entry.isFile()) {
      copyFileSync(from, to);
    } else {
      throw new Error('일반 파일이나 폴더가 아닙니다: ' + from);
    }
  }
}

function isFile(path) {
  return statSync(path, { throwIfNoEntry: false })?.isFile() === true;
}

function findAssembly(target) {
  const files = statSync(target, { throwIfNoEntry: false })?.isDirectory()
    ? readdirSync(target)
    : [];
  const archives = files.filter(name => /^umlet-standalone-\d[\w.-]*\.zip$/.test(name)
    && isFile(join(target, name)));
  if (archives.length !== 1) {
    if (archives.length > 1) console.error('standalone ZIP이 여러 개 있습니다.');
    throw new Error('먼저 ' + mavenCommand + ' 명령을 실행하세요.');
  }
  return join(target, archives[0]);
}

function run(command, args, options) {
  const result = spawnSync(command, args, { stdio: 'inherit', ...options });
  if (result.error) throw result.error;
  if (result.status !== 0) {
    throw new Error(command + ' 실행 실패 (' + (result.signal ?? result.status) + ')');
  }
}

function findExtractor() {
  const commands = process.platform === 'win32' ? ['tar.exe', 'unzip'] : ['unzip'];
  if (process.platform === 'darwin') commands.push('tar');
  for (const command of commands) {
    const args = command === 'unzip' ? ['-v'] : ['--version'];
    const result = spawnSync(command, args, { stdio: 'ignore' });
    if (result.status === 0) return command;
  }
  throw new Error('ZIP을 풀 수 있는 tar.exe 또는 unzip을 찾지 못했습니다.');
}

async function download(filename) {
  const response = await fetch(nodeDist + filename, { signal: AbortSignal.timeout(90_000) });
  if (!response.ok) throw new Error(filename + ' 다운로드 실패 (HTTP ' + response.status + ')');
  return response;
}

async function sha256(path) {
  const hash = createHash('sha256');
  for await (const chunk of createReadStream(path)) hash.update(chunk);
  return hash.digest('hex');
}

async function verifyNodeZip(path) {
  const actual = await sha256(path);
  let checksums;
  try {
    checksums = await (await download('SHASUMS256.txt')).text();
  } catch (error) {
    console.warn('경고: SHASUMS256.txt를 받지 못했습니다. ' + error.message);
    console.warn('계산한 SHA-256: ' + actual + ' (스크립트에 기록된 공식 값과 비교합니다.)');
  }
  const expected = checksums === undefined
    ? nodeZipSha256
    : checksums.match(/^([a-f0-9]{64})[ \t]+\*?node-v22\.22\.2-win-x64\.zip[ \t]*\r?$/m)?.[1];
  if (actual !== expected) {
    throw new Error(nodeZipName + ' SHA-256 검증에 실패했습니다. 계산한 값: ' + actual);
  }
}

function extractNode(extractor, zip, destination) {
  const entry = nodeRelease + '/node.exe';
  const args = extractor === 'unzip' ? ['-p', zip, entry] : ['-xOf', zip, entry];
  const output = openSync(destination, 'wx');
  try {
    run(extractor, args, { stdio: ['ignore', output, 'inherit'] });
  } finally {
    closeSync(output);
  }
  if (statSync(destination).size === 0) throw new Error('Node ZIP에 node.exe가 없습니다.');
}

function installRuntime(bridge, temp) {
  for (const name of ['package.json', 'package-lock.json']) {
    copyFileSync(join(bridge, name), join(temp, name));
  }
  const args = ['ci', '--omit=dev', '--ignore-scripts'];
  const options = { cwd: temp, env: { ...process.env, npm_config_bin_links: 'false' } };
  if (process.platform === 'win32') {
    run('cmd.exe', ['/d', '/c', 'npm ' + args.join(' ')], options);
  } else {
    run('npm', args, options);
  }
  const modules = join(temp, 'node_modules');
  const binary = readdirSync(modules, { recursive: true, withFileTypes: true })
    .find(entry => entry.isFile() && /\.(?:node|exe|dll|dylib|so(?:\.\d+)*)$/i.test(entry.name));
  if (binary) throw new Error('운영용 npm 패키지에 네이티브 바이너리가 있습니다: ' + binary.name);
}

function extractApp(extractor, assembly, directory) {
  const args = extractor === 'unzip'
    ? ['-q', assembly, 'Umlet/*', '-d', directory]
    : ['-xf', assembly, '-C', directory, 'Umlet'];
  run(extractor, args);
  const app = join(directory, 'Umlet');
  if (!isFile(join(app, 'umlet.jar'))) throw new Error('standalone ZIP에 Umlet/umlet.jar가 없습니다.');
  return app;
}

async function main(args) {
  if (process.platform !== 'win32') {
    throw new Error('Windows에서 실행하세요 (Java 런타임을 Windows용으로 만듭니다).');
  }
  if (args.length !== 0 && (args.length !== 2 || args[0] !== '--node-zip' || !args[1])) {
    throw new Error('사용법: node scripts/package-windows.mjs [--node-zip <경로>]');
  }
  const root = realpathSync(process.cwd());
  const bridge = join(root, 'mermaid-bridge');
  if (!isFile(join(bridge, 'package.json'))) throw new Error('저장소 루트에서 실행하세요.');
  const assembly = findAssembly(join(root, 'umlet-standalone', 'target'));
  if (!isFile(join(bridge, 'dist', 'classParser.cjs')) || !isFile(join(bridge, 'dist', 'sequenceParser.cjs'))) {
    throw new Error('먼저 npm run build:grammar를 실행하세요.');
  }

  const instructions = readFileSync(join(root, 'docs', 'parser', 'windows-package.md'), 'utf8')
    .match(/^## 쓰는 법[ \t]*\r?\n([\s\S]*?)(?=^## |$(?![\s\S]))/m);
  if (!instructions) throw new Error('문서에서 "쓰는 법" 절을 찾지 못했습니다.');
  const launcher = readFileSync(join(root, 'packaging', 'windows', 'easy-uml.bat'), 'utf8');
  const temp = mkdtempSync(join(tmpdir(), 'easy-uml-package-'));
  try {
    const zip = join(temp, nodeZipName);
    if (args.length === 2) {
      copyFileSync(resolve(root, args[1]), zip);
    } else {
      await pipeline((await download(nodeZipName)).body, createWriteStream(zip, { flags: 'wx' }));
    }
    await verifyNodeZip(zip);
    const extractor = findExtractor();
    console.log('ZIP 풀기: ' + extractor);
    extractNode(extractor, zip, join(temp, 'node.exe'));

    const out = join(root, 'dist-package');
    mkdirSync(out, { recursive: true });
    if (realpathSync(out) !== out) throw new Error('dist-package는 저장소 안의 실제 폴더여야 합니다.');
    const stage = mkdtempSync(join(out, '.easy-uml-'));
    try {
      const bundle = join(stage, packageName);
      const app = join(bundle, 'app');
      const packagedBridge = join(bundle, 'mermaid-bridge');
      mkdirSync(app, { recursive: true });
      mkdirSync(packagedBridge);
      mkdirSync(join(bundle, 'node'));

      const assembledApp = extractApp(extractor, assembly, temp);
      copyFileSync(join(assembledApp, 'umlet.jar'), join(app, 'umlet.jar'));
      for (const name of ['lib', 'img', 'palettes', 'custom_elements']) {
        copyDirectory(join(assembledApp, name), join(app, name));
      }
      copyFileSync(join(temp, 'node.exe'), join(bundle, 'node', 'node.exe'));

      const java = join(bundle, 'java');
      const jlink = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', 'jlink.exe') : 'jlink.exe';
      run(jlink, [
        '--add-modules', 'java.desktop,java.compiler,jdk.compiler,java.logging,java.management,java.naming,java.prefs,java.scripting,java.sql,java.xml,java.net.http,jdk.charsets,jdk.crypto.ec,jdk.unsupported',
        '--strip-debug', '--no-header-files', '--no-man-pages', '--compress=2', '--output', java,
      ]);
      if (!isFile(join(java, 'bin', 'javaw.exe')) || !isFile(join(java, 'bin', 'java.exe'))) {
        throw new Error('Java 런타임에 javaw.exe 또는 java.exe가 없습니다.');
      }

      const npmDirectory = join(stage, 'npm');
      mkdirSync(npmDirectory);
      installRuntime(bridge, npmDirectory);
      for (const name of ['package.json', 'package-lock.json']) {
        copyFileSync(join(npmDirectory, name), join(packagedBridge, name));
      }
      for (const name of ['src', 'dist']) {
        copyDirectory(join(bridge, name), join(packagedBridge, name));
      }
      renameSync(join(npmDirectory, 'node_modules'), join(packagedBridge, 'node_modules'));
      const batchText = launcher.replace(/\r?\n/g, '\r\n');
      writeFileSync(join(bundle, 'easy-uml.bat'), batchText);
      writeFileSync(join(bundle, 'easy-uml-debug.bat'), batchText);
      copyFileSync(join(root, 'LICENCE.txt'), join(bundle, 'LICENSE'));
      const readme = instructions[1].trim().replace(/\x60/g, '') + '\n';
      writeFileSync(join(bundle, 'README.txt'), readme.replace(/\r?\n/g, '\r\n'));

      const outputZipName = packageName + '.zip';
      run('jar', ['--create', '--file', outputZipName, '--no-manifest', packageName], { cwd: stage });
      const stagedZip = join(stage, outputZipName);
      const size = statSync(stagedZip).size;
      const digest = await sha256(stagedZip);
      const destination = join(out, packageName);
      rmSync(destination, { recursive: true, force: true });
      renameSync(bundle, destination);
      const outputZip = join(out, outputZipName);
      renameSync(stagedZip, outputZip);
      console.log(outputZip + ' (' + size + '바이트)');
      console.log('SHA-256: ' + digest);
    } finally {
      rmSync(stage, { recursive: true, force: true });
    }
  } finally {
    rmSync(temp, { recursive: true, force: true });
  }
}

main(process.argv.slice(2)).catch(error => {
  console.error(error.message);
  process.exitCode = 1;
});
