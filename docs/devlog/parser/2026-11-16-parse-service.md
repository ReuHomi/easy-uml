# 2026-11-16 파서 호출 약속과 ParseService

- 브랜치: `feat/parser/parse-service` / 작성: ReuHomi / 기록: 06:28

## 변경
- `docs/contracts/parser-invocation.md`(새 약속, 초안): 부르는 도구, 시점(마지막 `submit` 뒤 300ms), 결과 처리, 오류 표시(상태 줄 한 줄), 실행 조건
- `ParseService`: 작업 스레드 하나(`easyuml-parse`, 데몬)에서 해석. 세대 번호(`AtomicLong`)로 예약 전·해석 뒤 두 번 확인해 옛 글의 결과를 버림. `warmUp`, `close`(파서가 `Closeable`이면 닫음), `forRepository`
- 파서의 `RuntimeException`은 `ParseResult.failure("파서 내부 오류: " + 메시지)`로 바꿈. 작업 스레드가 죽지 않음
- `ParseServiceTest` 9건(8건은 가짜 파서, 1건은 Node 브리지로 예시 01-class-basic 일치). 기다림은 `CountDownLatch.await`, "일어나지 않음"만 200ms
- 빌드(-P checks, JDK 11): umlet-standalone 테스트 99 → 108, 실패 0, 건너뜀 0. `ParseServiceTest` 3회 반복 통과

## 결정
- 해석 뒤 확인에 닫힘 여부(`closed`)도 넣음. `close`의 세대 증가와 `shutdownNow` 사이에 들어온 `submit`이 결과를 넘기지 않게 함
- `com.easyuml.parser`는 Swing을 쓰지 않음. 화면 스레드로 넘기는 일은 app이 `callbackExecutor`로 정함

## 남은 일
- app: 앱 시작 때 `ParseService.forRepository(SwingUtilities::invokeLater, listener)`와 `warmUp()`, `CodeEditorPanel` 글 변경 때 `submit`, 약속 3·4절대로 결과 처리, 앱 종료 때 `close()`
- app: CI에 `mermaid-bridge`의 `npm ci && npm run build:grammar && npm test` 추가(이전 요청과 같음)
- 문법 오류 문구의 한국어 안내(parser)
