# 2026-11-19 캔버스 상자 이동 → 배치 주석 (sync 순수 함수)

- 브랜치: `feat/sync/move-to-code` / 작성: Claude / 기록: 21:42

## 변경
- `com.easyuml.sync.CanvasMoves`: `layoutName`, `toLayoutPoint`, `moved`, `writeAll` 추가
- `CanvasMovesTest`: 11건. 확대 200%·50% 좌표 변환, 옮긴 상자만 고르기, 여러 줄 기록, 화면 → 코드 되읽기
- `docs/sync/layout-comments.md`: CanvasMoves 사용법과 app 호출 순서
- `docs/ARCHITECTURE.md` sync 절: CanvasMoves 설명, 현황 줄

## 남은 일
- app: `DiagramApplier`에서 상자 놓기 감지, `CodeEditorPanel`에서 `writeAll` 결과 반영(별도 PR)
- 되돌리기(undo)와 방향키 이동은 감지하지 않음. 필요하면 app의 `Controller` 연결 검토

## 결정
- 옮긴 상자는 이벤트 내용이 아니라 직전·지금 위치 비교로 고름. 여러 상자를 함께 끌어도 한 번에 기록됨
- 좌표 변환은 `DiagramApplier.fixedPositions`와 같은 식(grid 10 기준 환산 + 원점 보정). 나누어떨어지지 않으면 반올림

## 문제
- 작업 환경에서 Maven 저장소 접근 불가 → JUnit 4.13.2와 `umlet-elements` 소스로 `javac --release 8` 직접 컴파일해 sync 테스트 25건 통과 확인 → CI에서 다시 확인 필요
