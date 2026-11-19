# sequence 설계: 모델 JSON → UMLet 라이프라인·메시지

입력: `docs/contracts/model-json.md` §5, 예시 `06-seq-basic`, `07-seq-blocks`
구조와 좌표 기준은 `docs/class/design.md`와 같다.

## 1. 범위

| 맡는 일 | 맡지 않는 일 |
| --- | --- |
| 시퀀스 모델 → UMLet 요소 명세(라이프라인·메시지) | Mermaid 해석(parser) |
| 머리 상자 글·크기, 처음 배치, 메시지 끝점 | `%% @layout` 주석 해석·되쓰기(sync) |
| 코드 수정 후 다시 맞추기(참여자 위치 유지) | 캔버스 편집 감지(sync) |
| | 화면·저장·내보내기(app) |

그리는 문장: `message`. 그리지 않는 문장은 8절의 `skipped`로 돌려준다.

## 2. 흐름과 타입

```
SequenceModel + 고정 위치 Map<이름, Point> + 이전 배치(선택)
        │  com.easyuml.sequence (순수 함수, 캔버스 접근 없음)
        ▼
  1. ParticipantTextBuilder  참여자 → 머리 상자 패널 글        (5절)
  2. ParticipantTextBuilder  패널 글 → 머리 상자 크기          (5절, TextMeasurer)
  3. SequenceLayouter        크기 + 문장 순서 → 위치           (7절)
  4. MessageRouter           위치 → 메시지 점 목록·`lt`        (6절)
        ▼
  SequenceLayout(specs, skipped)
        ▼  적용 단계(DiagramApplier)가 DiagramHandler에 요소를 넣음
```

- 1~4는 값을 받아 값을 돌려준다. 캔버스 상태를 바꾸는 곳은 적용 단계 한 곳뿐이다.
- Java 8 대상. `record`를 쓰지 않는다.

입력 타입 (parser 제공, `com.easyuml.parser.model`. 칸은 getter로 읽는다)

| 타입 | 쓰는 칸 |
| --- | --- |
| `SequenceModel` | `participants`, `statements` |
| `Participant` | `name`, `label`, `type` |
| `SeqStatement` | `type`, `from`, `to`, `lineType`, `text`, `range` |
| `SourceRange` | 원문 위치(약속 §2) |

class 제공 타입 (`com.easyuml.classdiagram`). 캔버스 적용 단계(app)가 class 결과와 같은 방식으로 다룬다.

| 타입 | 칸·함수 |
| --- | --- |
| `ElementSpec` | `getKey()`, `getId()`, `getBounds()`, `getPanelAttributes()`, `getAdditionalAttributes()` |
| `TextMeasurer` | `width(String)`, `lineHeight()`. 기본 구현 `FontTextMeasurer`(SansSerif 14pt) |

이 영역의 타입 (`com.easyuml.sequence`)

| 타입 | 칸·함수 |
| --- | --- |
| `SequenceLayout` | `specs`, `skipped`, `getElements()`, `find(key)` |
| `SkippedStatement` | `type`, `range`(`SourceRange`) |

UMLet 타입: `Rectangle`, `Point`(`com.baselet.control.basics.geom`), `ElementId`(`com.baselet.control.enums`).

## 3. 좌표 기준

- 모든 좌표는 **확대 100%(grid 10) 기준 px**. 현재 확대 비율은 적용 단계가 곱한다.
- 요소 `bounds`는 캔버스 원점 기준 절대 좌표다. `fixed`와 `previous`의 점이 모두 10의 배수이면, 모든 `bounds`는 10의 배수다. 고정·이전 위치는 입력의 정수 값을 그대로 쓴다.
- 메시지(`Relation`)의 점 목록은 그 `bounds` 왼쪽 위 기준 상대 좌표다.
- 끝점과 상자 테두리의 거리가 9px 미만이어야 UMLet이 붙은 것으로 본다(`Stickables`, 최대 거리 = grid − 1). 끝점은 테두리 위에 정확히 둔다.
- 배치 주석의 좌표는 "상자 왼쪽 위, 확대 100% 기준 절대 px"다. 참여자의 고정 위치는 머리 상자 왼쪽 위다.

## 4. 라이프라인 구성

참여자 하나는 `UMLGeneric` 요소 두 개다.

