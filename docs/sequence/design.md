# sequence 설계: 모델 JSON → UMLet 라이프라인·메시지

입력: `docs/contracts/model-json.md` §5, 예시 `06-seq-basic`, `07-seq-blocks`
구조와 좌표 기준은 `docs/class/design.md`와 같다.

## 1. 범위

| 맡는 일 | 맡지 않는 일 |
| --- | --- |
| 시퀀스 모델 → UMLet 요소 명세(라이프라인·메시지·활성 막대·묶음·note) | Mermaid 해석(parser) |
| 머리 상자 글·크기, 처음 배치, 메시지 끝점 | `%% @layout` 주석 해석·되쓰기(sync) |
| 코드 수정 후 다시 맞추기(참여자 위치 유지) | 캔버스 편집 감지(sync) |
| | 화면·저장·내보내기(app) |

그리는 문장은 `message`, `activate`·`deactivate`, `blockStart`·`blockDivider`·`blockEnd`(`rect` 제외), `note`다. 그리지 않는 문장은 8절의 `skipped`로 돌려준다.

## 2. 흐름과 타입

```
SequenceModel + 고정 위치 Map<이름, Point> + 이전 배치(선택)
        │  com.easyuml.sequence (순수 함수, 캔버스 접근 없음)
        ▼
  1. ParticipantTextBuilder  참여자 → 머리 상자 패널 글        (5절)
  2. ParticipantTextBuilder  패널 글 → 머리 상자 크기          (5절, TextMeasurer)
  3. SequenceNote            note → 글과 크기                   (4절, 7절)
  4. SequenceLayouter        크기 + 문장 순서 → 머리 상자 위치   (7절, 9절)
  5. StatementLayout         커서 → 몸통·막대·틀·구분선·note      (7절)
                             MessageRouter로 메시지 점·화살촉 계산 (6절)
        ▼
  SequenceLayout(specs, skipped)
        ▼  적용 단계(DiagramApplier)가 DiagramHandler에 요소를 넣음
```

- 1~5는 값을 받아 값을 돌려준다. 캔버스 상태를 바꾸는 곳은 적용 단계 한 곳뿐이다.
- Java 8 대상. `record`를 쓰지 않는다.

입력 타입 (parser 제공, `com.easyuml.parser.model`. 칸은 getter로 읽는다)

| 타입 | 쓰는 칸 |
| --- | --- |
| `SequenceModel` | `participants`, `statements` |
| `Participant` | `name`, `label`, `type` |
| `SeqStatement` | `type`, `from`, `to`, `lineType`, `text`, `participant`, `placement`, `participants`, `block`, `range` |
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
| `StatementLayout` | 몸통 위치, 문장 위치별 요소 명세, 건너뛴 문장 |
| `SequenceNote` | 배치 방향, 대상 참여자, 글·크기, 요소 명세 생성 |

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
| 머리 상자 | `participant:<name>` | 글은 5절. 크기는 2절에서 구한 값. `name`에 공백이 없으면 패널 글 끝에 `\ngroup=seq-<name>` |
| 몸통 | `lifeline:<name>` | 폭 20, 머리 상자 바로 아래에서 시작, 패널 글 `bg=#e0e0e0\ngroup=seq-<name>` (`name`에 공백이 있으면 그룹 줄 생략) |

메시지는 `Relation` 하나이고 key는 `message:<statements 목록의 0부터 센 위치>`다. 끝점은 몸통의 왼쪽·오른쪽 변 위에 둔다.

문장 요소의 `<i>`는 `statements` 목록에서 0부터 센 위치다.

| 문장 | 요소 | 키 | 패널 글(`\n`은 줄바꿈) | `additionalAttributes` |
| --- | --- | --- | --- | --- |
| `activate` | `UMLGeneric` | `activation:<i>` | `bg=#ffffff\nlayer=1\ngroup=seq-<name>` (활성 막대 참여자의 `name`에 공백이 있으면 그룹 줄 생략) | 빈 문자열 |
| `blockStart`(`rect` 제외) | `UMLFrame` | `frame:<i>` | `<이름표>\nlayer=-1` | 빈 문자열 |
| 짝 있는 `blockDivider`(`rect` 제외) | `Relation` | `divider:<i>` | `lt=.\n[<text>]` (글이 비면 `lt=.`) | 7절 구분선의 상대점 |
| 배치할 수 있는 `note` | `UMLNote` | `note:<i>` | `<글 줄들>\nbg=#ffffff\nlayer=1` | 빈 문자열 |

