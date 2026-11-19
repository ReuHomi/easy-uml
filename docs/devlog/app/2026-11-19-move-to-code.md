# 2026-11-19 캔버스 상자 이동 → 코드창 연결

- 브랜치: `feat/app/move-to-code` (`feat/sync/move-to-code` 위) / 작성: Claude / 기록: 21:50

## 변경
- `DiagramApplier`: 생성 요소에 `MoveListener`(마우스 놓기) 추가, `reportMoves`로 직전 위치와 비교해 옮긴 상자만 콜백. 새 생성자 `(handler, onBoxesMoved)`
- `DiagramApplier.fixedPositions`: 좌표 환산을 `CanvasMoves.toLayoutPoint`로 통일
- `CodeEditorPanel.onBoxesMoved`: `CanvasMoves.writeAll` 결과로 코드 교체, `caretAfterEdit`로 커서 유지. 실패하면 상태 줄에 이유
- `DiagramApplierTest`: 3건 추가(옮긴 상자만 알림, 놓기 → 코드창 `%% @layout` 줄, 커서 위치)
- `docs/ARCHITECTURE.md` app 절: 이동 → 코드 설명과 현황 줄

## 남은 일
- 실제 화면에서 끌어 놓기 확인(확대 100%가 아닐 때 포함)
- 되돌리기(undo)·방향키 이동 감지. 필요하면 `com.baselet.gui.command.Controller`에 명령 실행 알림 추가 검토
- sync 절 현황 줄은 sync PR 병합 뒤 sync 담당이 갱신

## 결정
- UMLet `Controller`를 고치지 않고 요소 컴포넌트에 마우스 리스너를 더함. `com.baselet` 수정 없이 끌어 놓기만 잡음
- 놓기 처리는 `invokeLater`로 미룸. UMLet의 `MoveEnd`가 같은 이벤트에서 끝난 뒤 위치를 읽기 위함
- 코드 교체 뒤 재해석에서는 주석 값과 실제 위치가 같아 상자가 움직이지 않음(`fixedPositions`의 주석 우선 규칙)

## 문제
- 작업 환경에서 Maven 저장소 접근 불가, `umlet-swing` 외부 라이브러리 없음 → `javac`로 타입 검사만 통과 확인(오류는 이 PR과 무관한 UMLet 파일뿐) → app 테스트 실행은 CI에서 확인 필요
