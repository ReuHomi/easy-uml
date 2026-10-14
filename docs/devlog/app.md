# devlog: app

형식은 .agents/skills/devlog-writer/SKILL.md를 따른다.

## 2026-10-14 main 대상 데스크톱 CI 수정

- 브랜치: `chore/app/ci-main` / 작성: Codex / 기록: 09:11

### 변경
- `.github/workflows/maven.yml`: push·PR 대상을 main으로 수정, standalone과 필요한 모듈만 빌드, standalone ZIP만 업로드.
- ZIP이 없으면 업로드를 실패 처리. Java 11에서 동일 빌드 명령과 checks 프로필 통과.

### 결정
- PR #6 병합 전후 모두 동작하도록 Maven의 -pl umlet-standalone -am 옵션 사용.

### 남은 일
- GitHub Actions 실행 결과 확인과 팀 리뷰 후 main 병합.