이름표는 `<block> [<text>]`이며, `par_over`는 `par`로 표시한다. 글이 비면 묶음 이름만 쓴다. 이름표, 구분선의 글, note의 글은 5절과 같은 이스케이프를 줄마다 적용한다. `UMLFrame`은 이름표를 왼쪽 위 오각형 탭에, `UMLNote`는 글을 오른쪽 위가 접힌 상자에 그린다.

틀은 레이어 −1로 내려 안쪽의 메시지와 몸통을 클릭할 수 있게 한다. 활성 막대와 note는 레이어 1로 올려 회색 몸통 위에 보이게 한다. 구분선은 `Relation`의 기본 레이어 1을 쓴다.

참여자 순서대로 머리 상자를 먼저 넣고 같은 순서로 몸통을 넣는다. 이어서 문장 요소를 `i` 순서대로 넣는다. 막대는 `activate`, 틀은 `blockStart`의 위치를 쓴다.

틀의 위·아래 선은 몸통과 겹치는 폭 20px 구간에서 가려진다. 메시지 끝점은 몸통 변에 붙는다. 캔버스에서 참여자를 옮기면 틀·막대·note는 다음 해석에서 다시 계산된다. 배치 주석에는 참여자 머리 상자 위치를 쓰며 note와 틀의 위치를 기록하지 않는다.

몸통이나 막대를 끌어도 머리 상자와 함께 움직여, app이 머리 상자 위치를 코드에 기록한다.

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

시작 x와 기본 머리 상자 y는 각각 20, 몸통 폭은 20, 기본 중심 간격은 160이다.

1. **머리 상자**의 폭은 5절의 `w[k]`, 높이는 참여자 중 가장 큰 값 `H`다.
2. **중심 간격** `gap[k]`은 참여자 k와 k+1의 몸통 중심 거리다.
   - 처음 값은 `max(160, 올림10((w[k] + w[k+1]) / 2 + 20))`이다.
   - 메시지와 배치할 수 있는 note를 한 번의 순회에서 문장 순서대로 반영한다. 메시지 글 너비 `tw`는 가장 긴 줄 너비이며 글이 비면 0이다.
     - 다른 참여자 사이의 메시지(`i < j`, 방향 무관)는 `need = 올림10(tw + 40)`이다. `deficit = need − (gap[i] + … + gap[j−1])`가 양수이면 `gap[j−1] += 올림10(deficit)`이다.
     - 자기 자신에게 보내는 메시지는 오른쪽 이웃이 있을 때 `need = 올림10(tw + 60)`이다. `deficit = need − gap[i]`가 양수이면 `gap[i] += 올림10(deficit)`이다.
     - `rightOf` note는 오른쪽 이웃이 있을 때 `gap[i]`, `leftOf` note는 왼쪽 이웃이 있을 때 `gap[i−1]`을 보정한다. 필요 간격은 note 폭 + 60이다. 필요 간격과 기존 간격의 차이가 양수이면 그 차이를 올림10한 만큼 더한다.
     - 맨 앞 참여자에 `leftOf` note가 있고 고정·이전 위치가 없으면 초기 중심은 `max(20 + w[0]/2, 올림10(note 폭 + 50))`이다. 여러 note가 있으면 가장 큰 값을 쓴다. 이 조건을 9절의 기본 x = 20보다 먼저 적용하고, 이후 9절 겹침 방지 규칙을 적용한다. 고정·이전 위치를 쓸 때는 note의 x가 20보다 작거나 음수일 수 있다.
3. **가로 위치**는 기본 `c[0] = 20 + w[0]/2`에서 시작하고 2번의 맨 앞 note가 있으면 그 보정을 적용한다. `c[k+1] = c[k] + gap[k]`이며 머리 상자 x는 `c − w/2`, 몸통 x는 `c − 10`이다. 고정·이전 위치는 9절 규칙을 따른다.
4. **세로 커서** `Y`는 전체 머리 상자 아래 끝의 최댓값 `B`에 20을 더해 시작한다(참여자가 없으면 `B = 0`). 문장은 목록 순서대로 처리한다.

   | 문장 | 배치 | 처리 후 `Y` 변화 |
   | --- | --- | --- |
   | `message` | 메시지 y는 `Y + 20` | +40 |
   | `blockStart`(`rect` 제외) | 틀 위는 `Y + 10`. 열린 묶음 스택에 넣는다 | +40 |
   | 짝 있는 `blockDivider`(`rect` 제외) | 구분선 y는 `Y + 10`. 가장 안쪽 묶음에 속한다 | +40 |
   | 짝 있는 `blockEnd`(`rect` 제외) | 가장 안쪽 묶음의 틀 아래는 `Y + 10`. 스택에서 뺀다 | +20 |
   | 배치할 수 있는 `note` | 위는 `Y + 10`, 높이는 아래에서 정하는 `h` | +`h` + 20 |
   | `activate`·`deactivate` | 아래 활성 막대 규칙 | 변화 없음 |
   | 건너뛴 문장 | 없음 | 변화 없음 |

   끝까지 열려 있는 묶음의 틀 아래는 마지막 `Y + 10`이다.
