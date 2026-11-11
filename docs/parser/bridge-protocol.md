# 브리지 입출력 형식 (parser 내부)

- 영역: parser. Java `NodeMermaidParser`와 Node `mermaid-bridge/src/main.mjs` 사이의 약속이다.
- 다른 영역은 이 형식을 직접 쓰지 않는다. 다른 영역은 `MermaidParser.parse(text)`만 부른다.
- 결과(`result`)의 형식은 `docs/contracts/model-json.md`를 따른다.

## 1. 실행

```
node mermaid-bridge/src/main.mjs
```

- 실행 전에 `mermaid-bridge`에서 `npm ci`와 `npm run build:grammar`가 끝나 있어야 한다. `dist/`가 없으면 시작할 때 표준 오류에 `[bridge] fatal: …`을 쓰고 종료 코드 1로 끝난다.
- 시작할 때 파서를 읽고 클래스·시퀀스를 한 번씩 해석해 둔다(약 1초). 그동안 들어온 요청은 기다렸다가 처리한다.
- 표준 입력이 닫히면 남은 요청을 처리하고 종료 코드 0으로 끝난다.

## 2. 주고받는 방식

- 표준 입력: 한 줄에 JSON 요청 하나. UTF-8. 빈 줄은 무시한다.
- 표준 출력: 한 줄에 JSON 응답 하나. UTF-8. 응답만 쓴다.
- 표준 오류: 로그. 형식을 약속하지 않는다.
- 요청은 받은 순서대로 하나씩 처리하고, 응답도 같은 순서로 쓴다.
- 코드 글 안의 줄바꿈은 JSON 문자열 안에서 `\n`으로 적히므로 요청 한 줄이 깨지지 않는다.

## 3. 요청

| op | 칸 | 설명 |
| --- | --- | --- |
| `hello` | `id` | 버전 확인 |
| `parse` | `id`, `text` | `text`(문자열)를 해석 |

- `id`는 정수다. 응답에 그대로 돌아온다.

## 4. 응답

```
{"id":1,"op":"hello","bridge":"1.0.0","mermaid":"12.0.0","schema":1}
{"id":2,"op":"parse","ms":21,"result":{ …모델 JSON… }}
{"id":3,"op":"error","message":"…"}
```

| op | 언제 | 칸 |
| --- | --- | --- |
| `hello` | `hello` 요청 | `bridge`(브리지 버전), `mermaid`(고정한 mermaid 버전), `schema`(모델 JSON 판 번호) |
| `parse` | `parse` 요청 | `ms`(해석에 걸린 밀리초, 정수), `result`(모델 JSON) |
| `error` | 요청 형식이 틀림, 모르는 `op`, 브리지 내부 결함 | `message` |

- 문법 오류는 `error`가 아니다. `op: "parse"`이고 `result.ok == false`다.
- 요청이 JSON이 아니거나 `id`가 정수가 아니면 `id`는 `null`이다.

## 5. Java 쪽 규칙 (`NodeMermaidParser`)

- 시작 직후 `hello`를 보내고 `schema`가 1인지 확인한다. 다르면 쓰지 않는다.
- 응답을 시간 제한 안에 받지 못하거나 프로그램이 끝나 있으면, 프로그램을 끝내고 다음 요청 때 다시 띄운다.
- 받은 응답의 `id`가 보낸 `id`와 다르면 버리고 계속 기다린다.
