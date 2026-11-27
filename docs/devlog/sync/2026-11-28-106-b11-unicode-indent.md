# 2026-11-28 #106 B11: Unicode 공백으로 들여쓴 주석 줄을 못 찾아 같은 줄을 또 쓰던 문제

- 브랜치: `fix/sync/106-b11-unicode-indent` / 작성: 김은솔 / 기록: 07:30

## 변경
- 새 도우미 `CommentSpace`
  - `isSpace`: 브리지(`comments.mjs`)가 쓰는 JavaScript `\s`·`trim()`과 같은 공백 글자(ASCII 공백 6개, U+00A0, U+1680, U+2000~200A, U+2028, U+2029, U+202F, U+205F, U+3000, U+FEFF)
  - `edgesToAscii`: 줄 앞뒤의 이런 글자 중 ASCII가 아닌 것만 같은 개수의 ASCII 공백으로 바꿈. 길이가 같아 찾은 위치를 원래 줄에 그대로 쓸 수 있음. 바꿀 것이 없으면 같은 글을 그대로 돌려줌
- `LayoutComments`·`BoxComments`·`SequenceStyles`·`RouteComments`: 주석 줄을 정규식에 맞추기 전에 `edgesToAscii`를 거침(읽기, 고치기, 지우기, 새 줄 위치 기준 모두)
- 줄을 고칠 때 줄 전체를 새로 만들지 않고 숫자나 값 부분만 바꿈. 앞의 U+00A0 들여쓰기와 뒤 공백이 그대로 남음
- 테스트
  - `CommentSpaceTest` 6건: 공백 글자가 JavaScript와 정확히 같은지(U+0000~U+FFFF 전부), 앞뒤만 바뀌고 가운데는 그대로인지, 들여쓴 `@layout`·`@size`·`@font`·`@style`·`@route` 줄의 고치기·지우기
  - `UnicodeIndentBridgeTest`(새 파일, 진짜 파서) 4건: 이슈 테스트(`@layout` 한 줄만 (50,80)), `@size`(U+00A0·U+3000·U+2003·U+FEFF), 시퀀스 `@style`, `@route`. 각각 Java가 원문에서 읽은 값과 브리지 주석에서 읽은 값이 같은지

## 남은 일
- B10(#135)의 `DiagramDeclaration.find`는 Java `trim()`을 써서 U+00A0으로 들여쓴 선언 줄(` classDiagram`)을 선언으로 보지 않음. #135 병합 뒤 같은 도우미로 맞추는 후속 PR

## 결정
- 정규식의 `\s`를 `UNICODE_CHARACTER_CLASS`로 바꾸지 않음. Java의 Unicode `\s`는 U+FEFF를 넣지 않고 U+0085를 넣어 브리지와 다르고, 모든 주석 정규식을 건드려야 함
- 가운데 공백(`@layout A 10 20`)은 바꾸지 않음. 브리지도 가운데는 그대로 넘기고 Java가 같은 정규식으로 읽으므로 원문 읽기와 브리지 읽기가 지금처럼 같음
- 속도: 앞뒤 글자만 보고, 바꿀 것이 없으면 새 글을 만들지 않음. 2,700줄 코드에서 이동·크기·글자 크기 쓰기와 세 번 읽기를 한 번 하는 데 고치기 전후 모두 약 2.3~2.8ms(차이는 측정 흔들림 안)

## 문제
- 수정 전 확인: U+00A0으로 들여쓴 `@layout A`가 있는 코드에서 A를 옮기면 새 `@layout A` 줄이 하나 더 생기고, 저장 뒤 다시 열면 옛 위치로 그려짐. 시퀀스 `@style`도 색을 바꾸면 줄이 하나 더 생김
- 이 환경에서는 `ImageExportTest` 1건이 실패하지만 로컬 빌드용 대체 `OutputHandler` 때문(main에서도 같음)