| 요소 | key | 모양 |
| --- | --- | --- |
| 머리 상자 | `participant:<name>` | 글은 5절. 크기는 2절에서 구한 값 |
| 몸통 | `lifeline:<name>` | 폭 20, 머리 상자 바로 아래에서 시작, 패널 글 `bg=#e0e0e0` |

메시지는 `Relation` 하나이고 key는 `message:<statements 목록의 0부터 센 위치>`다. 끝점은 몸통의 왼쪽·오른쪽 변 위에 둔다.

## 5. 머리 상자 글

| `type` | 패널 글 |
| --- | --- |
| `participant` | `label` 한 줄 |
| `actor` | `<<actor>>` 한 줄, 이어서 `label` 한 줄 |
| 그 밖의 값 | `participant`와 같다 |

- `name`이 아니라 `label`을 보인다.
- 사용자 글이 UMLet 설정·서식으로 읽히지 않게 줄마다 다음을 적용한다(`<<actor>>` 줄은 그대로). 메시지 글도 같다.
  - `<<`·`>>` → `\<<`·`\>>` (UMLet이 지원하는 유일한 이스케이프)
  - `키=`, `//`, `--`로 시작하는 줄 → 앞에 공백 하나
  - 같은 서식 문자(`_`, `*`, `/`)로 시작하고 끝나는 줄 → 뒤에 공백 하나
- 크기: 폭 = 올림20(max(80, 올림10(가장 긴 줄 너비 + 20))), 높이 = max(30, 올림10(줄 수 × 줄 높이 + 10)). 모든 머리 상자의 높이는 참여자 중 가장 큰 값 `H`로 맞춘다.

## 6. 메시지 표기

시작점은 `from` 몸통, 끝점은 `to` 몸통이다. 화살촉은 `lt`의 오른쪽에만 쓴다.

| `lineType` | Mermaid | `lt` |
| --- | --- | --- |
| `solid_open` | `->` | `-` |
| `dotted_open` | `-->` | `.` |
| `solid` | `->>` | `->>>` |
| `dotted` | `-->>` | `.>>>` |
| `solid_cross` | `-x` | `-x` |
| `dotted_cross` | `--x` | `.x` |
| `solid_point` | `-)` | `->` |
| `dotted_point` | `--)` | `.>` |
| `bidirectional_solid` | `<<->>` | `<<<->>>` |
| `bidirectional_dotted` | `<<-->>` | `<<<.>>>` |
| `type_<번호>` 등 그 밖 | | `-` |

- `panelAttributes`: 첫 줄 `lt=<위 값>`, 둘째 줄 `text`(이스케이프 적용). `text`가 비면 첫 줄만.
- `additionalAttributes`: `x1;y1;x2;y2`를 `10.0;20.0;150.0;20.0` 형식(실수, 세미콜론 구분)으로 쓴다. 점이 4개면 4쌍.
- 몸통 변: 오른쪽으로 가는 메시지(`from`이 `to`보다 왼쪽)는 시작 `(body_from.x + 20, y)`, 끝 `(body_to.x, y)`. 왼쪽으로 가는 메시지는 시작 `(body_from.x, y)`, 끝 `(body_to.x + 20, y)`.
- 메시지 `bounds`: `x = min(시작.x, 끝.x) − 10`, `y = y − 20`, `w = |시작.x − 끝.x| + 20`, `h = 30`. 점의 상대 좌표는 `(점.x − bounds.x, 20)`.
- 자기 자신에게 보내는 메시지(`from == to`): 점 4개. `(body.x+20, y)`, `(body.x+60, y)`, `(body.x+60, y+20)`, `(body.x+20, y+20)`. `bounds`는 `x = body.x + 10`, `y = y − 20`, `w = 60`, `h = 50`. 점의 상대 좌표는 `(점.x − bounds.x, 점.y − bounds.y)`.

## 7. 처음 배치

같은 입력은 늘 같은 결과를 낸다. 무작위가 없다.

상수: 시작 x = 20, 머리 상자 y = 20, 몸통 폭 = 20, 기본 중심 간격 = 160, 첫 메시지는 머리 상자 아래 40, 메시지 간격 = 40, 몸통 아래 여유 = 40, 글 여백 = 40

