# 2026-11-27 #107 A5: 활성 상자를 생명선 안에, 그리지 않는 note를 틀 범위에서 제외

- 브랜치: `fix/sequence/107-a5-activation-note` / 작성: Claude(조성민) / 기록: 16:40

## 변경
- `StatementLayout`: 끝난 활성 막대의 가장 낮은 아래 끝을 기록하고 몸통 끝을 `max(마지막 커서 + 20, 그 값 + 10)`으로 정함
- `StatementLayout`: note를 그릴 수 있는지 먼저 확인한 뒤 그 참여자를 묶음 범위에 넣음
- `SequenceDiagramConverter.convert` Ensures, `docs/sequence/design.md` 7.5절을 새 계산식으로 고침(리뷰 지적)
- `SequenceDiagramConverterTest` 2건 추가. 수정 전 실패 확인

## 남은 일
- 없음

## 문제
- Maven 저장소 접근 불가 → JavaCC 생성 클래스를 빈 껍데기로 두고 `javac` 직접 컴파일, sequence 62건·sync 31건 통과. 전체 빌드는 CI 통과
