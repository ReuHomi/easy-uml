# devlog: repo

형식은 .agents/skills/devlog-writer/SKILL.md를 따른다.

## 2026-09-30 팀 규칙, 맥락, 기록 파일 추가

- 브랜치: `chore/repo/bootstrap` / 작성: ReuHomi / 기록: 17:34

### 변경
- `AGENTS.md`, `CLAUDE.md`: 팀 규칙과 맥락 추가. CLAUDE.md는 `@AGENTS.md` 한 줄
- `.claude/skills/devlog-writer/SKILL.md`: 기록 스킬 추가
- `docs/ARCHITECTURE.md`, `docs/contracts/README.md`: 설계 기준 문서와 약속 목록 추가
- `docs/devlog/`: 영역별 6개 파일 추가
- `.github/pull_request_template.md`: PR 템플릿 추가

### 결정
- UMLet 원본 파일은 수정하지 않음. 문서와 설정 파일만 추가

<<<<<<< HEAD
## 2026-09-30 코드 작성 규칙(LCC) 추가

- 브랜치: `docs/repo/lcc-rules` / 작성: ReuHomi / 기록: 17:57

### 변경
- `AGENTS.md`: 5절 코드 작성 규칙(LCC) 추가. 헤더 필수 범위, 계약·효과·검증·약속 연결 규칙, 헤더 형식
- (17:58 추가) `AGENTS.md`: 5절 끝에 "하지 않는다" 3개 항목 추가
=======
## 2026-09-30 에이전트 스킬 위치 이동

- 브랜치: `chore/repo/agent-skills` / 작성: ReuHomi / 기록: 17:48

### 변경
- `.claude/skills/devlog-writer/SKILL.md` → `.agents/skills/devlog-writer/SKILL.md`: 이동, 내용 변경 없음
- `docs/devlog/*.md`: 형식 참조 경로를 새 위치로 수정
- `AGENTS.md`: 스킬 위치 한 줄 추가

### 결정
- `.claude/` 대신 `.agents/skills/` 사용. Claude 외 에이전트(Codex 등)도 인식하는 경로
>>>>>>> origin/main
