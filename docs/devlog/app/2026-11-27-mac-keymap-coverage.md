# 2026-11-27 맥 코드창 키 테스트 빈칸 막기

- 브랜치: `test/app/mac-keymap-coverage` / 작성: 최정빈 / 기록: 15:49

## 변경
- `CodeEditorPanelTest.java`: 키 테스트 표를 `MAC_KEY_CASES` 한 곳으로 모음. 빠졌던 Option+→, Option+Shift+→, Option+Delete 3줄 추가(11 → 14)
- `CodeEditorPanelTest.macEditingKeysAreAllTested`: `bindMacEditingKeys`가 묶은 키 목록과 `MAC_KEY_CASES`를 대조. 한쪽에만 있으면 실패
- `docs/ARCHITECTURE.md`: app 절에 #75 현황과 결정 1~5 결과 한 줄

## 남은 일
- 맥 키 처리 통합(#75 결정 4): 발표 뒤, 별도 이슈
- 실제 맥 키보드 확인

## 결정
- Option+→ 기대값은 맥 표준(단어 끝)이 아니라 지금 Java 동작으로 고정. 결정 5를 바꾸면 이 줄이 실패해서 알려 줌
- 제품 코드는 바꾸지 않음. 묶은 키 목록은 코드창 자체 입력 맵의 `keys()`로 읽음(부모 맵 제외)

## 문제
- #75 실측표는 14개였으나 테스트 표는 11개 → 표를 손으로 옮기며 3줄 누락 → 묶은 키와 표를 자동 대조. 1줄을 일부러 빼면 빠진 키 이름과 함께 실패함을 확인
