# 2026-11-16 통합 테스트가 sync의 LayoutComments를 거치게 함

- 브랜치: `test/parser/integration-sync` / 작성: MeatYogurtSoup / 기록: 17:52

## 변경
- `umlet-standalone/src/test/java/com/easyuml/parser/integration/PipelineSupport.java`: 대역 `fixedPositions`와 쓰지 않게 된 `parseInt`, import 4개 삭제. `draw`가 `LayoutComments.readComments(model.getComments())` 사용
- `.../integration/ClassPipelineTest.java`: `movedBoxRoundTripThroughComment`가 `LayoutComments.write`로 글을 만들고, 되쓴 글이 진짜 파서에서 ok인지 확인. `movedTwiceKeepsOneCommentAndLastPosition` 추가(10번)
- `docs/parser/integration-tests.md`: 도우미 표, R5·R10 행, 4절 sync 항목 갱신
- `docs/contracts/parser-invocation.md` 3절 2번: 변환을 부를 때 이전 배치를 `previous`로 넘긴다는 문장 추가. 뜻을 바꾸지 않는 추가
- `docs/ARCHITECTURE.md` parser 절: 통합 테스트 현황 줄 갱신
- 빌드(-P checks, JDK 11): umlet-standalone 테스트 132 → 133, 실패 0, 건너뜀 0. 제품 코드 변경 없음

## 남은 일
- app: `DiagramApplier`가 지금 캔버스의 배치를 돌려주면 `convert`의 `previous`로 넘김(약속 3절)
- sync: 이동 감지(캔버스 → `write` 호출)가 들어오면 화면 없이 부를 수 있는 부분을 이 틀에 추가
- sequence 변환이 들어오면 `SequencePipelineTest` 추가
