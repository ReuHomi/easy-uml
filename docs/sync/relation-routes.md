# 연결선 경로 → 코드 (`%% @route`)

## 기준

- 이슈: #45 2단계
- 약속: docs/contracts/layout-comment.md 8절, 관계 ID는 docs/contracts/id-rule.md 2절
- 구현: com.easyuml.sync.RelationIds, RouteComments / com.easyuml.classdiagram.RelationRoute
- 좌표: 끝점은 상자의 변과 거리, 꺾임점은 확대 100%(grid 10) 기준 절대 px

## 공개 함수

| 함수 | 입력 | 출력 |
|---|---|---|
| RelationIds.of(relations) | 모델의 관계 목록(코드 순서) | 관계 index → ID(6칸, lollipop 제외) |
| RouteComments.read(comments 또는 source) | 원문 순서의 주석, 또는 원문 | ID → 경로 |
| RouteComments.write(source, id, route) | 원문, ID, 경로(null이면 줄 지움) | 고친 원문 |
| RouteComments.writeAll(source, edits) | 원문, ID → 경로(null 가능) | 고친 원문 |
| RelationRoute.of(fromBox, points, toBox) | 양 끝 상자, 선의 점(절대 px) | 경로(끝점 변·거리, 꺾임점) |
| RelationRoute.points(fromBox, toBox) | 양 끝 상자 | 선의 점(절대 px) |
| ClassDiagramConverter.convert(..., routes, ...) | 관계 index → 경로 | 경로대로 그린 선 |

## app 호출 순서

1. `DiagramApplier.apply`: `RelationIds`로 ID를 만들고 `RouteComments.read`의 경로를 index로 바꿔 변환기에 넘긴다. 그린 선마다 화면 경로를 `drawnRoutes`로 기억한다.
2. 요소를 놓을 때(`MoveListener`, 놓은 요소를 함께 넘김)와 UMLet 명령 뒤에 `reportRoutes`가 바뀐 선을 고른다(약속 8절 "적는 규칙"). 자동 경로는 지금 상자 위치·크기로 변환기를 한 번 더 돌려 구한다.
3. `CodeEditorPanel.onRoutesChanged`가 `RouteComments.writeAll`로 코드를 고친다. 그 뒤 보통처럼 다시 그린다.
4. 저장(`pinBoxPositions`)은 `routesToPin`을 함께 적고, 다시 그리지 않으므로 `rememberRoutes`로 기준을 고친다.
5. 오른쪽 단추 메뉴 "선 자동 경로로"(`RouteMenu`)는 `resetRoutes`로 고른 선의 줄을 지운다.

- 놓을 때 순서: 꾸밈(`reportStyles`) → 경로(`reportRoutes`) → 위치(`reportMoves`). style 문장 위치가 마지막 해석 글 기준이라 꾸밈이 먼저다. 경로와 위치는 줄 단위라 순서에 영향이 없다.

## 검증

- RelationRouteTest 7건: 변·거리 계산, 떼어 낸 끝점, 줄어든 상자, 상자 이동 뒤 같은 경로, 변환기
- RouteCommentsTest 9건: 관계 ID, 읽기·쓰기, 삽입 위치, 지우기, 잘못된 줄
- app RelationRoutesToCodeTest 7건(진짜 파서·UMLet 캔버스): 꺾임점 → 이동 뒤 유지 → 저장·다시 열기, 끝점만 옮긴 곧은 선, 상자 이동은 적지 않음, 상자 크기 바꿔도 꺾임점 유지, 자동 경로로 메뉴, 같은 관계 여러 개·화살표 종류 변경, 떼어 낸 끝점