5. **몸통**은 해당 머리 상자 아래에서 시작해 `max(마지막 Y + 20, 가장 낮은 활성 막대 아래 끝 + 10)`에서 끝난다. 모든 몸통의 아래 끝은 같다. 메시지 없이 `activate`만 있으면 활성 막대가 최소 높이 20으로 늘어나 마지막 `Y + 20`보다 아래로 내려가므로, 몸통이 막대를 덮도록 늘린다. 메시지만 있으면 첫 메시지 y는 `B + 40`, 메시지 간격은 40, 몸통 아래 끝은 마지막 메시지 y + 40이다. 문장이 없으면 몸통 아래 끝은 `B + 40`이다.
6. **메시지**는 4번에서 정한 y를 6절 경로 계산에 넣는다.

### 활성 막대

- 참여자마다 열린 막대 스택이 있다. `activate`의 위는 마지막으로 그린 메시지 y이며, 앞에 메시지가 없으면 `Y + 10`이다. 깊이 `d`는 넣기 전 스택 크기다.
- `deactivate`는 마지막으로 연 막대를 닫는다. 아래 끝은 최근 메시지 y를 쓰되, 최소 높이 20을 확보한다. 앞에 메시지가 없으면 높이는 20이다. 끝까지 열린 막대의 아래 끝은 `max(마지막 Y, 위 + 20)`이다.
- `bounds`는 `(몸통 x + 10·d, 위, 20, 아래 − 위)`이다.

### 묶음 틀

- 위와 아래는 4번에서 정하며 높이는 그 차이다.
- 묶음 안 문장이 만든 메시지·활성 막대·note·안쪽 틀의 가로 범위와, 안 문장이 가리키는 참여자 머리 상자의 가로 범위를 합친다. 메시지의 `from`·`to`, 막대를 열고 닫는 문장의 `participant`, note의 `participants`를 쓴다. 합칠 것이 비었으면 모든 머리 상자를 쓴다. 머리 상자도 없으면 기준 범위는 x=20인 한 점이다.
- 틀 x는 합친 왼쪽 끝 −10이며 기본 오른쪽 끝은 합친 오른쪽 끝 +10이다. 폭은 `max(기본 오른쪽 끝 − x, 올림10(이름표에서 가장 긴 줄 너비 + 40))`이다.
- 닫을 때 안쪽 틀을 먼저 계산해 바깥 가로 범위에 합친다. `par_over`와 `par`는 같은 묶음 이름으로 짝짓는다.

### 구분선

- 틀이 정해지면 절대점 `(틀 x, 구분선 y)`과 `(틀 x + 틀 w, 구분선 y)`를 잇는다. `bounds`는 `(틀 x − 10, 구분선 y − 20, 틀 w + 20, 30)`이다.
- 왼쪽 위 기준 상대점 `additionalAttributes`는 `10.0;20.0;<틀 w + 10>.0;20.0` 형식이다. 구분선의 결과 순서는 원래 문장 위치를 따른다.
- `UMLFrame`의 패널 구분선은 글 줄 위치에 그려진다. 원하는 y를 사용하기 위해 구분선을 별도 `Relation`으로 만든다.

### note

- `<br>`, `<br/>`, `<br />`(대소문자 무관)와 줄바꿈에서 글을 나눈다. 가장 긴 줄 너비 `tw`에 대해 폭은 `w = max(80, 올림10(tw + 30))`, 높이는 `h = max(40, 올림10(줄 수 × measurer.lineHeight() + 20))`이다.
- `rightOf`와 `leftOf`는 목록의 첫 참여자 `P`를 쓴다. x는 각각 `c(P) + 30`, `c(P) − 30 − w`이다.
- 참여자 한 명 위의 `over`는 폭을 올림20하고 x를 `c(P) − w/2`로 둔다.
- 참여자 둘 이상 위의 `over`는 가리킨 참여자 중 실제 배치에서 가장 왼쪽 `L`과 오른쪽 `R`을 쓴다. `s = c(R) − c(L) + 60`, `w = max(w, s)`, `x = c(L) − 30 − 내림10((w − s) / 2)`이다.

