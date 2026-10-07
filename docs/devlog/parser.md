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

## 2026-10-07 모델 JSON 약속 초안과 예시

- 브랜치: `docs/parser/model-json-contract` / 작성: MeatYogurtSoup / 기록: 07:13

### 변경
- `docs/contracts/model-json.md`: 모델 JSON 약속 초안(schema 1). 입력 조건, 원문 위치, 클래스·시퀀스 형식, 주석, 미지원 기능, ID 원칙, 오류 형식
- `docs/contracts/examples/`: 예시 9쌍(`.mmd` 원문, `.json` 기대 결과). 클래스 5, 시퀀스 2, 오류 2
- `docs/contracts/examples/.gitattributes`: 예시 파일 LF 고정. offset이 `\n` 기준이기 때문

### 결정
- 원문 위치는 줄 1부터, 칸 0부터, 끝 미포함, UTF-16 글자 순번. 캔버스 좌표와 이름으로 구분(PR #4 리뷰 반영)
- 파서는 영구 ID를 만들지 않음. 위치는 해석 1회 동안만 유효

### 문제
- 예시 05(namespace 안 클래스) 문장 위치는 문법 수정 PR에 의존 → 이 PR은 리뷰 반영 PR 다음에 병합

### 남은 일
- class, sequence, sync 담당 승인
- 진짜 브리지 구현(다음 parser PR). 예시 9쌍을 테스트 정답으로 사용, 위치 자동 검사 포함
