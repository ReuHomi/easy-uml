# 배치 주석 읽기·쓰기

## 기준

- 약속: docs/contracts/layout-comment.md
- 이름 짝짓기: docs/contracts/id-rule.md
- 구현: com.easyuml.sync.LayoutComments
- 좌표: 상자 왼쪽 위, 확대 100%(grid 10) 기준 절대 px
- 이름: 모델의 name. 표시용 label이 아님
- 줄바꿈: LF

## 공개 함수

| 함수 | 입력 | 출력 |
|---|---|---|
| readComments(comments) | 원문 순서의 List<Comment> | Map<String, Point> |
| readSource(source) | Mermaid 원문 | Map<String, Point> |
| write(source, name, position) | 원문, 모델 이름, 이동한 좌표 | 수정한 원문 |

읽기는 같은 이름의 첫 유효한 줄만 사용한다. 형식에 맞지 않는 줄은 일반 주석으로 무시한다.

읽기 결과에는 현재 모델에 없는 이름도 포함된다. 호출자는 현재 모델에 존재하는 이름만 적용한다. 원문의 짝 없는 주석은 삭제하지 않는다.

쓰기는 기존 첫 유효한 줄의 좌표 숫자만 바꾼다. 해당 이름이 없으면 마지막 유효한 배치 주석 다음에 추가하고, 유효한 배치 주석도 없으면 다이어그램 선언 줄 다음에 추가한다. 다른 기존 문자는 유지한다.

## class 연결 예시

Map<String, Point> fixed =
        LayoutComments.readComments(model.getComments());

ClassLayout layout =
        ClassDiagramConverter.convert(model, fixed, previous, measurer);

## 이동 위치 기록 예시

String updated = LayoutComments.write(
        source, "Animal", new Point(240, 160));

updated를 코드창에 적용하는 작업은 app 호출부가 담당한다. LayoutComments는 코드창이나 캔버스를 직접 변경하지 않는다.

## 호출 조건과 한계

- 좌표는 Java int 범위여야 한다. 범위를 넘는 숫자는 NumberFormatException이 발생한다.
- CRLF 원문은 호출 전에 LF로 정규화해야 한다.
- 새로운 줄을 삽입할 때 기존 배치 주석과 다이어그램 선언이 모두 없으면 IllegalArgumentException이 발생한다.
- 읽기 함수에 넘기는 주석 목록은 원문 순서여야 한다.
- 실제 캔버스 이동 이벤트와의 연결은 포함하지 않는다.
- 구조 편집, 이름 변경 추적, 연결선 경로 저장은 포함하지 않는다.

## 검증

LayoutCommentsTest는 정상 형식, 음수, 공백, 잘못된 형식, 중복 첫 줄 우선, 이름 구별, 원문 보존, 삽입 위치, 쓰기 후 읽기, 반복 쓰기를 확인한다.

parser 통합 테스트의 PipelineSupport.fixedPositions는 이 공개 함수로 교체해야 한다. 교체는 parser 담당 작업으로 요청한다.

## 캔버스 이동 → 코드 (CanvasMoves)

구현: com.easyuml.sync.CanvasMoves. 캔버스와 코드창을 직접 바꾸지 않는 순수 함수다.

| 함수 | 입력 | 출력 |
|---|---|---|
| layoutName(key) | 요소 명세 key | `class:<n>`, `participant:<n>`이면 n, 그 밖은 null |
| toLayoutPoint(localX, localY, gridSize, originX, originY) | 화면 px 위치, 현재 grid, 100% 기준 원점 | 확대 100% 기준 절대 px |
| moved(before, after) | 직전·지금 위치 | 위치가 바뀐 이름만 |
| writeAll(source, moves) | 원문, 옮긴 상자들 | 배치 주석을 모두 기록한 원문 |

app 호출부 순서:

1. 캔버스에 반영할 때 상자마다 toLayoutPoint로 위치를 기억한다(before).
2. 상자를 끌어 놓으면 같은 방식으로 지금 위치(after)를 읽는다.
3. moved(before, after)가 비어 있지 않으면 writeAll로 원문을 고치고 코드창에 넣는다. before를 after로 바꾼다.

- 연결선, 시퀀스 몸통(`lifeline:`), 메시지는 적지 않는다(약속 3절).
- 새로 그려진 상자는 before에 없으므로 옮긴 것으로 보지 않는다.
- 확대 배율이 100%가 아니면 나누어떨어지지 않는 값은 가까운 정수로 반올림한다.
