# 2026-11-23 캔버스 연결선 꺾임·끝점 → 코드 (#45 2단계)

- 브랜치: `feat/sync/relation-route` / 작성: 김은솔 / 기록: 22:01

## 변경
- 약속 `layout-comment.md` 8절 `%% @route` 추가, `id-rule.md` 2·5절에 관계 ID를 쓰는 곳과 한계 보강(뜻 바꾸지 않는 추가)
- sync: `RelationIds`(관계 ID), `RouteComments`(`@route` 읽기·쓰기). 사용법 `docs/sync/relation-routes.md`
- class(영역 밖): `RelationRoute`(끝점 변·거리, 꺾임점 절대 좌표), `ClassDiagramConverter.convert`에 routes 인자
- app(영역 밖): `DiagramApplier.reportRoutes`·`routesToPin`·`rememberRoutes`·`resetRoutes`, `CodeEditorPanel.onRoutesChanged`, 저장 때 경로 기록, `RouteMenu`("선 자동 경로로"), `StandaloneGUI` 오른쪽 단추 메뉴에 추가
- 테스트 23건: `RelationRouteTest` 7, `RouteCommentsTest` 9, `RelationRoutesToCodeTest` 7(진짜 파서·UMLet 캔버스). `README.md` 한계 갱신

## 남은 일
- 실제 화면에서 선 중간 끌기·끝점 끌기·"선 자동 경로로" 메뉴 확인
- lollipop·시퀀스 메시지 경로, 관계선 글자 크기·색(같은 관계 ID로 가능), 글 내용(3단계)

## 결정
- 점이 두 개만 남아도 줄을 지우지 않음. 자동 경로와 같을 때와 "선 자동 경로로" 메뉴로만 지움(끝점만 옮긴 곧은 선 보존)
- 끝점은 변·거리, 꺾임점은 절대 좌표로 비교. 상자 이동으로 붙은 끝점이 따라간 것은 편집이 아님
- 경로 없는 선은 직접 끈 선이나 꺾임점이 바뀐 선만 기록. 상자 크기 변경으로 끝점 거리만 바뀐 것은 자동 경로 유지
- 떼어 낸 끝점은 가장 가까운 변에 붙임. 거리는 위·아래 변은 왼쪽 끝, 좌·우 변은 위쪽 끝에서 재고 변 길이를 넘으면 변 끝

## 문제
- 작업 환경에서 Maven 저장소 접근 불가 → 의존 라이브러리를 소스로 빌드해 `javac`로 컴파일, 테스트 361건 통과 확인 → CI에서 다시 확인 필요
