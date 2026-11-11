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
  2. 크기 계산               패널 글 → 머리 상자 크기          (공용 TextMeasurer·크기 계산)
  3. SequenceLayouter        크기 + 문장 순서 → 위치           (7절)
  4. MessageRouter           위치 → 메시지 점 목록·`lt`        (6절)
        ▼
  SequenceLayout(specs, skipped)
        ▼  적용 단계(DiagramApplier)가 DiagramHandler에 요소를 넣음
```

- 1~4는 값을 받아 값을 돌려준다. 캔버스 상태를 바꾸는 곳은 적용 단계 한 곳뿐이다.
- Java 8 대상. `record`를 쓰지 않는다.

사용하는 타입(다른 영역이 제공)

| 타입 | 쓰는 칸 |
| --- | --- |
| `SequenceModel` | `participants`, `statements` |
| `Participant` | `name`, `label`, `type`("participant" 또는 "actor") |
| `Statement` | `type`, `from`, `to`, `lineType`, `text`, `range` |
| `ElementSpec` | `key`, `id`, `bounds`, `panelAttributes`, `additionalAttributes` (class 설계 2절과 같음) |
| `TextMeasurer` | `width(String)`, `lineHeight()` |
| `Point` | `x`, `y` |

이 영역이 정의하는 타입

| 타입 | 칸 |
| --- | --- |
| `SequenceLayout` | `List<ElementSpec> specs`, `List<SkippedStatement> skipped` |
| `SkippedStatement` | `String type`, `Range range` |

## 3. 좌표 기준

- 모든 좌표는 **확대 100%(grid 10) 기준 px**. 현재 확대 비율은 적용 단계가 곱한다.
- 요소 `bounds`는 캔버스 원점 기준 절대 좌표이고, x, y, w, h는 모두 10의 배수다.
- 메시지(`Relation`)의 점 목록은 그 `bounds` 왼쪽 위 기준 상대 좌표다.
- 끝점과 상자 테두리의 거리가 10px보다 작아야 UMLet이 붙은 것으로 본다(`StickingPolygon.isConnected`). 끝점은 테두리 위에 정확히 둔다.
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
- UMLet이 설정으로 읽는 글자(`키=값`, `--`, `//`, `<<`·`>>`, `*`·`_`·`/`)는 앞에 `\`를 붙인다. class와 같은 이스케이프 함수를 쓴다. 단 `<<actor>>` 줄은 그대로 둔다.
- 크기: 공용 크기 계산 결과를 쓰되, 폭은 20의 배수로 올린다. 모든 머리 상자의 높이는 참여자 중 가장 큰 값 `H`로 맞춘다.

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
| `activate`, `deactivate`, `note`, `blockStart`, `blockDivider`, `blockEnd` | 그리지 않고 `skipped`에 `type`과 `range`를 넣는다. 블록 안의 메시지는 그대로 그린다 |
| 모델 `unsupported` 목록 | 그리지 않는다. `skipped`에 넣지 않는다 |

`skipped` 순서는 `statements` 순서다.

## 9. 다시 맞추기

입력: 새 모델, 이전 배치(`previous`), 고정 위치(`fixed`).

| 참여자 | 머리 상자 위치 |
| --- | --- |
| `fixed`에 있음 | `fixed` 값 |
| `previous`에 같은 `name`이 있음 | 이전 x, y |
| 새 참여자 | 목록 순서상 바로 앞 참여자의 `x + w + 40`, y는 20 |

- 몸통 x는 머리 상자 중심에서, 몸통 y는 머리 상자 아래 끝에서 정한다.
- 메시지 y의 시작은 모든 머리 상자 아래 끝의 최댓값 `B`를 쓴다.
- 7절 2번의 간격 보정은 위치가 정해지지 않은 참여자에게만 적용한다.
- 모델에서 사라진 참여자는 머리 상자, 몸통, 그 참여자의 메시지를 결과에서 뺀다.
- 위치가 정해진 참여자끼리의 겹침은 검사하지 않는다.
- 메시지는 늘 다시 계산한다.
- 이름이 바뀌면 새 참여자로 취급한다.

## 10. 공개 함수

```java
package com.easyuml.sequence;

public final class SequenceDiagramConverter {
  /**
   * Requires: model.ok && model.kind == "sequence"
   * Ensures:  result.specs에 participants마다 key "participant:<name>", "lifeline:<name>" UMLGeneric 두 개,
   *           message 문장마다 key "message:<문장 위치>" Relation 하나.
   *           모든 bounds는 확대 100% 기준 절대 px, 10의 배수.
   *           message의 첫 점은 from 몸통 변, 마지막 점은 to 몸통 변 위.
   *           fixed에 있는 이름은 머리 상자 bounds.x, y가 fixed 값과 같음.
   *           result.skipped는 8절 규칙의 문장 목록.
   * Effects:  없음
   * Contract: docs/contracts/model-json.md
   */
  public static SequenceLayout convert(SequenceModel model, Map<String, Point> fixed,
                                       SequenceLayout previous, TextMeasurer measurer);
}
```

## 11. 테스트

테스트는 JUnit 4(`umlet-standalone/src/test/java/com/easyuml/sequence/`), 입력은 `docs/contracts/examples/`의 JSON. 측정기는 글자 하나당 10px, 줄 높이 20의 가짜 측정기를 쓰고, 머리 상자 크기는 80×30이 나오는 값으로 고정한다.

| 테스트 | 입력 | 확인 |
| --- | --- | --- |
| 머리 상자 글 | 예시 06 | `앨리스`, `Bob`(actor는 `<<actor>>` 한 줄 추가), `C` |
| 가로·세로 순서 | 예시 06 | 몸통 x가 A, B, C 순으로 증가, 메시지 y가 문장 순서로 증가 |
| 메시지 표기 | 예시 06 | `solid`, `dotted`, `solid_point`, `solid_cross`의 `lt`가 6절 표와 같음 |
| 자동 생성 참여자 | 예시 06(`declared:false`인 `C`) | 머리 상자·몸통이 만들어짐 |
| 건너뛴 문장 | 예시 07 | 메시지 5개, `skipped` 11개 |
| 끝점 붙음 | 전 예시 | 각 끝점과 몸통 변의 거리 < 1px |
| 격자 | 전 예시 | 모든 `bounds`가 10의 배수 |
| 결정성 | 전 예시 | 두 번 호출한 결과가 같음 |
| 다시 맞추기 | 예시 06 → 참여자 추가 | 기존 참여자 x, y 그대로 |
| 고정 위치 | 예시 06 + `A → (120, 80)` | `A` 머리 상자 x, y = 120, 80 |
| UMLet 붙음 | 결과를 실제 `Relation`·`UMLGeneric`에 넣음 | `getStickableMap`이 메시지 양 끝을 각 몸통에 붙은 것으로 봄 |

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
