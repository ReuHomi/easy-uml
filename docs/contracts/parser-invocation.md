# 약속: 파서 호출과 오류 표시

- 상태: 초안
- 정하는 영역: parser, app
- 쓰는 영역: parser, app (결과를 넘겨받는 class, sequence, sync는 6절만 참고)
- 관련 약속: `model-json.md`(결과 형식)

코드창의 글이 바뀌면 app이 파서를 부르고, 결과를 캔버스에 반영하거나 오류를 보인다. 이 문서는 그 방법을 정한다.

## 1. 부르는 도구

app은 `com.easyuml.parser.ParseService` 하나만 쓴다. `NodeMermaidParser`를 직접 부르지 않는다.

| 할 일 | 코드 | 언제 |
| --- | --- | --- |
| 만들기 | `ParseService.forRepository(SwingUtilities::invokeLater, listener)` | 앱을 켤 때 한 번 |
| 미리 띄우기 | `service.warmUp()` | 만든 직후. 파서 시작에 약 1초가 걸리므로 미리 해 둔다 |
| 해석 요청 | `service.submit(코드창 글 전체)` | 코드창 글이 바뀔 때마다 |
| 탭마다 결과를 따로 받기 | `service.submit(글, (text, result) -> …)` | 요청마다 다른 곳에 결과를 보낼 때(예: 다이어그램 탭) |
| 닫기 | `service.close()` | 앱을 끌 때 한 번 |

- `submit`과 `warmUp`은 바로 돌아온다. 화면 스레드에서 불러도 화면이 멈추지 않는다.
- `listener.onResult(text, result)`는 `callbackExecutor`에서 불린다. 위 표처럼 `SwingUtilities::invokeLater`를 넘기면 화면 스레드에서 불린다.
- 요청별 듣는 쪽을 넘겨도 '가장 최신 요청 하나만 결과를 받는다'는 규칙은 같다. 옛 요청의 듣는 쪽은 불리지 않는다.

## 2. 부르는 시점

- app은 글이 바뀔 때마다 `submit`을 부른다. 기다리는 일은 `ParseService`가 한다.
- `ParseService`는 마지막 `submit` 뒤 **300ms** 동안 새 글이 없을 때 한 번 해석한다.
- 해석하는 동안 새 글이 오면, 옛 글의 결과는 버리고 새 글을 해석한다. 듣는 쪽은 **가장 최신 글의 결과만** 받는다.
- 글은 코드창 글 전체다. 줄바꿈은 `\n`만 쓴다(`JTextArea.getText()`는 `\n`을 쓴다). 파일을 열 때 `\r\n`을 `\n`으로 바꾸는 일은 app이 한다.
- 글이 비었거나 공백뿐이면 app은 `submit`을 부르지 않고 오류 표시를 지운다.

## 3. 결과 처리 (app)

`onResult(text, result)`에서:

1. `text`가 지금 코드창 글과 다르면 결과를 버린다(그 사이에 글이 또 바뀐 것이다. 곧 새 결과가 온다).
2. `result.isOk()`이면 오류 표시를 지우고, `result.getKind()`에 따라 class 또는 sequence 변환에 넘겨 캔버스에 반영한다. 변환을 부를 때 마지막으로 캔버스에 반영한 배치를 `previous`로 넘긴다. 사용자가 캔버스에서 옮긴 상자는 옮긴 위치로 넘긴다. 넘기지 않으면 다시 해석할 때마다 상자가 처음 배치로 돌아간다.
3. `result.isOk()`가 아니면 4절대로 오류를 보인다. **캔버스는 마지막으로 성공한 그림을 그대로 둔다.** 글을 치는 도중에는 대부분 문법 오류 상태이기 때문이다.

## 4. 오류 표시

- 위치: 코드창 아래의 상태 줄 한 줄.
- 내용: `result.getErrors()`의 첫 항목만 보인다.
  - `range`가 있으면: `<줄>번째 줄: <message>` (`<줄>`은 `range.start.line`, 1부터)
  - `range`가 `null`이면: `<message>`
  - 문법 오류(message가 Parse error로 시작)의 화면 문구는 `<줄>번째 줄 <칸>칸: …` 형식이다(ErrorText 규칙 1).
- 성공하면 상태 줄을 비운다.
- 코드창 안의 해당 구간 강조(`range.start.offset`~`range.end.offset`)는 선택 사항이다. 1차 범위에 넣지 않는다.

`message`의 종류:

| 종류 | 예 | 뜻 |
| --- | --- | --- |
| 문법 오류 | `Parse error on line 5:` | Mermaid 문법에 맞지 않음. `range`가 문제 낱말을 가리킨다 |
| 종류 오류 | `지원하지 않는 다이어그램 종류` | 첫 줄이 `classDiagram`·`sequenceDiagram`이 아님 |
| 파서 시작 실패 | `파서를 시작하지 못했다: …` | Node가 없거나 브리지 폴더를 찾지 못함 |
| 파서 멈춤·시간 초과 | `파서가 멈췄다. 다음 해석 때 다시 시작한다` | 다음 `submit` 때 자동으로 다시 시작한다. app은 할 일이 없다 |
| 내부 오류 | `파서 내부 오류: …` | 파서 쪽 결함. parser에 알린다 |

- 화면 문구는 `ErrorText.forUser(error, 원문)`으로 만든다.

## 5. 실행 조건

- Node v22.22.2 이상이 설치되어 있고, `mermaid-bridge`에서 `npm ci`와 `npm run build:grammar`를 한 번 실행해 두어야 한다.
- `ParseService.forRepository`는 실행 폴더에서 위로 올라가며 `mermaid-bridge` 폴더를 찾는다. 저장소 안에서 앱을 실행하면 찾는다.
- 다른 곳에서 실행할 때는 시스템 속성으로 알려 준다: `-Deasyuml.bridge.dir=<mermaid-bridge 경로>`, `-Deasyuml.node=<node 실행 파일 경로>`.
- Node가 없는 PC용 설치 묶음은 뒤에 정한다(parser, app).

## 6. 아직 정하지 않은 것

- sync가 코드창 글을 고친 뒤(배치 주석 되쓰기)의 다시 해석: 글이 바뀌었으므로 `submit`이 불린다. 이때 캔버스를 다시 그릴지, 건너뛸지는 sync 설계에서 정한다.
- 해석에 성공했지만 변환(class, sequence)에서 그리지 못한 항목(`unsupported`, `skipped`)을 사용자에게 보일지.