1. **머리 상자**: 5절 크기. 폭 `w[k]`, 높이 `H`.
2. **중심 간격** `gap[k]`(참여자 k와 k+1의 몸통 중심 거리):
   - 처음 값 `max(160, 올림10((w[k] + w[k+1]) / 2 + 20))`
   - `message` 문장을 코드 순서대로 보며 보정한다. 글 너비 `tw = measurer.width(text)`(`text`가 없으면 0).
     - 서로 다른 참여자 `i < j`(방향 무관): `need = 올림10(tw + 40)`, `deficit = need − (gap[i] + … + gap[j−1])`. `deficit > 0`이면 `gap[j−1] += 올림10(deficit)`.
     - 자기 자신 메시지(참여자 `i`, 오른쪽 이웃이 있을 때): `need = 올림10(tw + 60)`. `deficit = need − gap[i]`가 양수이면 `gap[i] += 올림10(deficit)`.
3. **x 좌표**: 첫 참여자 머리 상자 `x = 20`, 중심 `c[0] = 20 + w[0]/2`. `c[k+1] = c[k] + gap[k]`. 머리 상자 `x = c − w/2`, 몸통 `x = c − 10`. (폭이 20의 배수라 중심이 10의 배수다.)
4. **y 좌표**: 머리 상자 `y = 20`, 아래 끝 `B = 20 + H`. 그려지는 `message`를 코드 순서대로 0, 1, 2…로 세어 `y[m] = B + 40 + 40·m`.
5. **몸통**: `y = B`. 아래 끝은 메시지가 있으면 `y[마지막] + 40`, 없으면 `B + 40`.
6. **메시지**: 6절에 `y[m]`을 넣는다.

## 8. 그리지 않는 문장

| `type` | 처리 |
| --- | --- |
| `message` | 그린다 |
| 그 밖의 모든 문장(`activate`, `deactivate`, `note`, `blockStart`, `blockDivider`, `blockEnd` 등) | 그리지 않고 `skipped`에 `type`과 `range`를 넣는다. 블록 안의 메시지는 그대로 그린다 |
| 모델 `unsupported` 목록 | 입력에 담지 않는다. `skipped`에 넣지 않는다 |

`skipped` 순서는 `statements` 순서다.

## 9. 다시 맞추기

입력: 새 모델, 이전 배치(`previous`), 고정 위치(`fixed`). 둘 다 없으면 7절과 같다.

| 참여자 | 머리 상자 위치 |
| --- | --- |
| `fixed`에 있음 | `fixed` 값 |
| `previous`에 같은 `name`의 머리 상자가 있음 | 이전 x, y |
| 그 밖 | 7절 규칙. 맨 앞 참여자면 x = 20, 아니면 중심 = 바로 앞 참여자 중심 + `gap`. y = 20. 맨 앞 참여자가 새로 생긴 경우도 x = 20 (겹치면 1번 규칙으로 오른쪽으로 옮김) |

- `fixed`의 좌표는 정수다(`layout-comment.md`).
- 몸통 x는 머리 상자 중심에서, 몸통 y는 머리 상자 아래 끝에서 정한다.
- 메시지 y의 시작은 모든 머리 상자 아래 끝의 최댓값 `B`를 쓴다.
- 모델에서 사라진 참여자는 결과에 없다. 그 참여자의 메시지도 없다.
- **1번 규칙 (겹침 방지)**. 고정·이전 위치로 정해진 참여자가 하나라도 있으면, 새 참여자의 머리 상자 가로 범위 `[x, x + w)`를 위치가 정해진 모든 상자 및 앞에서 배치한 상자와 비교한다. 겹치거나 간격이 40 미만인 상자의 오른쪽 끝 중 최댓값 + 40으로 x를 옮긴다. 모든 가로 간격이 40 이상이 될 때까지 반복한다. 다음 자동 배치 참여자는 옮겨진 중심에 `gap`을 더해 시작한다.
- 메시지는 늘 다시 계산한다.
- 이름이 바뀌면 새 참여자로 취급한다.

## 10. 공개 함수

