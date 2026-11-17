# 약속: 모델 JSON

- 상태: 초안 (schema 1)
- 정하는 영역: parser
- 쓰는 영역: class, sequence, sync (오류 표시는 app과 함께 `parser-invocation.md`에서 정한다)
- 예시: `docs/contracts/examples/` (원문 `.mmd`와 기대 결과 `.json` 쌍)

파서(브리지)는 코드창의 Mermaid 글을 받아 이 문서의 형식으로 돌려준다. 이 문서와 예시가 다르면 이 문서가 기준이다. 예시는 이 문서의 규칙을 그대로 따른 결과이며, 이후 브리지와 Java 쪽 테스트의 정답으로 쓴다.

## 1. 입력 조건

- 입력은 코드창 글 전체다. 일부만 보내지 않는다.
- 줄바꿈은 `\n`만 쓴다. `\r`이 있으면 오류를 돌려준다. 파일을 열 때 `\r\n`을 `\n`으로 바꾸는 일은 app이 한다.
- 머리말(`---`로 둘러싼 설정 블록)과 `%%` 주석은 넣어도 된다.
- 머리말과 주석을 뺀 첫 줄이 `classDiagram`이면 클래스, `sequenceDiagram`이면 시퀀스로 해석한다. 그 밖의 종류는 오류다.

## 2. 원문 위치 (range)

이 문서의 "위치"는 모두 **원문 위치**다. 코드창 글의 어디부터 어디까지인지를 나타낸다. 캔버스의 픽셀 좌표와는 다른 좌표계다. 캔버스 좌표(배치 정보)는 `layout-comment.md`에서 따로 정하며, 원문 위치가 필요하면 이 절을 참조한다.

```json
{"start":{"line":3,"col":2,"offset":42},"end":{"line":3,"col":14,"offset":54}}
```

| 칸 | 뜻 |
| --- | --- |
| `line` | 줄 번호. **1부터** 센다. |
| `col` | 그 줄 안의 칸 번호. **0부터** 센다. |
| `offset` | 원문 맨 처음부터 센 글자 순번. **0부터** 센다. 줄바꿈도 한 글자다. |
| `end` | 범위의 끝. **끝은 포함하지 않는다.** 원문에서 `substring(start.offset, end.offset)`가 그 항목의 글이다. |

- 칸과 글자 순번은 UTF-16 단위로 센다. Java `String`, 자바스크립트 문자열과 같은 단위라서 한글이 섞여도 그대로 쓸 수 있다.
- 범위의 앞뒤 공백과 줄바꿈은 뺀다. 들여쓰기는 범위에 들어가지 않는다.
- 원문에 해당 글이 없으면 `null`이다. 예: 선언 없이 관계에만 나온 클래스의 `head`.
- 위치는 "이번 해석 결과에서" 유효하다. 사용자가 위쪽에 줄을 넣으면 아래 항목의 위치가 바뀐다. 위치는 영구 ID가 아니다.

## 3. 공통 형식

성공:

| 칸 | 형식 | 뜻 |
| --- | --- | --- |
| `schema` | 수 | 이 문서의 판 번호. 지금은 `1`. |
| `ok` | `true` | |
| `kind` | `"class"` 또는 `"sequence"` | |
| `comments` | 목록 | `%%` 주석 줄. 아래 6절. |
| `unsupported` | 목록 | 해석은 됐지만 1차 범위에서 다루지 않는 기능. 아래 7절. |

실패:

```json
{"schema":1,"ok":false,"errors":[{"message":"Parse error on line 5:","range":{...},"expected":["LINE","DOTTED_LINE"],"found":"MINUS"}]}
```

| 칸 | 뜻 |
| --- | --- |
| `message` | 오류 첫 줄. 문법 오류는 Mermaid(Jison)의 문구를 쓰고, 줄 번호는 원문 기준으로 고쳐 넣는다. |
| `range` | 문제가 된 낱말의 원문 위치. 알 수 없으면 `null`. |
| `expected` | 그 자리에 올 수 있었던 낱말 종류. 없으면 빈 목록. |
| `found` | 실제로 나온 낱말 종류. 없으면 `null`. |

Mermaid 내부 검사에서 난 오류(예: 선언하지 않은 클래스에 annotation)는 Mermaid의 문구를 그대로 넘기고 `range`는 `null`이다.

## 4. 클래스 (`kind: "class"`)

| 칸 | 뜻 |
| --- | --- |
| `direction` | `direction` 문장의 값(`TB`, `BT`, `RL`, `LR`). 없으면 `null`. 처음 배치에 쓸 수 있다. |
| `classes` | 클래스 목록. 순서는 Mermaid가 클래스를 처음 만난 순서다. |
| `relations` | 관계 목록. 순서는 코드에 나온 순서다. |
| `namespaces` | `namespace` 블록 목록. `name`, `range`(블록 전체). |
| `styles` | 색 관련 문장 목록. 순서는 코드에 나온 순서다(`range.start.offset` 오름차순). Mermaid는 색 문장을 코드 순서대로 처리하므로 이 순서가 색 결과를 정한다. |

