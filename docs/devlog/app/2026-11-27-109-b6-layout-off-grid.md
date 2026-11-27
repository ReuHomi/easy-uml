# 2026-11-27 #109 B6: 격자에 맞지 않는 @layout 좌표가 저장 때 내림되던 문제

- 브랜치: `fix/app/109-b6-layout-off-grid` / 작성: 김은솔 / 기록: 14:40

## 변경
- `DiagramApplier.onGrid`: `@layout` 좌표를 UMLet이 그릴 격자 칸(10 px, 음수도 내림)으로 내린 뒤 변환함(`fixedPositions`, `sequenceFixedPositions`). 연결선 끝점을 그려진 상자 테두리에서 계산하게 됨
- `DiagramApplier.positionsToPin`: 저장 때 적을 위치. 옮기지 않은 상자(코드 좌표를 내린 값 == 화면 위치)는 사람이 쓴 좌표를 그대로 둠
- `CodeEditorPanel.pinBoxPositions`: `boxPositions` 대신 `positionsToPin`을 씀
- 테스트 2건: `RelationRoutesToCodeTest`(진짜 파서, `@layout Animal 123 87` → 선이 상자에 붙음·캔버스 편집 없음·저장해도 코드 그대로·다시 열면 같은 그림·옮기면 그려진 위치를 적음), `DiagramApplierTest`(`onGrid` 내림 규칙)

## 남은 일
- 이슈의 완료 기준 1 중 "A가 (123, 87)에 그려짐"은 못 함. UMLet `DrawPanel.updatePanelAndScrollbars`가 캔버스를 갱신할 때마다 모든 요소를 격자에 맞춰 내림함. 고치려면 app 영역 밖(`com/baselet/diagram/DrawPanel.java`, 표에 없는 `com.baselet` 코드) 수정과 승인이 필요하고, 격자를 전제로 한 UMLet 끌기·확대 동작 전체에 영향을 줌. 이슈에 영역 밖 요청으로 남김
- 150% 등에서 확대를 바꾸면 UMLet `zoomEntities`가 위치를 다시 격자에 맞춤(수정 전부터 있던 동작)

## 결정
- 화면은 격자 위치, 코드는 사람이 쓴 좌표로 둠. 다시 열면 같은 그림이고, 저장이 코드를 바꾸지 않음
- 이슈의 작은 수정("100%에서 zoomEntities를 부르지 않기")은 효과가 없어서 쓰지 않음. 바로 뒤 `updatePanelAndScrollbars`가 다시 내림하고, 오히려 선 점만 내림하지 않아 선이 상자에서 떨어짐(앱 동작으로 확인)

## 문제
- 수정 전 확인: `@layout A 123 87`을 열면 상자는 (120, 80)인데 선 끝점은 (178, 117)처럼 상자 밖에 남음. 저장하면 `@layout A 120 80`으로 바뀜
