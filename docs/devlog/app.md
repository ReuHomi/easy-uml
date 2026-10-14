# devlog: app

형식은 .agents/skills/devlog-writer/SKILL.md를 따른다.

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