```java
package com.easyuml.sequence;

public final class SequenceDiagramConverter {
  /**
   * Requires: model != null (ok·kind는 parser의 ParseResult가 확인)
   *           message의 from·to는 model.participants의 name 안에 있음
   *           fixed의 점은 머리 상자 왼쪽 위, 정수 (확대 100% 기준 절대 px). fixed, previous는 null 가능
   *           measurer != null
   * Ensures:  result.specs에 participants마다 key "participant:<name>", "lifeline:<name>" UMLGeneric 두 개,
   *           message 문장마다 key "message:<문장 위치(0부터)>" Relation 하나.
   *           모든 bounds는 확대 100% 기준 절대 px. fixed와 previous의 점이 모두 10의 배수이면, 모든 bounds는 10의 배수.
   *           message의 첫 점은 from 몸통 변, 마지막 점은 to 몸통 변 위.
   *           fixed에 있는 이름은 머리 상자 bounds.x, y가 fixed 값과 같음.
   *           fixed에 없고 previous에 "participant:<name>"이 있으면 머리 상자 bounds.x, y가 그 값과 같음.
   *           result.skipped == message가 아닌 문장의 (type, range), 문장 순서.
   * Effects:  measurer로 글 너비를 읽는다.
   * Contract: docs/contracts/model-json.md
   */
  public static SequenceLayout convert(SequenceModel model, Map<String, Point> fixed,
                                       SequenceLayout previous, TextMeasurer measurer);
}
```

## 11. 테스트

테스트는 JUnit 4(`umlet-standalone/src/test/java/com/easyuml/sequence/`), 입력은 parser의 `FakeMermaidParser`가 예시 06·07의 `.mmd`를 해석한 모델이다(`Examples`). 측정기는 글자 하나당 10px, 줄 높이 20의 가짜 측정기를 쓴다.

| 테스트 클래스 | 확인 |
| --- | --- |
| `SequenceDiagramConverterTest` | 예시 07 기준 값, 건너뛴 문장 11개(순서·`range`), 예시 06 머리 상자 글·가로세로 순서·`lt`·자동 생성 참여자 `C`, 머리 상자 높이 통일, 끝점이 몸통 변 위(< 1px), 격자, 머리 상자 겹침 없음, 결정성, 다시 맞추기(추가·삭제·맨 앞 새 참여자), 고정 위치(격자 밖 정수 포함, sync `LayoutComments`가 예시 06 주석에서 읽은 위치), 긴 글 간격 보정, 자기 메시지 모양·간격 |
| `TextAndArrowTest` | 5절 이스케이프·글·크기 규칙, 6절 `lt` 표 |
| `UmletStickingTest` | 결과로 실제 UMLet `Generic`·`Relation`을 만들어, 메시지 양 끝이 각 몸통에 붙고(`Stickables`) 몸통을 옮기면 끝점이 따라옴 |
| `UmletParseTest` | 만든 패널 글 전부와 `lt` 11가지를 UMLet이 오류 없이 해석함 |

`HeadlessComponent`는 화면 없이 UMLet 요소를 만드는 테스트용 컴포넌트다.

### 기준 값 (예시 07, 참여자 A·B, 머리 상자 80×30)

| 대상 | bounds (x, y, w, h) | 비고 |
| --- | --- | --- |
| `participant:A` | 20, 20, 80, 30 | |
| `participant:B` | 180, 20, 80, 30 | 중심 간격 160 |
| `lifeline:A` | 50, 50, 20, 240 | |
| `lifeline:B` | 210, 50, 20, 240 | |

| key | 메시지 | y | bounds (x, y, w, h) | `additionalAttributes` | `lt` |
| --- | --- | --- | --- | --- | --- |
| `message:1` | A→B `ping` | 90 | 60, 70, 160, 30 | `10.0;20.0;150.0;20.0` | `->>>` |
| `message:4` | B→A `ok` | 130 | 60, 110, 160, 30 | `150.0;20.0;10.0;20.0` | `->>>` |
| `message:6` | A→B `ack` | 170 | 60, 150, 160, 30 | `10.0;20.0;150.0;20.0` | `.>>>` |
| `message:9` | B→A `error` | 210 | 60, 190, 160, 30 | `150.0;20.0;10.0;20.0` | `->>>` |
| `message:12` | A→B `retry` | 250 | 60, 230, 160, 30 | `10.0;20.0;150.0;20.0` | `->>>` |

## 12. 구현 순서

| 단계 | 내용 |
| --- | --- |
| 1 | `ParticipantTextBuilder`, 6절 `lt` 변환 + 테스트 |
| 2 | `SequenceLayouter`(7절), `MessageRouter`(6절) + 테스트 |
| 3 | `SequenceDiagramConverter` + 11절 전체 테스트 |
| 4 | 적용 단계 연결 |
| 5 | 다시 맞추기(9절) |