클래스 하나:

| 칸 | 뜻 |
| --- | --- |
| `name` | 클래스 이름. 코드 안에서 유일하다. 관계의 `from`·`to`가 이 이름을 쓴다. 단, lollipop 관계의 인터페이스 쪽 이름은 클래스가 아니다(관계 표 참고). |
| `label` | 화면에 보일 이름. `class Duck["오리"]`이면 `"오리"`, 아니면 `name`과 같다. |
| `generic` | `class Box~T~`의 `T`. 없으면 `null`. |
| `annotations` | `<<interface>>` 같은 표시 목록. 꺾쇠는 빼고 넣는다. |
| `namespace` | 속한 namespace 이름. 없으면 `null`. |
| `declared` | `class X` 문장으로 선언했으면 `true`. 관계나 멤버 문장에만 나와 자동으로 생겼으면 `false`. |
| `range.head` | `class Animal` 부분. 이름을 바꿀 때 쓴다. 선언이 없으면 `null`. |
| `range.statement` | 클래스 문장 전체. 블록이 있으면 `}`까지. 클래스를 지울 때 쓴다. namespace 안의 클래스도 받는다. |
| `members` | 멤버 목록. 원문 순서. |

멤버 하나:

| 칸 | 뜻 |
| --- | --- |
| `kind` | `"field"` 또는 `"method"`. 글에 `(`가 있으면 method. |
| `visibility` | 첫 글자가 `+ - # ~` 중 하나면 그 글자, 아니면 `""`. |
| `text` | 원문 그대로의 멤버 글. 앞뒤 공백만 뺀다. |
| `range` | 블록 안 멤버는 그 줄. `Dog : +bark()` 형태는 문장 전체. |

관계 하나:

| 칸 | 뜻 |
| --- | --- |
| `index` | 코드에 나온 순서(0부터). 같은 내용의 관계 두 줄도 서로 다른 `index`와 `range`를 받는다. |
| `from`, `to` | 코드의 왼쪽·오른쪽 이름. 화살표 방향과 무관하게 적힌 순서다. 대부분 `classes`에 있는 클래스 이름이다. 예외로 lollipop 관계에서 `lollipop` 표시가 붙은 쪽은 인터페이스 이름이며, 원문 이름 그대로 넘기지만 `classes`에는 들어가지 않는다. 그리는 방식은 class가 정한다. |
| `fromEnd`, `toEnd` | 각 끝의 표시. `none`, `extension`(`<|`), `composition`(`*`), `aggregation`(`o`), `dependency`(`>`·`<`), `lollipop`(`()`). |
| `line` | `"solid"`(`--`) 또는 `"dotted"`(`..`). |
| `label` | `: 소유` 같은 이름. 없으면 `null`. |
| `fromCardinality`, `toCardinality` | `"1"`, `"*"` 같은 다중성. 없으면 `null`. |
| `range` | 관계 문장 전체. |

색 관련 문장 하나:

| 칸 | 뜻 |
| --- | --- |
| `kind` | `"style"`, `"classDef"`, `"cssClass"` |
| `targets` | `style`이면 대상 클래스 이름, `classDef`이면 정의하는 스타일 이름, `cssClass`이면 대상 클래스 이름들. |
| `styleName` | `cssClass`이면 붙이는 스타일 이름. `style`과 `classDef`는 `null`. |
| `text` | `range` 구간의 원문 |
| `range` | 문장 전체. 줄임 표기는 아래 규칙을 따른다. |

줄임 표기 `class Dog:::warm`:

- `cssClass "Dog" warm`과 같은 뜻이므로 `kind: "cssClass"` 항목으로 넘긴다. `targets`는 `["Dog"]`, `styleName`은 `"warm"`이다.
- `range`와 `text`는 `:::warm` 부분만 가리킨다. 이 구간을 지우면 색 적용만 사라지고 클래스 선언은 남는다.
- 본문이 있는 형태(`class Dog:::warm { ... }`)도 같다.
- 스타일 이름은 `text`에서 읽지 말고 `styleName`에서 읽는다.

## 5. 시퀀스 (`kind: "sequence"`)

| 칸 | 뜻 |
| --- | --- |
| `participants` | 참여자 목록. 처음 나온 순서. |
| `statements` | 문장 목록. 코드 순서 그대로이며, 순서가 곧 시간 순서다. |

참여자 하나:

| 칸 | 뜻 |
| --- | --- |
| `name` | 코드 안의 이름. 메시지의 `from`·`to`가 이 이름을 쓴다. |
| `label` | 화면에 보일 이름. `participant A as 앨리스`이면 `"앨리스"`. |
| `type` | `"participant"` 또는 `"actor"` |
| `declared` | `participant`·`actor` 문장으로 선언했으면 `true`. 메시지에만 나왔으면 `false`. |
| `range` | 선언 문장. 선언이 없으면 처음 나온 메시지 문장. |

문장 하나 (`type`에 따라 칸이 다르다):

