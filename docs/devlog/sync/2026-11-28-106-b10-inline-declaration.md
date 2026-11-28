# 2026-11-28 #106 B10: 선언과 문장이 한 줄이면 캔버스 편집을 코드에 쓰지 못하던 문제

- 브랜치: `fix/sync/106-b10-inline-declaration` / 작성: 김은솔 / 기록: 05:40

## 변경
- 새 도우미 `DiagramDeclaration.find`: 주석을 더할 선언 줄을 찾음. 브리지(`parse.mjs`의 `detect`)와 같이 빈 줄·`%%` 줄을 건너뛴 첫 줄이 `classDiagram`·`classDiagram-v2`·`sequenceDiagram`으로 시작하고, 바로 뒤에 낱말 글자(`[A-Za-z0-9_-]`)가 이어지지 않으면 선언 줄. `sequenceDiagram;participant S`, `sequenceDiagram participant S`, `sequenceDiagram%% 주석` 모두 선언 줄
- `LayoutComments`·`BoxComments`·`SequenceStyles`·`RouteComments`: 줄 전체가 선언 낱말인지 보던 정규식(`HEADER`)을 지우고 이 도우미를 씀. 주석은 선언 줄 다음 줄에 넣고 선언 줄의 글은 바꾸지 않음
- 테스트
  - `DiagramDeclarationTest` 5건: 선언 줄 판정(한 줄 선언·공백·`%%`·앞 주석 줄), 선언이 아닌 글, 네 쓰기 함수의 첫 주석 위치, 경로 주석, 이어지는 주석 위치
  - `InlineDeclarationBridgeTest`(새 파일, 진짜 파서) 2건: 이슈 테스트(`@style`·`@layout`)와 `@size`·`@font`를 세 가지 한 줄 선언으로, `note over S: sequenceDiagram`

## 리뷰 반영 (ReuHomi, 13:47)
- 맨 앞 머리말(`---` … `---`)이 있으면 첫 줄 `---`에서 선언이 아니라고 끝나, 머리말 있는 파일의 캔버스 편집이 코드에 안 들어가던 회귀를 고침
- `DiagramDeclaration.frontMatterEnd`: 브리지 `prep.mjs`와 같은 기준(0번 줄과 닫는 줄이 `-{3}[ \t]*`, 닫는 줄이 없으면 머리말 아님)으로 머리말 다음 줄부터 찾음
- `DiagramDeclarationTest.frontMatterBeforeTheDeclarationIsSkipped`: class·sequence 머리말, 닫는 줄 뒤 공백, 닫는 줄 없음, 맨 앞이 아닌 `---`, `@layout` 위치

## 남은 일
- 없음

## 결정
- 이슈는 "줄 끝이나 `;`"를 선언 뒤로 들었지만, 브리지는 `sequenceDiagram participant S`(공백)와 `sequenceDiagram%% 주석`도 받아서 같이 선언 줄로 봄
- 선언은 첫 내용 줄에서만 찾음. 브리지도 첫 내용 줄로 종류를 정하므로, 뒤 줄에 나오는 `sequenceDiagram` 글자를 선언으로 잘못 고를 일이 없음
- 이슈의 세 함수에 더해 같은 정규식을 쓰던 `RouteComments`도 고침. 클래스 문법은 선언 줄 뒤에 문장을 받지 않아 동작은 지금과 같음
- `ClassStyles`의 "마지막 비어 있지 않은 줄" 판정은 들여쓰기에만 쓰여 그대로 둠

## 문제
- 수정 전 확인: `sequenceDiagram;participant S`에서 색·이동·크기·글자 크기가 모두 코드에 안 들어가고 상태 줄에 "선언 줄이 없습니다"
- 이 환경에서는 `ImageExportTest` 1건이 실패하지만 로컬 빌드용 대체 `OutputHandler` 때문(main에서도 같음)
