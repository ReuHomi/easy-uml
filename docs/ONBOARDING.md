# 새로 온 사람을 위한 안내 (인수인계)

이 문서 하나를 읽으면 빌드하고, 자기 영역의 다음 일을 찾을 수 있게 쓴다. 자세한 규칙은 `AGENTS.md`, 구조는 `docs/ARCHITECTURE.md`가 기준이다. 이 문서와 다르면 그 두 문서가 맞다.

- 고치는 사람: 병합 담당(ReuHomi). 영역 상태나 담당이 크게 바뀌면 고친다.
- 마지막 갱신: 2026-11-19 (조원 교체 반영)

## 1. 우리가 만드는 것

논문에 넣을 UML 그림을 만드는 데스크톱 도구다. 고객은 최동빈 교수님이다.

- 왼쪽 코드창에 **Mermaid 문법**으로 글을 쓰면, 오른쪽 **UMLet 캔버스**에 그림이 그려진다.
- 캔버스에서 상자를 손으로 옮기면, 그 결과가 **코드로 돌아간다**(쌍방향).
- 가장 중요한 기능: **상자를 옮기면 연결선이 붙어서 따라온다.**
- 범위: 클래스 다이어그램, 시퀀스 다이어그램. 내보내기는 PNG·JPG. 인터넷 없이 동작.

## 2. 전체 흐름과 영역

```mermaid
flowchart LR
  A[코드창<br>app] -->|글| B[파서<br>parser]
  B -->|모델| C[클래스 변환·배치<br>class]
  B -->|모델| D[시퀀스 변환·배치<br>sequence]
  C -->|요소 명세| E[캔버스<br>app]
  D -->|요소 명세| E
  E -->|편집| F[되쓰기<br>sync]
  F -->|글 수정| A
```

| 영역 키 | 하는 일 | 코드 위치 | 설계·약속 문서 |
| --- | --- | --- | --- |
| `parser` | Mermaid 글을 해석해 "모델"(클래스·관계·메시지 + 원문 위치)로 바꾼다 | `mermaid-bridge/`(Node), `com.easyuml.parser`(Java) | `docs/contracts/model-json.md`, `docs/parser/` |
| `class` | 클래스 모델을 UMLet 상자·연결선 명세로 바꾸고 배치한다 | `com.easyuml.classdiagram` | `docs/class/design.md` |
| `sequence` | 시퀀스 모델을 참여자·메시지 명세로 바꾸고 배치한다 | `com.easyuml.sequence` | `docs/sequence/design.md` |
| `sync` | 캔버스 편집을 코드에 되쓴다. 배치 정보는 `%% @layout` 주석에 둔다 | `com.easyuml.sync` | `docs/contracts/layout-comment.md`, `docs/contracts/id-rule.md` |
| `app` | 화면(코드창+캔버스), 저장, 내보내기, 빌드, CI | `com.easyuml.app`, `pom.xml`, `.github/workflows/` | `docs/ARCHITECTURE.md`의 app 절 |

- Java 코드는 모두 `umlet-standalone/src/main/java/com/easyuml/<영역>/`(class 영역은 `classdiagram`)에 있다.
- UMLet 원본 코드는 `com.baselet` 패키지다. 되도록 고치지 않는다.
- 영역 사이에 주고받는 형식은 `docs/contracts/`의 **약속 문서**가 정한다. 예시는 `docs/contracts/examples/`에 있다.

## 3. 처음 할 일 (30분)

1. 준비물
   - **JDK 11** (JDK 21은 안 된다. 검사 도구 SpotBugs 4.3.0이 실패한다)
   - Maven 3.9 이상
   - **Node v22.22.2 이상의 v22.x, 또는 v24.15.0 이상** (진짜 파서를 쓸 때 필요)
2. 빌드와 테스트 (CI와 같은 명령)
   ```
   mvn -B -pl umlet-standalone -am clean install -P checks
   ```
3. 파서 준비 (한 번만)
   ```
   cd mermaid-bridge
   npm ci
   npm run build:grammar
   npm test
   ```
4. 읽을 것 (이 순서로)
   - `AGENTS.md` (규칙. 10분)
   - `docs/ARCHITECTURE.md`의 자기 영역 절과 `- 현황:` 줄
   - 자기 영역의 설계 문서와 약속 문서
   - `docs/devlog/<영역>/`의 최근 기록 2~3개 (앞사람이 무엇을 했고 무엇이 남았는지)

## 4. 일하는 방법 (규칙 요약)

| 규칙 | 내용 |
| --- | --- |
| 브랜치 | `<종류>/<영역 키>/<설명>`. 예: `feat/class/apply-canvas`. `main`에 직접 올리지 않는다 |
| 고칠 수 있는 곳 | 자기 영역 경로. 다른 영역은 20줄 이하의 작은 수정만 가능하고, 그 영역 담당을 리뷰어로 지정한다 |
| PR | 제목 `[영역 키] 요약`. 빌드가 통과해야 한다. 1명 이상 승인 후 squash 병합 |
| 리뷰가 없을 때 | 리뷰 요청 후 24시간이 지나면 병합 담당이 병합할 수 있다(약속 문서와 UMLet 핵심 코드는 제외) |
| 기록 | PR마다 `docs/devlog/<영역>/<날짜>-<설명>.md` 파일 하나. 50줄 이하의 작은 PR은 생략 가능 |
| 약속 문서 | 뜻을 바꾸는 변경은 별도 PR, 쓰는 영역 전원 승인. 추가만 하는 변경은 1명 승인 |
| 코드 주석 | 다른 영역이 부르는 함수와 좌표·위치 계산에는 계약 헤더(`Requires`, `Ensures`, `Effects`)를 단다. `AGENTS.md` 5절 |
| AI 에이전트 | Claude Code 등을 써도 된다. 에이전트도 `AGENTS.md`를 따른다. 기록은 `.agents/skills/devlog-writer` 스킬로 쓴다 |

