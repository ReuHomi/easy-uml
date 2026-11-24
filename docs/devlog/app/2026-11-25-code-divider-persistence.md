# 2026-11-25 코드창 분할선 위치 저장·복원

- 브랜치: `feat/app/code-divider-persistence` / 작성: 최정빈 / 기록: 00:09

## 변경
- `StandaloneGUIBuilder.createCodeSplitPane`: 저장한 코드창 폭으로 시작하고 이후 분할선 위치 변경을 `Config`에 기록함.
- `Config`, `ConfigHandler`: 기존 설정 파일의 `code_split_position` 저장·로드 연결 15줄 추가함. 기본 300, 0은 접힘, 음수는 기본값으로 복원함.
- `CodeEditorPanel`: 창 크기가 바뀌면 분할선 위치를 가용 폭과 양쪽 최소 폭에 맞춤.
- `CodeDividerPersistenceTest`: 실제 설정 파일 저장·로드와 새 분할 창 복원, 기본값·잘못된 설정·접힘·좁은 폭 7건 통과함. Java 11 `clean install -P checks`와 정적 검사 통과, 전체 494건 실패·오류·건너뜀 0건.
- `docs/ARCHITECTURE.md`: app 절의 설정 저장 방식과 이번 기능 상태만 갱신함.

## 남은 일
- CI 및 OS별 테마의 실제 GUI 수동 검수 남음.

## 결정
- #5 리뷰의 이월 요청에 따라 코드창 위치를 `main_split_position`과 분리함. 분할선을 움직일 때 메모리에 기록하고 디스크 쓰기는 기존 앱 종료 설정 저장을 사용함.
