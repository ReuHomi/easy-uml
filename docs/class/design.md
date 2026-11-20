# class 영역 설계: 모델 JSON → UMLet 클래스 상자·연결선

> 상태: 초안 / 영역: class / 최초 작성: 2026-11-09 / 최종 갱신: 2026-11-11
> 입력 약속: `docs/contracts/model-json.md` (초안, schema 1), 예시 `01`~`05`, `10`
> 짝짓기·고정 위치: `docs/contracts/id-rule.md`, `docs/contracts/layout-comment.md`

## 1. 범위

| 맡는 일 | 맡지 않는 일 |
| --- | --- |
| 클래스 모델 → UMLet 요소 명세(상자·연결선) | Mermaid 해석(parser) |
| 상자 크기 계산 | `%% @layout` 주석 해석·되쓰기(sync) |
| 처음 배치 | 캔버스 편집 감지(sync) |
| 코드 수정 후 다시 맞추기(기존 위치 유지) | 화면·저장·내보내기(app) |
| 연결선 경로와 끝점 계산 | 시퀀스 요소(sequence) |

## 2. 흐름과 경계

```
ClassModel(parser의 Java 형식)
  + 고정 위치 Map<이름, 점>      ← sync가 @layout 주석에서 읽어 줌
  + 이전 배치 ClassLayout(선택)  ← 코드 수정 후 다시 맞추기
        │
        ▼  com.easyuml.classdiagram (순수 함수, 캔버스 접근 없음)
  1. ClassTextBuilder   클래스 → 패널 글
  2. BoxSizer           패널 글 → 상자 크기
  3. ClassLayouter      크기 + 관계 → 상자 위치
  4. RelationRouter     상자 위치 → 연결선 점 목록
        │
        ▼
  ClassLayout = List<ElementSpec>
        │
        ▼  적용 한 곳(DiagramApplier): DiagramHandler에 요소 추가·교체
     캔버스
```

- 1~4는 값을 받아 값을 돌려준다(AGENTS.md 5절 국소성). 캔버스 상태를 바꾸는 곳은 적용 단계 한 곳뿐이다.
- 결과 `ElementSpec`은 UMLet 요소를 만드는 데 필요한 값만 담는다. `ElementFactorySwing.create(id, bounds, panelAttributes, additionalAttributes, handler)`의 인자와 같다.

```java
record ElementSpec(
    String key,                 // "class:Animal", "relation:0" — 이번 해석 안의 짝짓기 키
    ElementId id,               // UMLClass 또는 Relation
    Rectangle bounds,           // 절대 좌표, 확대 100%(grid 10) 기준 px
    String panelAttributes,
    String additionalAttributes // Relation만. 점 목록, 요소 기준 상대 좌표, 확대 100% 기준
)
```

Java 8 대상이므로 실제로는 `final` 클래스로 만든다.

## 3. 좌표 기준

- 모든 좌표는 **확대 100%(grid 10) 기준 px**이다. UMLet은 `.uxf` 파일과 `Relation`의 점 목록을 이 기준으로 저장한다(`Relation.java:112`, `SharedConstants.DEFAULT_GRID_SIZE`). 현재 확대 비율 적용은 적용 단계에서 한다.
- 상자 `bounds`: 캔버스 원점 기준 절대 좌표. x, y, w, h 모두 10의 배수.
- 연결선 `bounds`: 절대 좌표. 점 목록은 `bounds` 왼쪽 위 기준 상대 좌표. 끝점이 상자 테두리에서 grid 크기(10px)보다 가까워야 UMLet이 붙은 것으로 본다(`StickingPolygon.isConnected`). 그래서 끝점은 테두리 위에 정확히 둔다.

## 4. 클래스 → 패널 글 (ClassTextBuilder)

예시 01의 `Animal`:

```
*Animal*
--
+String name
-int age
--
+eat(food) void
```

