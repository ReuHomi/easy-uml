# devlog: parser

형식은 .agents/skills/devlog-writer/SKILL.md를 따른다.

## 2026-10-05 Mermaid 문법 위치 출력 수정과 공식 비교 검증

- 브랜치: `feat/parser/grammar-position` / 작성: ReuHomi / 기록: 18:24

### 변경
- `mermaid-bridge/package.json`, `package-lock.json`: mermaid 12.0.0, jsdom 30.1.1, jison 0.4.18(dev) 고정
- `mermaid-bridge/grammar/`: mermaid@12.0.0 원본 문법 2개, `yy.loc` 호출 추가본, 차이 파일. class 16줄, sequence 7줄 수정
- `mermaid-bridge/scripts/`: 수정본을 `dist/*.cjs`로 컴파일(Mermaid 빌드와 같은 옵션), 원본 + 차이 파일 = 수정본 바이트 비교
- `mermaid-bridge/test/`: 공식 문서 예제 비교(class 38/38, sequence 38/38), 날것 위치 골든, loc 없음 테스트
- `mermaid-bridge/README.md`, `grammar/README.md`: 목적, 명령, 버전 고정 이유

### 결정
- 문법 규칙은 그대로 두고 동작 코드에 `yy.loc` 호출만 추가. 공식 DB를 고치지 않고 재사용하기 위함

### 문제
- 실행 환경 Node 22.22.0 → engines 조건 미달 → nvm으로 22.22.2 설치

### 남은 일
- 위치 보존 전처리, DB 연결, 위치 정리, 모델 JSON 변환
- npm audit high 9건 보류. 배포 묶음(PR 5) 전에 재점검
