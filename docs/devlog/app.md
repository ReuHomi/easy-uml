# devlog: app

형식은 .agents/skills/devlog-writer/SKILL.md를 따른다.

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
