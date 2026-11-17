# 통합 테스트

- 영역: parser (공통 업무). 다른 영역은 자기 변환이 들어오면 이 틀에 테스트를 더한다.
- 위치: `umlet-standalone/src/test/java/com/easyuml/parser/integration/`
- 실행: 빌드 명령과 함께 돈다. Node와 `mermaid-bridge`의 `npm ci`, `npm run build:grammar`가 준비되지 않으면 건너뛴다. CI는 준비한 뒤 돌린다.

## 1. 무엇을 확인하나

영역 하나의 계산이 맞는지는 그 영역의 테스트가 확인한다. 통합 테스트는 **영역 사이가 이어지는지**만 확인한다.

```
코드 글 → NodeMermaidParser(진짜 파서) → ClassDiagramConverter.convert → 요소 명세
              ↑ 배치 주석(%% @layout) → 고정 위치
```

- 화면(캔버스)은 띄우지 않는다. 캔버스에 넣는 단계와 화면 동작은 app의 테스트와 손 확인이 맡는다.
- 좌표 값, 상자 크기 같은 계산 값은 기대 값으로 적지 않는다. "위치가 유지된다", "key가 모델과 짝이 맞는다" 같은 성질을 본다.

## 2. 도우미

`PipelineSupport`

| 함수 | 뜻 |
| --- | --- |
| `nodeReady()` | 진짜 파서를 쓸 수 있는지 |
| `draw(parser, text, previous)` | 글을 해석하고 클래스 변환까지 한 결과 |
| `fixedPositions(model)` | 배치 주석 → 고정 위치. 같은 이름은 첫 줄이 이긴다(`layout-comment.md` 4절). **sync의 읽기 함수가 생기면 지우고 그것을 쓴다** |
| `MEASURER` | 글꼴에 흔들리지 않는 글 너비 측정기 |

## 3. 요구사항과 테스트

상태: 자동(자동 테스트 있음), 일부(자료 흐름만 자동, 화면은 손 확인), 손(손 확인만), 없음(기능이 아직 없음).

| 요구사항 | 확인하는 곳 | 테스트 | 상태 |
| --- | --- | --- | --- |
| R1 클래스 다이어그램 | 통합 | `everyClassExampleHasKeysPairedWithModel`, `textAIsParsedAndDrawn` | 자동 |
| R1 시퀀스 다이어그램 | 파서까지만: `NodeMermaidParserTest` | sequence 변환이 들어오면 `SequencePipelineTest` | 일부 |
| R2 선이 상자를 따라옴 | class: 끝점이 상자에 붙는지. 통합: 상자가 옮겨지면 선이 다시 계산됨 | `movedBoxRoundTripThroughComment` | 일부 |
| R3 코드창 + 캔버스 화면 | app | - | 손 |
| R4 코드로 그리고 캔버스에서 다듬기 | 통합(코드 → 요소 명세) | `textAIsParsedAndDrawn` | 일부 |
| R5 코드 수정 → 캔버스, 기존 배치 유지 | 통합 | `addedClassKeepsExistingPositions` | 일부 |
| R5 캔버스 수정 → 코드 | 통합(주석 → 위치만). 이동 감지와 되쓰기는 sync | `layoutCommentReachesConverter`, `movedBoxRoundTripThroughComment` | 일부 |
| R6 Mermaid 호환 | `mermaid-bridge/test`: 공식 예제 76개 비교 | `diff.test.mjs`, `bridge-compat.test.mjs` | 자동 |
| R7 코드 수정 기능, 오류 안내 | 통합(오류 위치). 표시는 app | `syntaxErrorHasPosition` | 일부 |
| R10 노드 위치 | 통합(주석 → 위치) | `layoutCommentReachesConverter` | 일부 |
| R11 노드 크기, R12 글자 크기, R13 선 경로 | sync, app | - | 없음 |
| R14 흑백, R15 색 4가지 이상 | 통합(색 문장 → 패널 글). 4가지 색 확인은 class | `colorStatementReachesPanelText` | 일부 |
| R16 저장, R17 똑같이 다시 열기 | app, sync | - | 없음 |
| R18 PNG·JPG | app | - | 없음 |
| R19 인터넷 없이 동작 | 설치 묶음 | - | 손 |
| R20 단축키 | app | - | 없음 |
| 반응 속도 | 통합: 클래스 50개 3초 안 | `fiftyClassesAreDrawnWithinThreeSeconds` | 자동 |

`sameTextGivesSameLayout`(같은 글은 같은 그림)은 위 요구사항 어느 행에도 직접 대응하지 않는다. 다시 맞추기와 고정 위치 테스트가 기대는 바탕 성질이다.

## 4. 테스트를 더하는 방법

- sequence: `SequenceDiagramConverter.convert`가 들어오면 `SequencePipelineTest`를 만든다. 예시 06, 07과 예시에 없는 글 하나로 key 목록과 결정성을 본다.
- sync: 배치 주석 읽기 함수가 들어오면 `PipelineSupport.fixedPositions`를 그것으로 바꾼다. 쓰기 함수가 들어오면 `movedBoxRoundTripThroughComment`의 "주석 줄 붙이기"를 그 함수 호출로 바꾼다. 그러면 "옮김 → 되쓰기 → 다시 해석 → 같은 위치" 왕복이 자동으로 확인된다.
- 통합 테스트가 실패하면 먼저 어느 영역의 동작인지 가린다. 테스트의 기대 값을 고쳐서 통과시키지 않는다.
