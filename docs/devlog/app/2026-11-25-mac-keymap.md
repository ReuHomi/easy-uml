# 2026-11-25 맥 코드창 이동·선택·단어 지우기 키

- 브랜치: `fix/app/mac-keymap` / 작성: 최정빈 / 기록: 10:23

## 변경
- `CodeEditorPanel.java`: `bindMacEditingKeys` 추가. 맥에서만 Cmd+←/→/↑/↓, Option+←/→, 각 Shift 선택, Option+Backspace/Delete를 맥 표준 동작에 묶음
- `CodeEditorPanelTest.java`: Metal 테마 + 바깥 바인딩(메뉴 역할) 경쟁을 거치는 재현 테스트 11케이스, Cmd+Backspace 미연결 테스트

## 남은 일
- 팀 결정: Cmd+Backspace(줄 앞부분 지우기), Ctrl+A/E(맥 Emacs 키, 지금 Ctrl+A는 전체 선택), 코드창 포커스 중 메뉴 우선 키 목록
- 실제 맥 키보드 수동 확인

## 결정
- Ctrl 바인딩을 Cmd로 일괄 복사하지 않음. Ctrl+←가 단어 이동이라 복사하면 Cmd+←가 줄 처음이 아닌 단어 이동이 됨
- 기존 `bindMenuShortcuts`·`bindUndoShortcuts`는 그대로 둠. 윈도우에서도 쓰는 Ctrl/Cmd 공용 바인딩이라 맥 전용과 분리

## 문제
- 이전 테스트는 입력 맵 값만 확인 → 메뉴와의 경쟁 미검증 → `processKeyEvent`로 코드창→바깥 순서를 거치게 함. 수정 제거 시 실패 확인
- 실측: 수정 전 위 14개 키 모두 코드창·메뉴 어느 쪽도 처리 안 함(직접 키 이벤트 프로그램, Metal + Cmd 메뉴)
