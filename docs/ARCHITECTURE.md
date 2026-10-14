# easy-uml 아키텍처

> 최초 작성: 2026-09-30 / 최종 갱신: 2026-10-14

## 1. 개요

Mermaid 문법 코드 ↔ UMLet 캔버스 쌍방향 UML 편집기. 규칙과 맥락은 `AGENTS.md` 참고.

## 2. 전체 흐름

```
코드창(app) → parser → 모델 JSON(+위치) → class / sequence → UMLet 요소 → 캔버스(app)
캔버스 편집 → sync → 코드창(주석·코드 갱신)
```

## 3. 영역별 구조

### parser
- 위치: `mermaid-bridge/` (Node, ESM). 사용법은 `mermaid-bridge/README.md`
- `grammar/upstream/`: Mermaid 12.0.0 원본 문법(classDiagram, sequenceDiagram.jison). 수정 금지
- `grammar/patched/`, `grammar/patches/`: 동작 코드에 `yy.loc && yy.loc(...)`만 더한 수정본과 차이 파일
- `scripts/build-grammar.mjs`: 수정본을 `dist/classParser.cjs`, `dist/sequenceParser.cjs`로 컴파일. `dist/`는 커밋 안 함
- `scripts/check-patch.mjs`: 원본 + 차이 파일 = 수정본 확인
# easy-uml 아키텍처

> 최초 작성: 2026-09-30 / 최종 갱신: 2026-10-14

## 1. 개요

Mermaid 문법 코드 ↔ UMLet 캔버스 쌍방향 UML 편집기. 규칙과 맥락은 `AGENTS.md` 참고.

## 2. 전체 흐름

```
코드창(app) → parser → 모델 JSON(+위치) → class / sequence → UMLet 요소 → 캔버스(app)
캔버스 편집 → sync → 코드창(주석·코드 갱신)
```

## 3. 영역별 구조

### parser
- 위치: `mermaid-bridge/` (Node, ESM). 사용법은 `mermaid-bridge/README.md`
- `grammar/upstream/`: Mermaid 12.0.0 원본 문법(classDiagram, sequenceDiagram.jison). 수정 금지
- `grammar/patched/`, `grammar/patches/`: 동작 코드에 `yy.loc && yy.loc(...)`만 더한 수정본과 차이 파일
- `scripts/build-grammar.mjs`: 수정본을 `dist/classParser.cjs`, `dist/sequenceParser.cjs`로 컴파일. `dist/`는 커밋 안 함
- `scripts/check-patch.mjs`: 원본 + 차이 파일 = 수정본 확인
- 외부 연결: 공식 ClassDB·SequenceDB(npm mermaid 12.0.0)를 파서의 `yy`로 사용. 날것 위치는 줄 1부터, 칸 0부터

### class
미작성

### sequence
미작성

### sync
미작성

### app
`umlet-standalone`의 `StandaloneGUIBuilder`가 `CodeEditorPanel`과 기존 UMLet 캔버스·팔레트를 좌우로 배치한다. `CodeEditorPanel`은 Mermaid 텍스트 입력을 화면 메모리에 보관한다. 파서 호출, 다이어그램 반영, 코드 저장은 아직 연결하지 않았다.

루트 `pom.xml`은 `umlet-elements`, `umlet-res`, `umlet-swing`, `umlet-standalone`만 빌드한다. `MainStandalone`은 설정을 읽은 뒤 GUI 테마가 비어 있으면 초기화한다. 웹·VS Code·Eclipse 소스 디렉터리는 아직 보존한다.

`.github/workflows/maven.yml`은 main의 push와 PR에서 Java 11로 데스크톱 모듈을 빌드·검사한다. `-pl umlet-standalone -am`으로 필요한 모듈을 선택하며, standalone ZIP만 업로드하고 파일이 없으면 실패 처리한다.

## 4. 약속 목록

| 약속 | 파일 | 정하는 영역 | 쓰는 영역 | 상태 |
| --- | --- | --- | --- | --- |
| 모델 JSON 형식 | `docs/contracts/model-json.md` | parser | class, sequence, sync | 미구현 |
| 요소 짝짓기(ID) 규칙 | `docs/contracts/id-rule.md` | class, sync | class, sequence, sync | 미구현 |
| 배치 정보 주석 형식 | `docs/contracts/layout-comment.md` | sync | class, sequence, app | 미구현 |
| 파서 호출 시점·오류 표시 | `docs/contracts/parser-invocation.md` | app, parser | parser, app | 미구현 |

## 5. 의존성

| 이름 | 버전 | 쓰는 영역 | 이유 |
| --- | --- | --- | --- |
| UMLet (upstream) | master, 가져온 시점의 마지막 커밋 | 전체 | 기반 코드 |
| mermaid (npm) | 12.0.0 | parser | 공식 ClassDB·SequenceDB 재사용. 수정본 문법과 짝이라 고정 |
| jsdom (npm) | 30.1.1 | parser | 공식 클래스 해석 코드의 브라우저 기능을 Node에서 흉내 |
| jison (npm, dev) | 0.4.18 | parser | 수정본 문법 컴파일. Mermaid 빌드와 같은 버전 |

## 6. 현황

| 기능 | 영역 | 상태 | 비고 |
| --- | --- | --- | --- |
| UMLet 원본 가져오기 | repo | 완료 | 파일 수정 없음 |
| 웹·VS Code·Eclipse 모듈 제거 | app | 구현 중 | Maven reactor에서 제외, 소스 디렉터리 보존 |
| 코드창 + 캔버스 화면 | app | 구현 완료 | Java 11 패키징·구성 테스트 통과; 화면 배치 수동 검수 남음 |
| Mermaid 클래스 문법 위치 출력 | parser | 구현 중 | 문법 수정·공식 비교 38/38. 전처리·모델 JSON 남음 |
| Mermaid 시퀀스 문법 위치 출력 | parser | 구현 중 | 문법 수정·공식 비교 38/38. 전처리·모델 JSON 남음 |
| 모델 → 클래스 상자·연결선 | class | 미구현 | |
| 모델 → 시퀀스 요소 | sequence | 미구현 | 표현 방식 미정 |
| 캔버스 편집 → 코드 반영 | sync | 미구현 | 구조 편집 범위 미정 |
| 저장·불러오기 | app | 미구현 | 저장 형식 미정 |
| PNG·JPG 내보내기 | app | 미구현 | UMLet 기능 재사용 |

| PNG·JPG 내보내기 | app | 미구현 | UMLet 기능 재사용 |
