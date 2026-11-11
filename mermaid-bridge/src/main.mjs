// 보조 프로그램 입구. 표준 입력으로 한 줄에 JSON 요청 하나를 받고,
// 표준 출력으로 한 줄에 JSON 응답 하나를 쓴다. 로그는 표준 오류에만 쓴다.
// 요청은 받은 순서대로 하나씩 처리한다. 표준 입력이 닫히면 끝난다.
// 형식은 docs/parser/bridge-protocol.md를 따른다.
import { createInterface } from 'node:readline';

// 표준 출력은 응답 전용이다. 라이브러리가 console로 쓰는 글은 표준 오류로 보낸다.
// 그래서 mermaid를 읽는 server.mjs는 이 설정 뒤에 동적으로 import한다.
for (const k of ['log', 'info', 'warn', 'debug', 'trace']) {
  console[k] = (...a) => process.stderr.write('[bridge:' + k + '] ' + a.join(' ') + '\n');
}

try {
  const { handleLine, warmUp } = await import('./server.mjs');
  await warmUp();
  const rl = createInterface({ input: process.stdin, crlfDelay: Infinity });
  for await (const line of rl) {
    if (!line.trim()) continue;
    const res = await handleLine(line);
    process.stdout.write(JSON.stringify(res) + '\n');
  }
} catch (e) {
  process.stderr.write('[bridge] fatal: ' + (e && e.stack ? e.stack : e) + '\n');
  process.exit(1);
}
