# devlog: app

형식은 .agents/skills/devlog-writer/SKILL.md를 따른다.

## 2026-10-06 Mermaid 코드창과 UMLet 캔버스 배치

- 브랜치: `feat/app/code-pane` / 작성: Codex / 기록: 15:32

### 변경
- `CodeEditorPanel.java`: Mermaid 입력용 텍스트 영역과 현재 동작 범위 안내 추가.
- `StandaloneGUIBuilder.java`: 기존 UMLet 분할 화면 왼쪽에 코드창 배치.
- `CodeEditorPanelTest.java`: 코드창 입력과 캔버스 구성 검증.

### 결정
- Mermaid 입력은 화면에만 보관. 파서 호출·저장 형식은 후속 영역 간 약속에 연결.

### 문제
- Java 25의 기존 ZIP 조립기 오류 → Java 11로 패키징과 테스트 통과.

### 남은 일
- parser와 app의 호출 시점·오류 표시 약속 확정 후 입력 반영.
- Mermaid 코드 저장 형식과 캔버스 편집 동기화 확정 후 영속화.

## 2026-10-07 코드창 PR 준비

- 브랜치: `feat/app/code-pane` / 작성: Codex / 기록: 09:04

### 변경
- PR #4 병합 후 `main` 기준으로 앱 패치 이식, parser 문서 유지.