## 8. 그리지 않는 문장

| 조건 | 처리 |
| --- | --- |
| `rect`인 `blockStart`·`blockDivider`·`blockEnd` | 묶음 표시는 건너뛰고 안쪽 문장을 계속 처리한다 |
| 짝 없는 `deactivate`·`blockDivider`·`blockEnd` | 건너뛴다 |
| 모델에 없는 참여자를 가리키는 `activate`·`deactivate`·`note` | 건너뛴다 |
| 대상 또는 유효한 배치 방향이 없는 note, 그 밖의 문장 종류 | 건너뛴다 |
| 모델 `unsupported` 목록 | 이 변환의 입력과 `skipped`에 들어가지 않는다 |

`skipped`에는 건너뛴 문장의 `type`과 원문 `range`를 `statements` 순서대로 담는다.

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
   *           message마다 key "message:<i>" Relation,
   *           참여자를 찾은 activate마다 key {@code activation:<i>} UMLGeneric,
   *           rect가 아닌 blockStart마다 key {@code frame:<i>} UMLFrame,
   *           짝이 있는 rect 아닌 blockDivider마다 key {@code divider:<i>} Relation,
   *           배치 위치와 참여자를 찾은 note마다 key {@code note:<i>} UMLNote 하나. i는 문장 목록의 0부터 센 위치.
   *           name에 공백이 없으면 그 참여자의 머리 상자·몸통·활성 막대의 패널 글 마지막 줄 == "group=seq-" + name.
   *           name에 공백이 있는 참여자 및 메시지·틀·구분선·note에는 그룹 설정 줄을 더하지 않음.
   *           머리 상자, 몸통, 문장 요소 순으로 넣고, 문장 요소는 i 순서다.
   *           세로 커서는 모든 머리 상자 아래 끝의 최댓값 + 20에서 시작해 설계 7절 규칙으로 진행한다.
   *           몸통 아래 끝 == 마지막 커서 + 20.
   *           모든 bounds는 확대 100% 기준 절대 px. fixed와 previous의 점이 모두 10의 배수이면, 모든 bounds는 10의 배수.
   *           message의 첫 점은 from 몸통 변, 마지막 점은 to 몸통 변 위.
   *           fixed에 있는 이름은 머리 상자 bounds.x, y가 fixed 값과 같음.
   *           fixed에 없고 previous에 "participant:<name>"이 있으면 머리 상자 bounds.x, y가 그 값과 같음.
   *           result.skipped == 그리지 않은 문장의 (type, range), 문장 순서.
   * Effects:  measurer로 글 너비와 줄 높이를 읽는다.
   * Contract: docs/contracts/model-json.md
   */
  public static SequenceLayout convert(SequenceModel model, Map<String, Point> fixed,
                                       SequenceLayout previous, TextMeasurer measurer);
}
```

- 요소 색(`%% @style`): `convert`의 7인자 형태가 요소 key → {bg, fg}를 받아 그 요소의 패널 글 `bg=`·`fg=` 줄을 정한다. 색은 크기·위치를 바꾸지 않는다. 주석을 읽고 대상 이름을 key로 바꾸는 일은 sync `SequenceStyles`가 맡는다. 형식은 `docs/contracts/layout-comment.md` 9절.

## 11. 테스트

테스트는 JUnit 4(`umlet-standalone/src/test/java/com/easyuml/sequence/`)를 쓴다. 예시 06·07은 `FakeMermaidParser`가 읽은 모델을, 개별 경계 조건은 직접 만든 `SequenceModel`을 쓴다. 측정기는 공백을 포함해 한 글자당 10px, 줄 높이 20px이다.

| 테스트 클래스 | 확인 |
| --- | --- |
| `SequenceDiagramConverterTest` | 예시 06의 머리 상자 글·순서·화살촉, 참여자 겹침 방지·추가·삭제·고정 위치, 격자, 메시지 경로와 간격, 결정성 |
| `SequenceDiagramConverterTest` | 예시 07의 키·요소·좌표·패널 글·점 목록·요소 순서, 건너뛴 문장 없음, 전 참여자 고정 후 같은 결과, 첫 메시지 `B + 80` |
| `SequenceDiagramConverterTest` | 중첩 틀·활성 막대, `rect`, 짝 없는 문장, 끝까지 열린 틀·막대, 긴 이름표, note 간격·줄바꿈·이스케이프·없는 참여자 |
| `TextAndArrowTest` | 5절 이스케이프·글·크기 규칙, 6절 화살촉 표 |
| `UmletStickingTest` | 예시 06·07에서 실제 UMLet 몸통에 메시지 끝점이 붙고 몸통을 옮기면 따라온다. 예시 07의 새 요소를 함께 만들어도 메시지 양 끝이 몸통 변에 있다 |
| `UmletParseTest` | 실제 UMLet이 패널 글과 화살촉을 해석하고, 예시 07의 틀·활성 막대·note·구분선 레이어가 각각 −1·1·1·1이다 |

`HeadlessComponent`는 화면 없이 UMLet 요소를 만드는 테스트용 컴포넌트다.

### 기준 값 (예시 07, 참여자 A·B, 머리 상자 80×30)

`B = 50`, `c(A) = 60`, `c(B) = 220`이다. 표는 요소 순서와 같으며 `skipped`는 빈 목록이다. 패널 글에서 `\n`은 줄바꿈이다.

| 키 | 요소 | 좌표와 크기 (x, y, w, h) | 패널 글 | 상대점 |
| --- | --- | --- | --- | --- |
| `participant:A` | `UMLGeneric` | 20, 20, 80, 30 | `A\ngroup=seq-A` | |
| `participant:B` | `UMLGeneric` | 180, 20, 80, 30 | `B\ngroup=seq-B` | |
| `lifeline:A` | `UMLGeneric` | 50, 50, 20, 580 | `bg=#e0e0e0\ngroup=seq-A` | |
| `lifeline:B` | `UMLGeneric` | 210, 50, 20, 580 | `bg=#e0e0e0\ngroup=seq-B` | |
| `frame:0` | `UMLFrame` | 10, 80, 260, 80 | `loop [매 초]\nlayer=-1` | |
| `message:1` | `Relation` | 60, 110, 160, 30 | `lt=->>>\nping` | `10.0;20.0;150.0;20.0` |
| `frame:3` | `UMLFrame` | 10, 180, 260, 200 | `alt [성공]\nlayer=-1` | |
| `message:4` | `Relation` | 60, 210, 160, 30 | `lt=->>>\nok` | `150.0;20.0;10.0;20.0` |
| `activation:5` | `UMLGeneric` | 50, 230, 20, 40 | `bg=#ffffff\nlayer=1\ngroup=seq-A` | |
| `message:6` | `Relation` | 60, 250, 160, 30 | `lt=.>>>\nack` | `10.0;20.0;150.0;20.0` |
| `divider:8` | `Relation` | 0, 280, 280, 30 | `lt=.\n[실패]` | `10.0;20.0;270.0;20.0` |
| `message:9` | `Relation` | 60, 330, 160, 30 | `lt=->>>\nerror` | `150.0;20.0;10.0;20.0` |
| `frame:11` | `UMLFrame` | 10, 400, 260, 80 | `opt [선택]\nlayer=-1` | |
| `message:12` | `Relation` | 60, 430, 160, 30 | `lt=->>>\nretry` | `10.0;20.0;150.0;20.0` |
| `note:14` | `UMLNote` | 250, 500, 80, 40 | `메모\nbg=#ffffff\nlayer=1` | |
| `note:15` | `UMLNote` | 30, 560, 220, 40 | `공통\nbg=#ffffff\nlayer=1` | |

구분선은 `Y = 290`에서 y=300에 놓이고 커서는 330으로 진행한다. 그 뒤 메시지·틀·note의 커서 변화를 반영하면 마지막 `Y = 610`, 몸통 아래 끝은 630이다.

## 12. 구현 순서

| 단계 | 내용 |
| --- | --- |
| 1 | `ParticipantTextBuilder`, 6절 `lt` 변환 + 테스트 |
| 2 | `SequenceLayouter`(7절), `MessageRouter`(6절) + 테스트 |
| 3 | `SequenceDiagramConverter` + 11절 전체 테스트 |
| 4 | 적용 단계 연결 |
| 5 | 다시 맞추기(9절) |