| 모델 칸 | 패널 글 |
| --- | --- |
| `annotations` | 이름 위에 줄마다 `<<interface>>` |
| `label` | 이름 줄. `name`이 아니라 `label`을 보인다(예시 04 `Duck` → `오리`). Mermaid 화면과 같게 굵게(`*이름*`) |
| `generic` | 이름 뒤에 `<T>`. Mermaid 화면과 같게 `Box<T>`. UMLet `template=`는 쓰지 않음 |
| `members` | `kind`로 나눠 field 칸, method 칸. 원문 순서 유지 |
| `styles` | 색 설정 줄. 5절 |

규칙:
- 멤버가 하나도 없으면 이름 칸만 둔다(예시 02의 자동 생성 클래스들).
- 멤버가 있으면 field 칸과 method 칸을 모두 둔다. 한쪽이 비어도 칸을 남긴다(Mermaid와 같은 모양).
- 이름 줄: `*`로 감싼다. UMLet 서식은 줄 전체가 같은 표시로 감싸였는지만 보므로 이름 가운데의 `*`는 그대로 둬도 된다(`A*B` → `*A*B*`, 굵은 `A*B`). 이름 자체가 `*`·`_`·`/`로 시작하고 끝나는 경우만 아래 서식 보호를 따른다.
- 멤버 글 변환: `~T~` → `<T>`, 끝의 `$`(static) → `_글_`(밑줄), 끝의 `*`(abstract) → `/글/`(기울임).
- 이스케이프·서식 보호: UMLet은 패널 글의 일부 줄을 설정으로 읽는다(`bg=`, `lt=`, `fontsize=` 등 `키=값`, `--`, `//` 주석, `<<`·`>>` 치환, `*`·`_`·`/` 서식). 사용자 글이 이렇게 읽히면 안 된다.
  - `<<`·`>>`: 앞에 `\`(`StringStyle.ESCAPE_CHARACTER`)를 붙인다. `StringStyle.replaceNotEscaped`가 이 두 표시만 이스케이프를 지원한다.
  - `*`·`_`·`/` 서식: UMLet은 줄이 같은 표시로 시작하고 끝날 때만 서식으로 본다(`StringStyle.analyzeFormatLabels`). 이 서식에는 `\` 이스케이프가 없다. 사용자 글 한 줄이 이렇게 감싸인 경우의 보호 방법은 구현 시 실제 UMLet 출력 테스트로 정한다.
  - `키=값`, `--`, `//`: 보호 방법은 구현 시 테스트로 확정한다.
- `#9829;` 같은 특수 문자 표기는 1차에서 원문 그대로 보인다(약속 9절).

## 5. 색 (styles)

| Mermaid | UMLet |
| --- | --- |
| `style Dog fill:#f9f` | `Dog` 상자에 `bg=#ff99ff` |
| `style Dog stroke:#333` | `fg=#333333` |
| `cssClass "Dog,Duck" warm` 다음 `classDef warm fill:#fdd` | 두 상자에 `bg=#ffdddd` |
| `classDef warm fill:#fdd` 다음 `cssClass "Dog,Duck" warm` | 색 없음(Mermaid 화면과 같음) |

- 3자리 색은 6자리로 늘린다. UMLet은 `Integer.decode`로 읽어서 `#f9f`를 `0x000f9f`로 해석한다(`ColorOwn.java:41`).
- 우선순위는 Mermaid `ClassDB`의 처리 순서를 따른다. 문장을 코드 순서대로 읽으며 클래스마다 스타일 목록에 덧붙이고, 속성(`bg`, `fg`)마다 마지막 값을 쓴다.
  - `style C ...`: C의 목록에 덧붙인다.
  - `cssClass "C,..." S`: C에 S 표시만 한다. 색은 붙이지 않는다.
  - `classDef S ...`: 그 시점에 S 표시가 있는 클래스에만 덧붙인다. 뒤에 나오는 `cssClass`에는 적용되지 않는다.
  - 같은 이름의 `classDef`가 두 번 나오면 앞 정의에 더해진다. 같은 속성은 나중 값이 이긴다.
