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

## 2026-10-07 PR #4 리뷰 반영: namespace 클래스 위치, check:patch 결과 구분

- 브랜치: `fix/parser/review-followups` / 작성: ReuHomi / 기록: 06:58

### 변경
- `mermaid-bridge/grammar/patches/classDiagram.diff`, `grammar/patched/classDiagram.jison`: `classStatements` 세 갈래에 `yy.loc('class',$1,@1)` 추가. 16줄 → 19줄
- `mermaid-bridge/grammar/README.md`: 수정 줄 수 19줄, namespace 규칙 한 줄 추가
- `mermaid-bridge/scripts/check-patch.mjs`: `NAMES`, `checkGrammar` 내보냄. 결과 OK / MISMATCH(첫 다른 줄) / ERROR(원인), 종료 코드 0/1/2
- `mermaid-bridge/test/check-patch.test.mjs`: OK, MISMATCH, 파일 없음, git apply 실패 4건
- `mermaid-bridge/test/loc.test.mjs`: namespace 골든 테스트 추가. 전체 11/11 통과, 공식 비교 38/38·38/38 유지

### 결정
- namespace 위치는 `classStatements` 규칙에서 보냄. 문법 규칙은 그대로 두고 동작 코드만 추가
- check:patch 비교를 바이트에서 줄 단위로 변경. 처음 다른 줄을 보여 주기 위함

### 남은 일
- 위치 기준 명시 요청(@jbini3810-byte)은 모델 JSON 약속 PR에서 반영
- `npm ci` 기준 npm audit 10건(low 1, high 9). 배포 묶음(PR 5) 전에 재점검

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

## 2026-11-11 모델 JSON 약속 보강: lollipop 인터페이스 이름

- 브랜치: `docs/parser/lollipop-name` / 작성: ReuHomi / 기록: 00:28

### 변경
- `docs/contracts/model-json.md`: 4절 `from`·`to`는 lollipop 인터페이스 쪽도 원래 이름으로 넘김. 그 이름은 `classes`에 넣지 않음. 9절 `interface0` 한계 항목 삭제. 10절 예시 표에 10번 추가
- `docs/contracts/examples/10-class-lollipop.mmd`, `.json`: lollipop 양방향 두 줄 예시 추가. 시험용 브리지로 생성
- `docs/contracts/examples/06-seq-basic.mmd`, `.json`: 배치 주석을 `%% @layout gap 40`에서 `%% @layout A 120 20`으로 변경(layout-comment 약속 형식). JSON은 주석 원문과 뒤 글자 offset만 바뀜

### 결정
- schema 1 유지. `from`·`to`의 뜻("코드에 적힌 왼쪽·오른쪽 이름")을 지키도록 고친 것이라 판 번호를 올리지 않음
- 시험용 브리지가 기존 예시 01~05, 07~09를 해시값까지 같게 다시 만듦

### 남은 일
- class 담당: 인터페이스 쪽에 상자가 없으므로 lollipop 원을 붙여 그릴 위치를 설계에 반영
- `docs/contracts/**` 변경이므로 쓰는 영역(class, sequence, sync) 담당 전원 승인 필요
- layout-comment 약속 PR을 먼저 병합한 뒤 이 PR을 병합
- 브리지 본체가 이 규칙대로 구현. 예시 10개를 테스트 정답으로 사용

## 2026-11-11 모델 JSON Java 형식과 가짜 파서

- 브랜치: `feat/parser/java-entry` / 작성: ReuHomi / 기록: 00:39

### 변경
- `com/easyuml/parser/model/`: 모델 클래스 16개. 필드 이름 = 약속 JSON 칸 이름, 전체 필드 생성자, 읽기 전용 목록 getter
- `com/easyuml/parser/ModelJson.java`, `ModelJsonException.java`: Gson으로 JSON → `ParseResult`. schema 1 아님·형식 오류는 `ModelJsonException`
- `com/easyuml/parser/MermaidParser.java`: 파서 입구 인터페이스
- `com/easyuml/parser/ExampleFiles.java`, `FakeMermaidParser.java`: 예시 10쌍 로드, `.mmd`와 같은 글이면 그 `.json` 결과 반환
- 테스트 3개 클래스, 19건 통과(예시 10 lollipop 포함). 예시 전체 range의 offset = 줄 시작 + col 검사 포함

### 결정
- JSON 처리는 `ModelJson` 한 곳에만 둠. 다른 영역은 Gson 없이 모델 객체만 사용
- 목록 칸 equals는 getter로 비교. JSON에 칸이 없을 때(null)와 빈 목록을 같게 취급

### 문제
- main의 #14(예시 10 추가)와 두 기록 문서 충돌 → main 위로 rebase, #14 기록 뒤에 이 기록 배치
- JDK 21에서 SpotBugs 4.3.0 실패(class file major version 65) → JDK 21 미지원 → Temurin 11.0.33으로 빌드(CI와 같음)

### 남은 일
- 진짜 파서(브리지 본체)와 Java 호출 연결. `FakeMermaidParser.fromRepository()` 한 줄 교체

## 2026-11-11 브리지 본체: Mermaid 글 → 모델 JSON

- 브랜치: `feat/parser/bridge-core` / 작성: ReuHomi / 기록: 02:14

### 변경
- `mermaid-bridge/src/prep.mjs`: 위치 보존 전처리. 공식 전처리와 달리 글자 수·줄 수를 바꾸지 않음
- `mermaid-bridge/src/range.mjs`, `comments.mjs`: Jison 위치 → 약속 1절 range, `%%` 주석 줄 원문 추출
- `mermaid-bridge/src/db.mjs`: 공식 mermaid 12.0.0과 `dist/` 수정본 파서 준비, 빈 공식 DB 생성
- `mermaid-bridge/src/class.mjs`, `sequence.mjs`: 공식 DB + 위치 → 모델 JSON. lollipop 인터페이스 이름 규칙 포함
- `mermaid-bridge/src/parse.mjs`, `server.mjs`, `main.mjs`: 입구 `parse(text)`, 한 줄 JSON 요청·응답 보조 프로그램
- `docs/parser/bridge-protocol.md`: Java와 주고받는 형식(parser 내부 문서)
- `mermaid-bridge/test/bridge-*.test.mjs` 5개: 예시 10쌍 일치, 공식 예제 76개(class 38, sequence 38) 호환, 위치 규칙, 입출력, 클래스 50개 1초 안. 전체 45/45 통과(기존 11 + 신규 34), `check:patch` OK

### 결정
- 문법 오류는 `error` 응답이 아니라 `op: "parse"`, `result.ok == false`. 요청 형식 오류와 구분하기 위함

### 남은 일
- Java `NodeMermaidParser` 연결(다음 PR)
- app 요청: CI에 `mermaid-bridge`의 `npm ci && npm test` 추가. 현재 CI는 Maven만 실행
- `npm ci` 기준 npm audit 12건(low 1, high 10, critical 1). 배포 묶음 전에 재점검