| `type` | 칸 | 뜻 |
| --- | --- | --- |
| `message` | `from`, `to`, `lineType`, `text`, `range` | 메시지 한 줄 |
| `activate`, `deactivate` | `participant`, `range` | 활성 막대 시작·끝. `->>+`처럼 메시지에 붙은 경우 그 메시지 문장의 범위를 쓴다. |
| `note` | `placement`, `participants`, `text`, `range` | `placement`는 `leftOf`, `rightOf`, `over` |
| `blockStart` | `block`, `text`, `range` | 묶음 시작 줄. 예: `loop 매 초` |
| `blockDivider` | `block`, `text`, `range` | 묶음 중간 구분 줄. `alt`의 `else`, `par`의 `and`, `critical`의 `option` |
| `blockEnd` | `block`, `range` | 묶음의 `end` 줄 |

`block` 값: `loop`, `alt`, `opt`, `par`, `par_over`, `critical`, `break`, `rect`

`lineType` 값 (Mermaid 화살표와의 대응):

| 화살표 | `lineType` | 화살표 | `lineType` |
| --- | --- | --- | --- |
| `->` | `solid_open` | `-->` | `dotted_open` |
| `->>` | `solid` | `-->>` | `dotted` |
| `-x` | `solid_cross` | `--x` | `dotted_cross` |
| `-)` | `solid_point` | `--)` | `dotted_point` |
| `<<->>` | `bidirectional_solid` | `<<-->>` | `bidirectional_dotted` |

표에 없는 화살표는 `type_<번호>` 형태로 넘긴다. 번호는 Mermaid 12.0.0 SequenceDB의 `LINETYPE` 값이다.

## 6. 주석

- `%%`로 시작하는 줄을 모두 `comments`에 넣는다. `%%{`로 시작하는 Mermaid 지시문은 넣지 않는다.
- `text`는 줄 원문에서 앞뒤 공백만 뺀 것이다. `%%`를 포함한다.
- 파서는 주석을 해석하지 않는다. `%% @layout` 같은 배치 정보의 형식과 해석은 `layout-comment.md`(sync)가 정한다.

## 7. 미지원 기능 (1차 범위)

해석은 되지만 그리지 않는 기능은 버리지 않고 `unsupported`에 `feature`와 `range`로 알린다. 범위를 넓히면 이 목록에서 빼고 해당 형식을 이 문서에 더한다.

| 종류 | `feature` |
| --- | --- |
| 클래스 | `note`, `click` (`link`, `callback` 포함) |
| 시퀀스 | `box`, `create`, `destroy`, `links`, `link`, `properties`, `details`, `autonumber` |

## 8. ID 원칙

- 파서는 영구 ID를 만들지 않는다.
- 클래스와 참여자는 `name`이 코드 안에서 유일하므로 이름으로 구별된다.
- 관계와 메시지는 `index`(관계) 또는 목록 순서(메시지)와 `range`로 이번 해석 안에서 구별된다.
- 해석과 해석 사이에서 같은 항목을 이어 붙이는 규칙은 `id-rule.md`(class, sync)가 정한다.

## 9. 알려진 한계

- `#9829;` 같은 특수 문자 표기는 원문 그대로 넘긴다. 화면에 ♥로 바꿔 보일지는 그리는 쪽이 정한다.
- 공식 Mermaid가 오류로 처리하는 코드는 이 파서도 오류로 처리한다.

## 10. 예시 목록

| 예시 | 보여 주는 것 |
| --- | --- |
| `01-class-basic` | 클래스 블록, 멤버, 선언된 클래스, 상속, 배치 주석 |
| `02-class-relations` | 관계 종류 전부, 다중성, 한글 라벨, 자동 생성 클래스 |
| `03-class-duplicate` | 같은 내용의 관계 두 줄이 위치로 구별됨 |
| `04-class-extras` | `direction`, 제네릭, 라벨, annotation, 블록 밖 멤버, 색 문장, 미지원 `note` |
| `05-class-namespace` | namespace 안 클래스의 문장 전체 위치 |
| `06-seq-basic` | 참여자 선언·별칭·actor, 화살표 종류, 자동 생성 참여자, 배치 주석 |
| `07-seq-blocks` | `loop`·`alt`·`else`·`opt`, 활성 막대, note |
| `08-error-class` | 문법 오류 위치 |
| `09-error-unknown` | 지원하지 않는 다이어그램 종류 |
| `10-class-lollipop` | lollipop 관계 양방향. 인터페이스 쪽 이름이 원문 그대로이고 `classes`에 없음 |
| `11-class-inline-style` | 줄임 표기 `:::`(본문 없음·있음), `styleName`, `styles`의 코드 순서 |

## 11. 변경 절차

- 이 문서와 예시의 변경은 `AGENTS.md` 2절·3절의 약속 변경 규칙을 따른다(뜻을 바꾸는 변경은 별도 PR·전원 승인, 뜻을 바꾸지 않는 추가는 1명 승인).
- 이미 있는 칸의 뜻이나 형식을 바꾸면 `schema`를 1 올린다. 칸을 더하기만 하면 올리지 않는다.
