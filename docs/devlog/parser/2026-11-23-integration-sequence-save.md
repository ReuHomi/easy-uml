# 2026-11-23 시퀀스 경로와 저장·다시 열기 통합 테스트

- 브랜치: `test/parser/integration-sequence-save` / 작성: MeatYogurtSoup / 기록: 09:45

## 변경
- `PipelineSupport.java`, `SequencePipelineTest.java`: 예시 06·07의 모델과 요소 key, 배치 주석 왕복, 이전 참여자 위치 보존, 같은 글의 배치 일치 확인.
- `SaveReopenPipelineTest.java`: 클래스·시퀀스 글과 요소 보존, 옮긴 상자 위치, BOM·CRLF 파일 정규화 확인.
- `docs/parser/integration-tests.md` 1–4절과 `docs/ARCHITECTURE.md` parser 현황 줄 갱신. #43의 R16·R17·R18 표 갱신 요청 반영.
- JDK 11·Node 22.23.2로 직접 실행한 JUnit 4 검사에서 테스트 9건, 실패 0건, 건너뜀 0건. PR #43 통합 배포본과 시작 제한 180초 사용.

## 남은 일
- npm 레지스트리 DNS 조회 실패와 로컬 부분 체크아웃으로 문법 빌드, 전체 Maven 검사 및 SpotBugs 미검증.