- 근거: Mermaid 11.16.1 `ClassDB.setCssClass`·`defineClass`·`setCssStyle` 코드와, 같은 글을 그려 상자 fill·stroke를 읽은 결과(PR #20 리뷰 후속). 고정 버전 12.0.0은 이 작업 환경에서 받을 수 없어 직접 돌리지 못했다. 12.0.0 변경 기록에는 클래스 다이어그램 색 적용 순서에 대한 변경이 없다.
- `classDef default`(모든 클래스에 적용)는 1차에서 다루지 않는다.
- `fill`, `stroke` 외 속성은 1차에서 무시한다.

## 6. 연결선 표기 (Relation)

연결선의 시작점은 항상 `from` 상자, 끝점은 `to` 상자에 둔다. 그러면 `fromEnd`는 UMLet `lt`의 왼쪽 화살표, `toEnd`는 오른쪽 화살표가 된다.

| 끝 표시 | 왼쪽(`from` 쪽) | 오른쪽(`to` 쪽) |
| --- | --- | --- |
| `none` | 없음 | 없음 |
| `extension` | `<<` | `>>` |
| `composition` | `<<<<<` | `>>>>>` |
| `aggregation` | `<<<<` | `>>>>` |
| `dependency` | `<` | `>` |
| `lollipop` | `()` | `()` |

- 선 종류: `solid` → `-`, `dotted` → `.`. UMLet에서 `.`은 끊은 선(`LineType.DASHED`), `..`은 점선이다. Mermaid의 `..`도 화면에 끊은 선으로 그리므로 `.`로 옮긴다.
- 예: `Animal <|-- Dog` → `lt=<<-`, `Shape <|.. Circle` → `lt=<<.`, `Car *-- Engine` → `lt=<<<<<-`, `Owner --> Pet` → `lt=->`
- 다중성: `fromCardinality` → `m1=`, `toCardinality` → `m2=`
- 라벨: 패널 글 마지막 줄에 그대로. 이스케이프는 4절과 같음

### 6.1 lollipop (예시 10)

`lollipop` 표시가 붙은 쪽 이름은 인터페이스이며 `classes`에 없다(`model-json.md` 4절). 그쪽에는 상자를 만들지 않는다.

- 연결선 한쪽 끝만 클래스 상자에 붙이고, 다른 끝은 빈 자리에 두어 UMLet 원(`()`, `ArrowEnd.CIRCLE`)을 그린다.
  - `Drivable ()-- Car`: 끝점 순서는 그대로 `from` → `to`. 첫 점이 빈 자리, 마지막 점이 `Car` 테두리. `lt=()-`
  - `Car --() Serializable`: 첫 점이 `Car` 테두리, 마지막 점이 빈 자리. `lt=-()`
- 인터페이스 이름은 원 쪽 끝 글(`m1=` 또는 `m2=`)에 둔다. 이 끝에 다중성이 함께 있으면 `이름 다중성` 순서로 한 줄에 둔다.
- 빈 자리 위치: 클래스 상자 오른쪽 변에서 오른쪽으로 40px. 한 상자에 lollipop이 여럿이면 `index` 순서로 오른쪽 변 위에서부터 30px 간격으로 놓는다. 시작 높이는 상자 위 변 + 20px.
- 양쪽이 모두 `lollipop`이거나, 클래스 상자가 없는 이름끼리의 관계는 1차에서 그리지 않는다.
- 고정 위치·이전 배치에는 들어가지 않는다. 원 위치는 상자 위치에서 늘 다시 계산한다(`layout-comment.md`는 클래스 상자만 적음).

## 7. 상자 크기 (BoxSizer)

```java
interface TextMeasurer { double width(String line); double lineHeight(); }
```

- 너비 = 가장 긴 줄 너비 + 좌우 여백 5·2 + 여유 10, 높이 = 5 + 줄 수 × (줄 높이 + 3) + 칸 구분선 수 × 5 - 3 + 5. 둘 다 10의 배수로 올림. 최소 80 × 30.
  - 세로 수치는 UMLet `TextPrintFacet`(줄 사이 3, 테두리와 글 사이 5)과 `SeparatorLineFacet`(구분선 5)의 줄 위치 계산과 같다. 너비 여유 10은 측정 글꼴 차이로 UMLet이 줄을 접지 않게 둔다.
  - `bg=`·`fg=` 줄은 세지 않는다.
  - lollipop이 달린 상자는 원 위치(위 변 + 20 + 30·k)가 들어가도록 높이를 늘린다.
- 기본 구현은 UMLet 기본 글꼴(14pt, 확대 100%)로 `FontMetrics`를 잰다. 화면 없이도 `BufferedImage`로 잴 수 있다.
- 테스트는 글자 수 기반 가짜 측정기를 써서 결과가 환경 글꼴에 흔들리지 않게 한다.
- UMLet `style=autoresize`는 쓰지 않는다. 그리고 난 뒤 크기가 바뀌면 미리 계산한 연결선 끝점이 테두리에서 떨어진다.

## 8. 처음 배치 (ClassLayouter)

계층형 배치(Sugiyama 방식을 줄인 것)를 쓴다. 의존성을 더하지 않고 직접 구현할 수 있는 크기다.

1. **방향 그래프 만들기**: 관계마다 "위 → 아래" 간선 하나.
   - `extension`: 부모가 위(화살표 쪽이 부모)
   - `composition`, `aggregation`: 전체(마름모 쪽)가 위
   - `dependency`: 화살표를 보내는 쪽이 위
   - `none`·양쪽 같음: `from`이 위
2. **순환 끊기**: 모델 순서대로 깊이 우선 탐색, 되돌아가는 간선만 뒤집는다. 결과가 입력 순서에만 달려서 늘 같다.
3. **층 정하기**: 최장 경로. 뿌리가 0층. 관계가 없는 클래스는 0층 끝에 둔다. lollipop 관계는 그래프에 넣지 않는다(인터페이스 쪽에 상자가 없음). 대신 lollipop이 달린 상자는 폭을 `40 + 인터페이스 이름 폭`만큼 넓게 보고 간격을 잡는다.
4. **층 안 순서**: 처음은 모델 순서, 그다음 위·아래 이웃 평균 위치(barycenter)로 4번 쓸어 교차를 줄인다. 같은 값이면 모델 순서.
5. **좌표**: 층 안 간격 60, 층 사이 간격 80. 각 층을 가장 넓은 층 기준 가운데 정렬. 시작 원점 (20, 20).
6. **direction**: `TB`(기본) 그대로, `BT`는 위아래 뒤집기, `LR`·`RL`은 축을 바꿔 같은 계산.

같은 입력은 늘 같은 배치를 낸다(무작위 없음). 테스트에서 좌표를 정답으로 비교할 수 있다.

## 9. 코드 수정 후 다시 맞추기

입력: 새 모델, 이전 배치, 고정 위치.

| 경우 | 처리 |
| --- | --- |
| 고정 위치가 있는 클래스 | 그 위치. 크기는 다시 계산 |
| 이전 배치에 같은 이름이 있는 클래스 | 이전 x, y 유지. 너비는 max(이전, 필요), 높이는 필요한 값 |
| 새 클래스 | 관계로 이어진 기존 상자가 있으면 그 상자의 `direction` 다음 쪽 첫 빈 칸, 없으면 남은 상자들 오른쪽 60px 열의 위부터 첫 빈 칸. 아래 "새 클래스 자리" 참고 |
| 사라진 클래스 | 상자와 그 연결선 제거 |
| 연결선 | 늘 다시 계산(위치를 사람이 고친 연결선은 sync 약속이 정해지면 반영) |

- 사용자가 손으로 옮긴 상자는 이름이 같은 한 움직이지 않는다. 이게 이 도구의 핵심 가치다.

새 클래스 자리(`besideRelated`, `firstFree`):

| 항목 | 규칙 |
| --- | --- |
| 붙일 상자 | 모델 순서로 첫 관계 중 다른 끝이 이미 자리 잡은 상자. lollipop·자기 자신 관계는 제외 |
| 시작점 | TB(기본): 그 상자 아래 80px, 왼쪽 맞춤. BT: 위 80px. LR: 오른쪽 80px, 위 맞춤. RL: 왼쪽 80px |
| 겹칠 때 | TB·BT는 오른쪽으로, LR·RL은 아래로만 민다. 걸린 상자 끝 + 60px로 건너뛴다. 간격 20px 미만이면 겹침으로 본다 |
| 붙일 상자가 없을 때 | 남은 상자들 오른쪽 60px 열(10의 배수로 올림), y 20부터 아래로 첫 빈 칸 |
| 순서 | 붙일 상자가 있는 새 클래스부터 모델 순서로. 없으면 남은 것 중 첫째를 열에 두고 다시 찾는다. 새 클래스끼리 관계가 있으면 먼저 놓인 쪽에 붙는다 |
| 크기 | lollipop이 달린 상자는 너비에 인터페이스 자리를 더해 겹침을 판단한다 |
- 이름을 바꾸면 새 클래스로 본다. 이름 변경을 이어 붙이는 규칙은 `id-rule.md`(class·sync)에서 정한다.

## 10. 연결선 경로 (RelationRouter)

- 두 상자 중심을 잇는 선이 각 상자 테두리와 만나는 점을 끝점으로 쓴다. 점 2개짜리 직선.
- 같은 두 상자 사이 연결선이 여럿이면(예시 03) 선과 수직으로 20px씩 벌린다. 순서는 `index` 순.
- 자기 자신 관계(`A -- A`)는 오른쪽 위 모서리에 사각 고리(점 5개: 위 변 → 위 → 오른쪽 → 아래 → 오른쪽 변). 같은 상자에 여럿이면 20px씩 크게.
- lollipop은 6.1절의 빈 자리까지 수평 직선(점 2개).
- 벌린 선의 중심이 상자 밖으로 나가지 않게 벌림 폭을 줄인다(작은 상자 사이 선이 많을 때). 같은 두 상자 사이 선이 방향이 달라도 같은 쪽으로 벌어지게 묶음 기준 방향으로 계산한다.
- 점 좌표는 정수로 반올림한다. 테두리와의 거리는 1px 안이라 UMLet 붙음 판정(10px 미만)을 넉넉히 통과한다.
- 연결선 `bounds` = 점들의 외곽 + 사방 10px(라벨·다중성 자리). 점 좌표는 이 `bounds` 기준 상대값.
- 상자와 겹치는 선을 피해 가는 경로 찾기는 1차 범위 밖. 사람이 캔버스에서 꺾는다.

## 11. 공개 함수 (초안)

```java
package com.easyuml.classdiagram;

public final class ClassDiagramConverter {
  /**
   * Requires: model.ok && model.kind == "class"
   * Ensures:  result에 model.classes마다 key "class:<name>" UMLClass 하나,
   *           model.relations마다 key "relation:<index>" Relation 하나.
   *           모든 bounds는 확대 100% 기준 절대 px, 10의 배수.
   *           Relation 첫 점은 from 상자 테두리, 마지막 점은 to 상자 테두리 위.
   *           fixed에 있는 이름은 bounds.x, y가 fixed 값과 같음.
   * Effects:  없음
   * Contract: docs/contracts/model-json.md
   */
  public static ClassLayout convert(ClassModel model, Map<String, Point> fixed,
                                    ClassLayout previous, TextMeasurer measurer);
}
```

적용 단계(`DiagramApplier`)는 이 결과를 받아 `DiagramHandler`에 요소를 넣는 유일한 곳이다. 호출 시점은 app·parser의 `parser-invocation.md`가 정한다.

## 12. 테스트 계획

| 테스트 | 입력 | 확인 |
| --- | --- | --- |
| 패널 글 | 예시 01, 04 | `Animal` 3칸 글, `오리` 표시, `Box<T>`, `<<interface>>`, 색 줄 |
| 연결선 표기 | 예시 02 | 6개 관계의 `lt`, `m1`·`m2`, 한글 라벨 |
| lollipop | 예시 10 | 상자는 `Car` 하나, 연결선 2개(`lt=()-`, `lt=-()`), 인터페이스 이름이 원 쪽 끝 글, 상자 쪽 끝점만 테두리 위 |
| 중복 관계 | 예시 03 | 연결선 2개, 서로 다른 점 목록 |
| namespace | 예시 05 | 클래스 2개, 관계 1개 (1차는 패키지 상자 없음) |
| 끝점 붙음 | 전 예시 | 상자가 있는 쪽 끝점과 상자 테두리 거리 < 1px |
| 겹침 없음 | 전 예시 | 처음 배치에서 상자끼리 겹치지 않음 |
| 결정성 | 전 예시 | 두 번 호출 결과가 같음 |
| 다시 맞추기 | 예시 01 → 클래스 추가 | 기존 `Animal`, `Dog` x·y 그대로 |
| 고정 위치 | 예시 01 + `Animal → (120, 80)` | `Animal` x·y = 120·80 |
| UMLet 왕복 | 결과를 실제 `Relation`에 넣음 | UMLet `getStickableMap`이 양 끝을 각 상자에 붙은 것으로 봄 |

## 13. 단계

| 단계 | 내용 | 선행 조건 |
| --- | --- | --- |
| 1 | `ClassTextBuilder`, 연결선 `lt` 표기 + 테스트 | parser의 Java 모델 형식(아래 요청 1) |
| 2 | `BoxSizer`, `ClassLayouter`, `RelationRouter` + 테스트 | 1 |
| 3 | `DiagramApplier`, 코드창 반영 연결 — app이 맡음(15절 4번). class는 `convert`에 `previous`를 넘겨받아 상자 위치를 지킨다 | `parser-invocation.md`, 브리지 구현 |
| 4 | 다시 맞추기, 고정 위치 | `id-rule.md`, `layout-comment.md` |
| 5 | namespace 패키지 상자, 연결선 꺾기 보존 | 1차 이후 |

## 14. 결정된 질문 (PR #11 리뷰)

| 질문 | 결정 |
| --- | --- |
| namespace를 `UMLPackage`로 감쌀지 | 1차 이후로 미룸. `namespaces`와 클래스별 `namespace`는 모델에 이미 있음 |
| 클래스 이름을 굵게 보일지 | 굵게. 이름 가운데 `*`는 그대로 두고, 줄 전체가 서식 표시로 감싸인 이름만 4절 서식 보호 |
| 멤버 없는 클래스 칸 | 이름 칸만 |
| lollipop 자동 이름(`interface0`) | 보이지 않음. 파서가 원래 이름을 넘김(PR #14), 그리기는 6.1절 |

## 15. 영역 밖 요청

| 번호 | 대상 | 내용 | 상태 |
| --- | --- | --- | --- |
| 1 | parser | 모델 JSON을 담는 Java 형식(`com.easyuml.parser`, Gson)과 예시 JSON 읽기 도우미(`FakeMermaidParser`) | 반영됨(#15) |
| 2 | class·sync | `id-rule.md` 초안. 클래스는 `name`, 관계는 묶음 키 + 순번 | 반영됨(#13) |
| 3 | sync | `layout-comment.md` 좌표 기준 "상자 왼쪽 위, 확대 100% 기준 절대 px, 정수" | 반영됨(#13) |
| 4 | app | `DiagramApplier`를 class에 둘지 app에 둘지. `ElementFactorySwing.create`와 `DiagramHandler`만 쓰며 `com.baselet` 파일은 고치지 않음 | app이 맡기로 함(#25 댓글, 2026-11-16). class는 `ClassLayout`까지 만들고, 캔버스 반영과 캔버스 → `ClassLayout`(다음 `previous`)은 app |
| 5 | parser | lollipop 인터페이스 이름을 따로 `class`로 선언한 경우(`class Drivable` + `Drivable ()-- Car`) `classes`에 들어가는지 약속에 명시. class는 이 경우에도 lollipop 쪽은 상자에 붙이지 않고 원으로 그림 | 약속에 아직 없음. class는 이 경우 `Drivable` 상자를 따로 그리고 lollipop 원은 `Car` 쪽에 그린다(지금 동작) |
| 6 | app | 다시 해석할 때 마지막으로 반영한 `ClassLayout`(사용자가 옮긴 위치 포함)을 `convert`의 `previous`로 넘기기. 빠지면 글자를 칠 때마다 상자가 처음 배치로 돌아감 | #26 리뷰로 요청 |
