# 2026-11-23 시퀀스 경로와 저장·다시 열기 통합 테스트

- 브랜치: `test/parser/integration-sequence-save` / 작성: MeatYogurtSoup / 기록: 09:45

## 변경
- `PipelineSupport.java`, `SequencePipelineTest.java`: 예시 06·07의 모델과 요소 key, 배치 주석 왕복, 이전 참여자 위치 보존, 같은 글의 배치 일치 확인.
- `SaveReopenPipelineTest.java`: 클래스·시퀀스 글과 요소 보존, 옮긴 상자 위치, BOM·CRLF 파일 정규화 확인.
- `docs/parser/integration-tests.md` 1–4절과 `docs/ARCHITECTURE.md` parser 현황 줄 갱신. #43의 R16·R17·R18 표 갱신 요청 반영.
- GitHub Actions Node 22.22.2·JDK 11 `clean install -P checks` 통과. `umlet-parent` 0건, `umlet-elements` 114건, `umlet-res` 0건, `umlet-swing` 6건, `umlet-standalone` 283건(새 테스트 9건 포함). 실패·오류·건너뜀 0건, SpotBugs 통과. Node 테스트 47건 통과.

## 남은 일
- 없음.
