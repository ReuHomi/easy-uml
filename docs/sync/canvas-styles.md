# 캔버스 꾸밈 → 코드 (크기·클래스 색·글자 크기)

## 기준

- 이슈: #45 1단계
- 약속: docs/contracts/layout-comment.md 7절
- 구현: com.easyuml.sync.BoxComments, ClassStyles, CanvasStyles, BoxLook
- 크기: 확대 100%(grid 10) 기준 px
- 이름: 모델의 name. 표시용 label이 아님
- 줄바꿈: LF

## 공개 함수

| 함수 | 입력 | 출력 |
|---|---|---|
| BoxComments.readSizes(comments 또는 source) | 원문 순서의 주석, 또는 원문 | 이름 → {너비, 높이} |
| BoxComments.readFonts(comments 또는 source) | 같음 | 이름 → 글자 크기 |
| BoxComments.writeSize(source, name, w, h) | 원문, 이름, 크기 | 고친 원문 |
| BoxComments.writeFont(source, name, size) | 원문, 이름, 글자 크기(null이면 줄 지움) | 고친 원문 |
| ClassStyles.toMermaidColor(value) | UMLet `bg=`·`fg=` 값 | CSS 색(null이면 기본 색) |
| ClassStyles.write(source, styles, edits) | 원문, 그 원문의 색 문장, 이름 → (fill/stroke → 색) | 고친 원문 + 적지 못한 속성 |
| CanvasStyles.changes(before, after) | 코드에 적힌 꾸밈, 지금 화면 꾸밈 | 바뀐 꾸밈(Edits) |
| CanvasStyles.write(source, styles, edits) | 원문, 색 문장, Edits | 고친 원문 + 적지 못한 꾸밈 |
| CanvasStyles.synced(before, after, missed) | 위와 같음 | 적은 뒤의 "코드에 적힌 꾸밈" |

- `ClassStyles.write`는 결과 색을 class 영역 `ClassColors.resolve`로 다시 계산해 확인한다. 원하는 색이 안 되는 속성은 `missed`로 돌려준다.
- `styles`의 range는 원문 기준 UTF-16 offset이다. range 원문이 `text`와 다르면(해석 뒤 코드가 바뀜) `IllegalStateException`이고, `CanvasStyles.write`는 색만 `missed`로 돌린다.

## app 호출 순서

1. `DiagramApplier.apply`: `BoxComments`로 크기·글자 크기를 읽어 변환기에 넘기고, 그린 상자의 `BoxLook`을 `codeLooks`로 기억한다.
2. 크기 끌기를 놓을 때(`MoveListener.mouseReleased`)와 UMLet 명령 뒤(`Controller.addCommandListener`: 색 메뉴, 글자 크기 메뉴, 되돌리기) `reportStyles`가 `CanvasStyles.changes(codeLooks, 지금)`을 구한다.
3. `CodeEditorPanel.onBoxesRestyled`가 `CanvasStyles.write`로 코드를 고친다. 적지 못한 꾸밈은 `codeLooks`에 이전 값으로 남아 `hasCanvasOnlyEdits`가 참이 된다.
4. 코드가 바뀌었으므로 보통처럼 다시 해석·다시 그린다.
5. 저장(`pinBoxPositions`)은 `stylesToPin`(아직 적지 않은 꾸밈 + 다시 열면 크기가 달라질 클래스 상자)을 적고, 다시 그리지 않으므로 `rememberStyled`로 `codeLooks`를 고친다.

- 놓을 때는 꾸밈을 먼저 적고 `@layout`을 나중에 적는다. style 문장 위치가 마지막으로 해석한 글 기준이기 때문이다.
- 끄는 중(마우스 누름)의 크기 명령은 적지 않는다. 놓을 때 한 번 적는다.

## 한계

- 시퀀스 참여자 색은 적을 형식을 정하지 않았다(이슈 표의 "넣을지 결정").
- 관계선·메시지의 글자 크기와 색은 적지 않는다. 관계 ID를 쓰는 선 꺾임(2단계)과 함께 정한다. 여러 요소를 골라 한 번에 바꾸면, 클래스 쪽 변경으로 다시 그릴 때 이 요소들의 변경은 사라진다.
- 색·글자 크기를 바꾼 뒤 다시 그리면 UMLet 되돌리기 기록이 비워진다(상자 이동과 같다).
- `classDef`가 준 색은 기본 색으로 되돌릴 수 없다. 캔버스에만 있는 편집으로 남는다.
- 시퀀스 색은 `%% @style` 줄로 저장된다(약속 `layout-comment.md` 9절, 구현 `SequenceStyles`).
- 시퀀스 메시지 선을 꺾을 수는 있지만 저장되지 않는다(UML 시퀀스 메시지는 수평이 원칙).

## 검증

- BoxCommentsTest 10건, ClassStylesTest 14건, CanvasStylesTest 7건: 형식, 삽입 위치, 원문 보존, classDef 순서, 기본값 되돌리기, 적지 못한 꾸밈
- class ManualSizeAndFontTest 9건, sequence ManualHeaderSizeAndFontTest 4건: 변환기 규칙
- app CanvasStylesToCodeTest 6건(진짜 파서·UMLet 캔버스): 편집 → 코드, 다른 상자 이동 뒤 유지, 저장 → 새 창에서 열기 → 같은 그림, 코드 수정 규칙 1~5