자주 틀리는 것:

- **좌표가 두 종류다.** "원문 위치"(코드 글의 몇째 줄 몇째 칸)와 "캔버스 좌표"(픽셀)는 다르다. 원문 위치는 줄이 1부터, 칸이 0부터다. 캔버스 좌표는 확대 100% 기준 픽셀이다.
- 줄바꿈은 `\n`만 쓴다. `\r\n`이 들어가면 파서가 오류를 낸다.
- 모델 객체(`ClassModel` 등)는 바꿀 수 없다. 목록을 고치려 하면 예외가 난다.

## 5. 파서를 쓰는 방법 (다른 영역)

```java
MermaidParser parser = FakeMermaidParser.fromRepository();   // 약속 예시와 같은 글만 해석 (Node 필요 없음)
MermaidParser parser = NodeMermaidParser.fromRepository();   // 아무 글이나 해석 (Node 필요)
ParseResult result = parser.parse(text);
if (result.isOk()) { ClassModel model = result.getClassModel(); }   // 또는 getSequenceModel()
else { result.getErrors(); }                                        // 문법 오류는 예외가 아니라 결과로 온다
```

- 타입은 항상 `MermaidParser`로 받는다.
- 테스트에서 모델을 손으로 만들 때는 각 모델 클래스의 생성자를 쓴다.
- 원문에서 글을 꺼낼 때는 `SourceRange.textOf(원문)`을 쓴다.
- 코드창에서 부를 때는 `ParseService`를 쓴다(`docs/contracts/parser-invocation.md`).

## 6. 담당과 지금 할 일 (2026-11-19)

11/19 회의에서 남은 일을 세 덩어리(A·B·C)로 나눠 다시 맡았다.

| 사람 | 맡은 일 | 지금 할 일 |
| --- | --- | --- |
| 박종훈 (ReuHomi) | parser, 병합 담당, sequence·sync 뒷정리, 발표 자료 | 작은 수정 PR, 오류 문구, Windows 설치판, 발표 |
| 조성민 (seongminj72-commits) | class, **B 이동 → 코드** | 캔버스에서 상자를 옮기면 코드에 `%% @layout` 줄 쓰기 |
| 최정빈 (jbini3810-byte) | app, **A 캔버스에 넣기** | 코드 → 캔버스 연결(#33) 마무리와 후속 수정 |
| 김은솔 | **C 저장·불러오기** | 코드 글을 `.mmd` 파일로 저장·열기. 위치는 주석에 들어 있다 |
| 김성태 | 테스트 | 일반·예외 상황 시나리오, A 사용성 테스트 |

| 영역 | 된 것 | 남은 것 |
| --- | --- | --- |
| parser | Mermaid 해석(클래스·시퀀스), 코드 위치, Java 연결, `ParseService`, 통합 테스트 | 오류 문구 한국어, Windows 설치판 |
| class | 상자·선 명세(글, 색, 크기, 배치, 선 경로, 위치 유지) | 화면에서 모양 확인 |
| sequence | 참여자·메시지 명세, 위치 유지 | 활성 막대·블록·note(발표 범위 밖) |
| sync | 배치 주석 읽기·쓰기(`LayoutComments`) | B: 상자 이동 감지와 코드 되쓰기 |
| app | 화면, 빌드, CI, 코드 → 캔버스(A) | C 저장·불러오기, PNG·JPG, 설치판 |

새로 온 사람이 먼저 읽을 것:
- 김은솔(C): `docs/contracts/layout-comment.md`(위치가 코드에 어떻게 적히는지), `docs/contracts/parser-invocation.md` 1절, `com.easyuml.app.CodeEditorPanel`(탭마다 코드 글을 들고 있다)
- 김성태(테스트): `docs/parser/integration-tests.md`(요구사항과 테스트 대응표), `docs/contracts/examples/`(예시 코드 11개), 요구사항 R1~R20

최신 상태는 `docs/ARCHITECTURE.md`의 `- 현황:` 줄을 본다.

## 7. 떠나는 사람이 할 일

- 진행 중인 브랜치를 PR로 올린다. 끝내지 못했으면 PR 설명 맨 위에 "미완성"과 남은 일을 적는다.
- 마지막 기록 파일의 "남은 일"에 다음 사람이 바로 할 일을 3개 이내로 적는다.
- 머릿속에만 있는 결정(왜 이렇게 했는지)을 설계 문서에 한 줄씩 옮긴다.

## 8. 묻는 곳

- 규칙, 병합, 저장소: 병합 담당(ReuHomi)
- 약속 문서의 뜻: 그 문서 맨 위 "정하는 영역"의 담당
- 그 밖: PR에 댓글로 묻는다. 답이 문서에 남는다. 급하면 팀 톡방.
