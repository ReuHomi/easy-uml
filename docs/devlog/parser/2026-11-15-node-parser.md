# 2026-11-15 NodeMermaidParser: Java에서 진짜 파서 호출

- 브랜치: `feat/parser/node-parser` / 작성: ReuHomi / 기록: 12:35

## 변경
- `NodeMermaidParser`: Node 브리지를 띄워 한 줄 JSON으로 해석. 첫 `parse` 때 시작, hello로 schema 1 확인. 시간 제한 시작 15초·요청 3초. 시작 실패·시간 초과·종료·`op: error`는 `ParseResult.failure`, 다음 `parse` 때 다시 띄움
- `BridgeResponse`(패키지 전용): 응답 한 줄의 값. `ModelJson`에 `helloRequest`·`parseRequest`·`parseResponse` 추가
- `BridgeJsonTest` 8건(Node 없이 돎), `NodeMermaidParserTest` 5건(예시 10쌍 일치, 예시 밖 글, 문법 오류, 강제 종료 뒤 재시작, 응답 없는 가짜 브리지의 시간 초과). Node나 `dist/`가 없으면 Assume으로 건너뜀
- 빌드(-P checks, JDK 11): umlet-standalone 테스트 51 → 64, 실패 0, 건너뜀 0

## 결정
- 프로그램 하나의 상태(Process, 쓰기, 응답 큐, 표준 오류 마지막 20줄)를 안쪽 클래스 `Bridge`에 모음. 재시작 때 이전 프로그램의 줄이 새 큐에 섞이지 않음
- 응답 큐의 출력 끝 표시는 문자열이 아닌 전용 객체. 브리지가 어떤 줄을 써도 끝 표시와 헷갈리지 않음
- hello 응답이 형식 오류이거나 op가 hello가 아니어도 시작 실패로 처리(명세 밖 경우)

## 남은 일
- app: CI에 `mermaid-bridge`의 `npm ci && npm run build:grammar && npm test` 추가 요청. 없으면 CI에서 `NodeMermaidParserTest`는 건너뜀
- Node 없는 PC용 설치 묶음을 app과 정함
- 다른 영역에서 `FakeMermaidParser.fromRepository()`를 `NodeMermaidParser.fromRepository()`로 교체
