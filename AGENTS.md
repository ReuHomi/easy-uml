# AGENTS.md — easy-uml

이 저장소에서 일하는 모든 AI 에이전트와 사람이 따르는 규칙이다. 짧게 유지한다. 규칙 변경은 전원 합의 후 별도 PR로 한다.

## 1. 맥락

- 과제: 2026-2 소프트웨어공학 3팀. 고객은 최동빈 교수. 논문에 넣을 UML 다이어그램 도구.
- 목표: Mermaid 문법으로 코드를 쓰면 UMLet 요소로 그려지고, 캔버스에서 손으로 다듬은 결과가 코드로 되돌아가는 쌍방향 편집기.
- 범위: 클래스·시퀀스 다이어그램. 출력은 PNG·JPG. 오프라인 동작. 최우선 기능은 노드를 옮기면 연결선이 붙어서 따라오는 것.
- 기반: UMLet(GPL-3.0) 전체 이력을 가져온 저장소. 원본 코드는 `com.baselet` 패키지(Java, Maven).
- 우리 코드: Java는 `com.easyuml.<영역>` 패키지, Mermaid 연결부는 `mermaid-bridge/`(Node).
- 문서: 설계 기준은 `docs/ARCHITECTURE.md`, 영역 간 약속은 `docs/contracts/`, 개발 기록은 `docs/devlog/<영역>.md`. 에이전트 스킬은 `.agents/skills/`에 둔다.

## 2. 영역과 수정 가능한 경로

| 영역 키 | 역할 | 수정 가능한 경로 |
| --- | --- | --- |
| `parser` | ① 파서·연결 | `mermaid-bridge/**`, `**/com/easyuml/parser/**` |
| `class` | ② 클래스 변환·배치 | `**/com/easyuml/classdiagram/**` |
| `sequence` | ③ 시퀀스 변환·배치 | `**/com/easyuml/sequence/**` |
| `sync` | ④ 역방향·동기화 | `**/com/easyuml/sync/**` |
| `app` | ⑤ 기반·화면·저장 | `**/com/easyuml/app/**`, 모든 `pom.xml`, `umlet-standalone/**`, `**/com/baselet/gui/**`, `**/com/baselet/diagram/io/**`, `.github/workflows/**` |

모든 영역은 추가로 `docs/<영역>/**`, `docs/devlog/<영역>.md`, `docs/ARCHITECTURE.md`의 자기 영역 절을 수정할 수 있다.

승인이 더 필요한 파일:
- `docs/contracts/**`: 그 약속을 쓰는 영역 담당 전원 승인.
- `umlet-elements/**`(UMLet 핵심): 담당 2명 이상 승인.
- 위 표에 없는 `com.baselet` 코드: 해당 기능을 요청한 영역과 `app` 담당 승인.
- `AGENTS.md`, `CLAUDE.md`, `.claude/**`: 전원 합의.

## 3. 스코프 규칙 (에이전트 필수)

1. 작업 시작 전에 `git branch --show-current`로 브랜치를 확인하고, 브랜치 이름의 영역 키로 자기 영역을 정한다. 브랜치가 `main`이거나 형식이 맞지 않으면 파일을 수정하지 말고 사람에게 묻는다.
2. 자기 영역 경로만 수정한다. 다른 영역 파일은 읽기만 한다.
3. 영역 밖 수정이 필요하면 고치지 말고 멈춘다. 필요한 변경과 이유를 PR 설명의 "영역 밖 요청" 절이나 이슈로 남긴다.
4. 한 PR은 한 기능, 한 영역만 다룬다. 관계없는 리팩터링과 포맷 변경을 섞지 않는다.
5. 공유 약속(`docs/contracts/**`) 변경은 별도 PR로 분리한다.
6. 의존성 추가는 PR 설명에 이유를 적는다.

## 4. 브랜치와 PR

- `main`에 직접 커밋·푸시하지 않는다.
- 브랜치 이름: `<종류>/<영역 키>/<짧은-설명>`. 종류는 `feat`, `fix`, `refactor`, `test`, `docs`, `chore`.
  - 예: `feat/parser/relation-position`, `fix/class/edge-anchor`, `docs/sync/layout-comment`
  - 저장소 전체 설정 작업만 영역 키 `repo`를 쓴다(예: `chore/repo/bootstrap`).
- 커밋 메시지: `<영역 키>: <무엇을>` (예: `parser: 관계에 위치 정보 추가`)
- PR 제목: `[영역 키] 요약`. 1명 이상 리뷰 승인 후 squash merge.
- 빌드가 깨진 상태로 PR을 올리지 않는다.
- PR을 올리기 전에 `devlog-writer` 스킬로 기록을 갱신하고 같은 PR에 포함한다.

## 5. 코드 작성 규칙 (LCC)

목표: 함수 하나가 맞는지를 그 함수만 보고 판단할 수 있게 한다.

적용 범위: `com.easyuml.**`, `mermaid-bridge/**`의 새 코드. UMLet 원본(`com.baselet`)은 우리가 고친 함수만.
- 헤더 필수: 다른 영역이 부르는 공개 함수, 좌표·크기·위치 계산, 코드↔모델 변환(파싱, 직렬화, 되쓰기), 코드와 요소의 ID 짝짓기.
- 그 밖의 함수: 헤더 생략. 이름과 타입으로 뜻이 드러나면 쓰지 않는다.

1. 국소성: 새 로직은 필요한 값을 인자로 받고 결과를 반환한다. 다이어그램·캔버스 같은 공유 상태 변경은 호출부 한 곳에 모은다.
2. 계약: `Requires`·`Ensures`를 논리식으로 쓴다. 좌표와 위치는 기준을 반드시 적는다.
   - 좌표: 절대인지 요소 기준 상대인지, 확대 전후 중 어느 쪽 px인지
   - 소스 위치: 줄·칸이 0부터인지 1부터인지, 끝 위치 포함 여부
3. 효과: 읽는 외부 상태, 바꾸는 상태, 호출 순서 조건을 `Effects`에 쓴다. 없으면 `없음`.
4. 검증: 헤더 필수 함수는 `Ensures`를 테스트로 같이 만든다(Java는 JUnit, Node는 `node:test`). Java `assert`는 기본으로 꺼져 있으므로 테스트를 대신하지 못한다. 코드↔모델 변환은 되돌림 성질(`parse(print(m))`가 `m`과 같음)을 테스트한다.
5. 약속 연결: `docs/contracts/`의 약속을 구현하는 함수는 `Contract: docs/contracts/<파일>` 줄을 단다. 헤더와 약속 문서가 다르면 약속 문서가 기준이다.

헤더 형식 (Java는 Javadoc, JS는 JSDoc 안에 쓴다)

```
/**
 * Purpose:  코드만 봐서는 안 보이는 의도 (없으면 생략)
 * Requires: 1 <= loc.firstLine <= loc.lastLine && 0 <= loc.firstCol   (줄 1부터, 칸 0부터)
 * Ensures:  result == src에서 loc 구간(끝 미포함)의 원문
 * Effects:  없음
 * Contract: docs/contracts/model-json.md
 */
```

하지 않는다
- 코드가 이미 보여 주는 동작을 주석으로 반복하기
- 전체 설계를 헤더에 쓰기. 설계는 `docs/ARCHITECTURE.md`, 영역 간 약속은 `docs/contracts/`가 맡는다.
- 정의가 분명하지 않은 일반 함수에 수식 쓰기. 그런 함수는 1~3만 지킨다.
