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
## 2026-10-06 데스크톱 빌드와 첫 실행 정리

- 브랜치: `chore/app/desktop-build` / 작성: Codex / 기록: 15:36

### 변경
- `pom.xml`: Maven reactor에서 웹·VS Code·Eclipse 모듈 7개 제외, 데스크톱 4개 모듈 유지.
- `MainStandalone.java`: 설정 파일이 없는 첫 실행에서도 GUI 테마 초기화.

### 결정
- 제거 대상 모듈의 소스 디렉터리는 보존. 데스크톱 빌드 경로에서 먼저 제외.

### 문제
- 빈 설정에서 `ConfigHandler.loadConfig()` 조기 반환 → `OwnSyntaxPane` 오류 → 설정 로드 후 GUI 테마가 비어 있으면 초기화.

### 남은 일
- 배포 범위 합의 후 비데스크톱 소스 디렉터리 제거 여부 결정.
- Java 11 빌드·실행 요구사항을 배포 문서에 반영.

## 2026-10-07 데스크톱 빌드 PR 준비

- 브랜치: `chore/app/desktop-build` / 작성: Codex / 기록: 09:10

### 변경
- PR #4 병합 후 `main` 기준으로 앱 패치 이식, parser 문서 유지.
- `MainStandalone.java`: 기존 설정의 배율을 읽은 뒤 기본 GUI 테마 초기화.
## 2026-10-14 main 대상 데스크톱 CI 수정

- 브랜치: `chore/app/ci-main` / 작성: Codex / 기록: 09:11

### 변경
- `.github/workflows/maven.yml`: push·PR 대상을 main으로 수정, standalone과 필요한 모듈만 빌드, standalone ZIP만 업로드.
- ZIP이 없으면 업로드를 실패 처리. Java 11에서 동일 빌드 명령과 checks 프로필 통과.

### 결정
- PR #6 병합 전후 모두 동작하도록 Maven의 -pl umlet-standalone -am 옵션 사용.

### 남은 일
- GitHub Actions 실행 결과 확인과 팀 리뷰 후 main 병합.

## 2026-10-14 파서 JSON 연결용 Gson 추가

- 브랜치: `chore/app/parser-gson` / 작성: Codex / 기록: 09:14

### 변경
- `umlet-standalone/pom.xml`: Gson 2.14.0을 컴파일·실행 의존성으로 추가.
- Java 11에서 데스크톱 빌드·테스트·checks 프로필 통과. 배포 ZIP의 Umlet/lib/gson-2.14.0.jar 포함 확인.
- Java 8 대상 컴파일과 Gson 클래스 major 52 확인, 한글 JSON 읽기 실행 통과.

### 결정
- 팀원 PR #5의 요청에 따라 Java 8 호환 Gson 사용. 기존 assembly·manifest 경로로 배포.

### 남은 일
- parser 담당의 모델 JSON 읽기·파서 호출 구현 및 통합 검증.
