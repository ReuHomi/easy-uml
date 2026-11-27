# easy-uml 아키텍처

> 최초 작성: 2026-09-30. 갱신 이력은 이 파일의 커밋 기록으로 확인한다.

## 1. 개요

Mermaid 문법 코드 ↔ UMLet 캔버스 쌍방향 UML 편집기. 규칙과 맥락은 `AGENTS.md` 참고. 처음 온 사람은 `docs/ONBOARDING.md`부터 읽는다.

- 현황: UMLet 원본 가져오기 — 완료. 파일 수정 없음

## 2. 전체 흐름

```
코드창(app) → parser → 모델 JSON(+위치) → class / sequence → UMLet 요소 → 캔버스(app)
캔버스 편집 → sync → 코드창(주석·코드 갱신)
```

## 3. 영역별 구조

### parser
- 위치: `mermaid-bridge/` (Node, ESM). 사용법은 `mermaid-bridge/README.md`
- `grammar/upstream/`: Mermaid 12.0.0 원본 문법(classDiagram, sequenceDiagram.jison). 수정 금지
- `grammar/patched/`, `grammar/patches/`: 동작 코드에 `yy.loc && yy.loc(...)`만 더한 수정본과 차이 파일. namespace 안 클래스도 `class` 위치를 보냄
- `scripts/build-grammar.mjs`: 수정본을 `dist/classParser.cjs`, `dist/sequenceParser.cjs`로 컴파일. `dist/`는 커밋 안 함
- `scripts/check-patch.mjs`: 원본 + 차이 파일 = 수정본 확인. 결과 OK / MISMATCH / ERROR, 종료 코드 0/1/2
- `src/prep.mjs`: 위치 보존 전처리. 글자 수·줄 수를 바꾸지 않음
- `src/range.mjs`: Jison 위치 → range(줄 1부터, 칸 0부터, offset UTF-16, 끝 미포함)
- `src/comments.mjs`: `%%` 주석 줄을 원문 그대로 추출
- `src/db.mjs`: 공식 mermaid 12.0.0과 수정본 파서 준비, 빈 공식 DB 생성
- `src/class.mjs`, `src/sequence.mjs`: 공식 DB + 위치 → 모델 JSON
- `src/parse.mjs`: 입구 `parse(text)`. 문법 오류는 `ok: false` 결과
- `test/*.test.mjs`: Node 회귀 테스트. 전처리·DB 식별자·PUA 출력, 위치 범위, 패치 검사(autocrlf=true 자식 프로세스 포함), 공식 예제·프로토콜 검증
- `src/server.mjs`, `src/main.mjs`: 한 줄 JSON 요청·응답 보조 프로그램. 실행 방법과 형식은 `docs/parser/bridge-protocol.md`
- 외부 연결: 공식 ClassDB·SequenceDB(npm mermaid 12.0.0)를 파서의 `yy`로 사용. 날것 위치는 줄 1부터, 칸 0부터
- 출력 형식: `docs/contracts/model-json.md`(초안, schema 1). 정답 예시 11쌍은 `docs/contracts/examples/`. lollipop 관계의 인터페이스 쪽 이름은 원래 이름으로 넘기고 `classes`에는 넣지 않음
- 줄임 표기 `class Dog:::warm`: `styles`에 `kind: "cssClass"`, `styleName`, `:::warm` 부분만 가리키는 `range`·`text`로 넘김. `styles`는 코드 순서
- Java 입구: `umlet-standalone`의 `com.easyuml.parser`. 다른 영역은 파서를 `MermaidParser` 타입으로만 받음
  - `MermaidParser`: Mermaid 글 → `ParseResult` 인터페이스. 문법 오류는 `ok == false` 결과
  - `ModelJson`: 모델 JSON 글 → `ParseResult`(Gson). Java 쪽 JSON 처리는 이 클래스뿐
  - `ModelJsonException`: JSON이 아니거나 형식이 다르거나 schema가 1이 아닐 때
  - `ExampleFiles`: `docs/contracts/examples/` 찾기와 예시 쌍 읽기
  - `FakeMermaidParser`: 진짜 파서의 대역. 예시 `.mmd`와 같은 글에만 그 `.json` 결과
  - `NodeMermaidParser`: 진짜 파서. `node mermaid-bridge/src/main.mjs`를 띄워 한 줄 JSON으로 해석(`docs/parser/bridge-protocol.md`). 첫 `parse` 때 시작, 시간 제한 시작 15초·요청 3초. 시작 실패·시간 초과·종료는 `ok == false` 결과, 다음 `parse` 때 다시 띄움. 다 쓰면 `close()`
  - `NodeMermaidParser` 실행 조건: Node v22.22.2 이상 v23 미만, 또는 v24.15.0 이상, `mermaid-bridge`에서 `npm ci`와 `npm run build:grammar` 1회. 시스템 속성 `easyuml.node`, `easyuml.bridge.dir`로 경로 변경 가능
  - `ParseService`: 코드창용 호출 도우미. 작업 스레드(`easyuml-parse`) 하나에서 해석, 마지막 `submit` 뒤 300ms 조용하면 해석, 가장 최신 글의 결과만 `callbackExecutor`로 `Listener`에 넘김. `warmUp`·`close` 포함. 사용법은 `docs/contracts/parser-invocation.md`
  - `ErrorText`: `ParseError`와 해당 원문에서 코드창 상태 줄에 표시할 한국어 안내를 만듦
  - `BridgeResponse`(패키지 전용): 브리지 응답 한 줄. `ModelJson.helloRequest`·`parseRequest`·`parseResponse`가 요청·응답 글 처리
  - `model/`: 약속 형식의 Java 클래스 16개(`ParseResult`, `ClassModel`, `SequenceModel`, `SourceRange` 등). `SourceRange.textOf(원문)`로 원문 글 추출
  - 통합 테스트: `umlet-standalone/src/test/java/com/easyuml/parser/integration/`(글 → 진짜 파서 → 변환). 확인 항목과 요구사항 대응표는 `docs/parser/integration-tests.md`
- 현황: Mermaid 클래스·시퀀스 해석(Node 브리지) — 구현 완료. 약속 예시 11쌍 일치, 공식 예제 76개 호환
- 현황: 모델 JSON Java 입구(가짜 파서) — 구현 완료
- 현황: Java에서 진짜 파서 호출(`NodeMermaidParser`) — 구현 완료. 예시 11쌍이 가짜 파서와 같은 결과. 다른 영역 연결과 Node 없는 PC용 설치 묶음 남음
- 현황: 통합 테스트 — 구현 완료. 클래스·시퀀스 경로, 배치 주석 왕복, 저장·다시 열기

### class
- 설계 초안: `docs/class/design.md`. 코드는 `umlet-standalone`의 `com.easyuml.classdiagram`
- 패키지 `com.easyuml.classdiagram`. 패널 글 만들기, 상자 크기, 처음 배치, 연결선 경로를 캔버스 접근 없는 함수로 나누고, 결과 `ElementSpec`(UMLet 요소 id, 확대 100% 기준 절대 px bounds, 패널 글, 점 목록)을 적용 단계 한 곳에서 `DiagramHandler`에 넣음
- 연결선은 `from` 상자에서 시작해 `to` 상자에서 끝남. `fromEnd`·`toEnd`를 UMLet `lt` 왼쪽·오른쪽 화살표로 옮김
- 처음 배치는 관계 방향 기준 계층형 배치(무작위 없음). 다시 맞출 때는 이름이 같은 클래스의 위치 유지, 새 클래스는 관계로 이어진 상자의 `direction` 다음 쪽 첫 빈 칸
- lollipop 관계는 인터페이스 쪽 상자 없이 클래스 상자 오른쪽 빈 자리에 UMLet 원(`()`)을 그림. 인터페이스 이름은 원 쪽 끝 글
- 클래스 이름은 굵게. namespace 패키지 상자는 1차 이후
- 외부 연결: 입력은 parser의 모델 Java 형식(`docs/contracts/model-json.md`), 고정 위치는 sync가 `layout-comment.md`에서 읽어 넘김
- `convert(model, fixed, sizes, fonts, previous, measurer)`: 손으로 정한 크기(`%% @size`)와 글자 크기(`%% @font`)를 받는다. 상자 크기 == max(올림10(주석 크기), 필요 크기), 글자 크기는 패널 글 `fontsize=` 줄과 `ScaledTextMeasurer`(14pt 기준 비례)로 잰 필요 크기. `ColorText.toUmletColor`는 CSS 회색 이름(`darkgray` 등)을 UMLet 이름(`dark_gray`)으로 바꾼다
- 현황: 손으로 정한 크기·글자 크기 그리기(#45) — 구현 완료. 단위 테스트 통과, CI 확인 남음
- `RelationRoute`: 손으로 바꾼 연결선 경로(끝점은 상자 변·거리, 꺾임점은 절대 좌표). `convert(..., routes, previous, measurer)`가 관계 index별 경로를 받아 자동 직선 대신 그린다
- 현황: 손으로 바꾼 연결선 경로 그리기(#45 2단계) — 구현 완료. 단위 테스트 통과, CI 확인 남음
- 현황: 모델 → 클래스 상자·연결선 요소 목록 — 구현 완료(공개 함수 `ClassDiagramConverter.convert`: 패널 글, 상자 크기, 계층 배치, 연결선 경로, 고정 위치·이전 위치 유지, 새 클래스를 관계 근처 빈 칸에 두기). 캔버스 반영은 app `DiagramApplier`(#33). 화면에서 모양 확인 남음

### sequence
- 설계: `docs/sequence/design.md`. 코드는 `umlet-standalone`의 `com.easyuml.sequence`
- 공개 함수 `SequenceDiagramConverter.convert(model, fixed, previous, measurer)`: parser의 `SequenceModel` → `SequenceLayout`(class와 같은 `ElementSpec` 목록 + 건너뛴 문장). 캔버스 접근 없음
- 참여자는 머리 상자와 몸통 `UMLGeneric` 두 개(key `participant:<name>`, `lifeline:<name>`), 메시지는 `Relation`(key `message:<문장 위치>`). 메시지는 몸통의 왼쪽·오른쪽 변에서 시작해 끝나며, 몸통을 옮기면 따라옴(UMLet `Stickables`로 테스트)
- 1차는 참여자·메시지만 그림. 활성 막대·블록·note는 건너뛴 목록으로 돌려줌
- 좌표는 확대 100%(grid 10) 기준 px. 처음 배치는 참여자 가로 순서, 문장 세로 순서(무작위 없음). 다시 맞출 때는 이름이 같은 참여자의 위치 유지
- 외부 연결: 입력은 parser의 `com.easyuml.parser.model`(`docs/contracts/model-json.md` §5), 고정 위치는 sync `LayoutComments`가 읽은 `Map<String, Point>`, `ElementSpec`·`TextMeasurer`는 class(`com.easyuml.classdiagram`) 것을 씀
- `convert(model, fixed, sizes, fonts, previous, measurer)`: 머리 상자 크기(`%% @size`, 너비는 20·높이는 10의 배수로 올림, 필요 크기 이상)와 글자 크기(`%% @font`, 패널 글의 그룹 줄 앞 `fontsize=`)를 받는다. 머리 상자 높이는 모두 최댓값
- 현황: 손으로 정한 머리 상자 크기·글자 크기 그리기(#45) — 구현 완료. 단위 테스트 통과, CI 확인 남음
- 현황: 모델 → 시퀀스 요소 — 구현 완료(공개 함수 `SequenceDiagramConverter.convert`의 머리 상자 글·크기, 배치, 메시지 경로, 고정 위치·이전 위치 유지, 새 참여자 겹침 방지, 활성 막대·묶음·note 그리기). 캔버스 반영은 app의 `DiagramApplier`가 맡는다. 참여자 부분 묶음(group) 완료.

### sync
- 구현: `umlet-standalone`의 `com.easyuml.sync.LayoutComments`. 사용법은 `docs/sync/layout-comments.md`
- 약속: `docs/contracts/layout-comment.md`, 이름 짝짓기는 `docs/contracts/id-rule.md`
- `readComments`는 파서 주석 목록, `readSource`는 원문에서 이름별 고정 위치(`Map<String, Point>`)를 읽는다. 같은 이름은 첫 유효한 줄을 사용한다.
- `write`는 이동한 상자 하나의 배치 주석을 갱신하거나 추가한다. 기존 줄은 숫자만 바꾸고 다른 원문과 짝 없는 주석은 보존한다.
- 좌표는 상자 왼쪽 위, 확대 100%(grid 10) 기준 절대 px, Java int 범위다.
- 외부 연결: parser의 주석을 읽어 class·sequence에 고정 위치를 전달한다. 원문 되쓰기 결과를 코드창에 적용하는 것은 app 호출부가 담당한다.
- 현황: 배치 주석 읽기·쓰기 — 구현 완료. 단위 테스트 통과, parser 통합 테스트 대역 교체와 화면 연결 남음. 범위 밖 좌표 무시, classDiagram-v2 인식
- `CanvasMoves`는 요소 key → 이름, 화면 px → 확대 100% 기준 좌표, 옮긴 상자 고르기, 여러 상자 기록을 맡는다. 이벤트 감지와 코드창 반영은 app 호출부가 담당한다.
- 캔버스 꾸밈 → 코드(#45 1단계): `BoxComments`(`%% @size`·`%% @font` 읽기·쓰기), `ClassStyles`(클래스 색을 Mermaid `style` 문장으로 되쓰기, 결과 색을 `ClassColors`로 확인), `CanvasStyles`(바뀐 꾸밈 고르기·한꺼번에 쓰기·적지 못한 꾸밈 돌려주기), `BoxLook`(상자 하나의 크기·bg·fg·fontsize). 사용법은 `docs/sync/canvas-styles.md`, 약속은 `layout-comment.md` 7절
- 연결선 경로 → 코드(#45 2단계): `RelationIds`(관계 ID, `id-rule.md` 2절), `RouteComments`(`%% @route` 읽기·쓰기). 사용법은 `docs/sync/relation-routes.md`, 약속은 `layout-comment.md` 8절
- 현황: 캔버스 연결선 꺾임·끝점 → 코드 — 구현 완료. 단위·통합 테스트 통과, CI와 실제 화면 확인 남음. lollipop·시퀀스 메시지는 범위 밖
- 현황: 캔버스 크기·클래스 색·글자 크기 → 코드 — 구현 완료. 단위·통합 테스트 통과, app 화면 연결 완료, CI 확인 남음. 참여자 색, 관계선·메시지 글자 크기·색, 선 꺾임, 글 내용은 범위 밖
- 현황: 캔버스 상자 이동 → 코드 반영 — 구현 중. sync 순수 함수 구현 완료, app 이벤트 연결 남음. 구조 편집(추가·삭제·이름 변경)은 범위 밖
- 현황: 시퀀스 요소 색 → 코드(`%% @style`) — 구현 완료. `SequenceStyles` 단위 20건, 진짜 파서·캔버스 끝에서 끝 15건 통과. 머리 상자·몸통·활성 막대·묶음 틀·note·메시지 선·구분선 대상. 선 꺾임은 저장하지 않음. 화면 확인 남음

### app
`umlet-standalone`의 `StandaloneGUIBuilder`가 `CodeEditorPanel`과 기존 UMLet 캔버스·팔레트를 좌우로 배치하고, `diagramtabs`의 선택 탭과 코드창을 연결한다. 코드창 분할선은 기존 설정 파일의 `code_split_position`(Swing px)에 종료 시 저장해 다음 실행 때 복원한다. 기본 폭은 300, 0은 접힘이며 창 크기에 맞춰 사용 가능한 범위로 보정한다. 안쪽 분할선의 `main_split_position`과 별도다. `CodeEditorPanel`은 탭별 Mermaid 원문·상태·적용기를 보관한다. 입력 변경은 `ParseService`에 넘겨 백그라운드에서 해석하며, EDT에서 현재 탭·최신 입력에 해당하는 결과만 반영한다. 파싱 또는 파서 초기화 오류가 나면 상태 줄을 갱신하고 마지막 성공 캔버스를 유지한다. 앱 종료 때 파서 작업자를 닫는다.

`DiagramApplier`는 class·sequence 변환 결과의 `ElementSpec`을 UMLet 요소로 만들어 캔버스에 반영한다. 이전에 생성한 요소만 교체하고 수동 추가 요소를 보존한다. 기존 클래스·참여자 상자의 이동 위치와 `LayoutComments`의 고정 위치를 다음 배치에 전달한다. 시퀀스에서는 위치 주석이 있는 이름만 `fixed`에 넣고, 화면의 참여자 머리 상자 위치는 원점·확대 비율을 보정해 `previous`에 담는다. 새로 적거나 고친 주석은 코드 좌표가 우선이고, 그대로인 주석은 이후 화면 이동을 보존한다. 생성한 요소에 마우스 놓기 감지를 달아, 놓은 뒤 위치가 바뀐 클래스·참여자 머리 상자를 `CanvasMoves`로 골라 `CodeEditorPanel`에 넘긴다. `CodeEditorPanel`은 `CanvasMoves.writeAll`로 `%% @layout` 줄을 코드에 적고 커서 위치를 유지한다. `DiagramApplier`는 요소를 명령 기록 없이 바꾸므로, 다시 그릴 때마다 UMLet 되돌리기 기록을 비운다(지운 요소가 되살아나지 않게). 코드창이 공백뿐이 되면 같은 EDT 작업이 끝난 뒤 생성 요소를 지우고 수동 요소는 남긴다(`DiagramApplier.clear`).

캔버스에서 클래스·참여자 상자의 크기를 끌어 바꾸거나(놓을 때), 색·글자 크기 메뉴를 쓰거나, 되돌리면(UMLet `Controller.addCommandListener`) `DiagramApplier.reportStyles`가 바뀐 꾸밈을 골라 `CodeEditorPanel.onBoxesRestyled`가 `CanvasStyles.write`로 코드에 바로 적는다(`%% @size`, `%% @font`, 클래스 `style`). 그 뒤 보통처럼 다시 그리므로 다른 상자를 옮기거나 코드를 고쳐도 꾸밈이 남는다. 클래스 색을 고칠 `style` 문장 위치는 마지막으로 해석한 글 기준이다. 저장이 주석 줄을 넣었거나 앞 편집을 아직 해석하지 않아 지금 글과 다르면, 그 꾸밈을 미루고 지금 글을 다시 해석해 위치만 받은 뒤 적는다(`CodeEditorPanel.flushPendingStyles`). 이미 그린 글이면 다시 그리지 않는다. 연결선을 꺾거나 끝점을 옮기면 같은 흐름으로 `DiagramApplier.reportRoutes` → `CodeEditorPanel.onRoutesChanged`가 `%% @route` 줄을 적는다. 상자만 옮겨 붙은 끝점이 따라간 것은 적지 않는다. 오른쪽 단추 메뉴 "선 자동 경로로"(`RouteMenu`)는 고른 선의 줄을 지운다.

같은 관계 ID의 클래스 연결선을 다시 그릴 때 `fontsize=`(#63)와 `fg=`(#65)를 이어받는다. 이 두 설정은 편집 중에만 유지하고 `.mmd`에는 적지 않으므로 저장 뒤에도 캔버스 편집 경고가 남는다. 화살표 종류 등으로 관계 ID가 바뀌면 이전 설정을 다른 선에 옮기지 않는다.

저장 형식은 코드창 글 그대로의 `.mmd`(UTF-8, BOM 없음)다. 저장 직전에 화면의 모든 클래스·참여자 상자 위치를 `%% @layout` 주석으로 적으므로(`CodeEditorPanel.pinBoxPositions`, 코드가 오류 없이 그려진 상태일 때만) 다시 열면 같은 그림이 된다. 이때 화면 위치를 그대로 적을 뿐이므로 캔버스를 다시 그리지 않는다. 다시 그리면 캔버스에서만 바꾼 꾸밈이 지워지기 때문이다. 이때 아직 적지 않은 꾸밈과, 코드만으로 다시 그리면 크기가 달라질 클래스 상자(이전 너비를 지킨 상자)의 `%% @size`도 함께 적는다(`DiagramApplier.stylesToPin`·`rememberStyled`). 아직 적지 않은 연결선 경로도 함께 적는다(`routesToPin`·`rememberRoutes`). 적은 위치는 `DiagramApplier.rememberPinned`로 기억해, 저장 뒤 방향키로 옮긴 상자가 다음 코드 수정 때 되돌아가지 않게 한다. `MermaidFileController`가 열기·"MMD로 저장"·"MMD로 다른 이름으로 저장..."·PNG/JPG 내보내기·닫기 확인을 맡고, 대화창은 `SwingDialogs`, 탭 조작은 `UmletTabs` 인터페이스 구현으로 분리한다. `MermaidFiles`는 읽을 때 BOM을 지우고 줄바꿈을 `\n`으로 바꾸며, 같은 폴더의 임시 파일에 쓴 뒤 교체한다. `ImageExport`는 UMLet `OutputHandler`로 캔버스 전체를 그린다. `CodeEditorPanel`은 탭별 파일과 마지막 저장 글을 보관하고, 바뀜 여부를 UMLet 변경 표시(탭 제목 ` *`)와 맞춘다. 열기는 하나다. File > 열기...(Ctrl+O)와 캔버스 우클릭 열기는 `BaseGUI.chooseFilesToOpen`(`SwingDialogs.chooseFilesToOpen`, 형식: 지원하는 파일·`.mmd`·`.uxf`, 여러 개 선택)으로 고르고, 고른 파일은 최근 파일·끌어 놓기·명령줄과 같이 `Main.doOpen`을 지난다. 거기서 `BaseGUI.opensItself`가 `.mmd`를 골라 `MermaidFileController.open(File)`으로 보내고 최근 파일에 넣으며, 나머지는 UMLet이 `.uxf`로 연다. `.uxf`로 연 탭은 코드창 상태 줄에 코드 없이 그림만 열었다고 적는다(`CodeEditorPanel.showNote`). 파일 메뉴의 Ctrl+S·Shift+S·E는 Mermaid 항목이 쓰고, UXF 저장은 "UXF로 저장..." 하나로 통합해 기존 UMLet 저장 대화창을 연다(#62). 탭 X·File>Close·창 닫기는 `BaseGUI.confirmCloseDiagram`을 거쳐 바뀐 코드의 `.mmd` 저장을 묻고, `.mmd`에 담기지 않는 캔버스 편집(직접 넣은 요소, 생성 요소의 삭제, 글 내용 변경, 지원하지 않는 선 편집, 코드에 적지 못한 색·크기·글자 크기, 코드에 적히지 않은 이동)이 있으면 버려도 되는지 따로 묻는다(`DiagramApplier.hasCanvasOnlyEdits`). UMLet은 화면 끌기·확대 축소 때 모든 요소를 같은 만큼 옮기므로, 생성 요소가 모두 같은 만큼 움직인 경우는 편집으로 보지 않는다. 상자 이동을 `%% @layout`으로 적는 기준 위치도 명령 하나가 모든 상자를 같은 만큼 옮기면 함께 옮기므로(`DiagramApplier.absorbWholeMove`), 화면을 끈 뒤 상자를 클릭만 해서는 코드가 바뀌지 않는다. 탭 제목 ` *`도 같은 기준(`MermaidFileController.needsSaving`)을 쓴다. UMLet이 빈 마지막 탭을 새 다이어그램이나 `.uxf`로 바꿔 쓰기 전에 `BaseGUI.canReuseEmptyDiagram`을 물어, 그림 없이 코드만 있는 탭은 남긴다.

루트 `pom.xml`은 `umlet-elements`, `umlet-res`, `umlet-swing`, `umlet-standalone`만 빌드한다. `MainStandalone`은 설정을 읽은 뒤 GUI 테마가 비어 있으면 초기화한다. 웹·VS Code·Eclipse 소스 디렉터리는 아직 보존한다.

`.github/workflows/maven.yml`은 main의 push와 PR에서 Node 22.22.2로 브리지 의존성 설치(`npm ci`)·패치 검사·테스트(문법 빌드 포함)를 먼저 실행한 뒤, Java 11로 데스크톱 모듈을 빌드·검사한다. `NodeMermaidParserTest` 보고서에서 테스트 5건 이상 실행과 skip·실패·오류 0건을 검사한다. `-pl umlet-standalone -am`으로 필요한 모듈을 선택하며, standalone ZIP만 업로드하고 파일이 없으면 실패 처리한다.

Windows 실행 묶음은 `scripts/package-windows.mjs`가 별도로 만든다(#55·#62). Java `jlink` 런타임과 Node·운영 의존성·문법 빌드를 ZIP에 넣고 `packaging/windows/easy-uml.bat`로 실행한다. 위 Linux CI의 standalone ZIP 생성·업로드는 이 Windows 묶음의 실행 검수를 대신하지 않는다. 사용·검수 기준은 [Windows 묶음 안내](parser/windows-package.md)를 따른다.

`umlet-standalone/pom.xml`은 Gson 2.14.0을 제공한다. parser·class·sequence·sync 코드는 같은 모듈에서 JSON 읽기에 사용할 수 있다. 기존 assembly 설정이 Gson JAR을 `Umlet/lib`에 포함하고 manifest의 classpath에도 기록한다. 코드창의 파싱·변환·캔버스 반영은 `ParseService`, 각 변환기, `DiagramApplier`를 연결해 처리한다.

#### 구현·자동 검증 현황

2026-11-25 확인 시점의 문서는 [#69 병합본 `3720e304`](https://github.com/ReuHomi/easy-uml/commit/3720e304d12377c1a5e7b32611bb6a462b33956a)이다. 제품 코드의 검증 기준은 #67까지 반영된 [main `32a0bcc6`](https://github.com/ReuHomi/easy-uml/commit/32a0bcc61d6dc5a23f2c0c06a7898f082f27b36d)와 [main CI](https://github.com/ReuHomi/easy-uml/actions/runs/45428162782)이다. 브리지 검사·테스트, JDK 11 `clean install -P checks`(Java 506건, 실패·오류·건너뜀 0), Java-Node 통합 검사, standalone ZIP 업로드가 모두 통과했다. 아래의 자동 검증과 실제 화면 검수는 별도로 추적한다.

- 현황: 웹·VS Code·Eclipse 모듈 제거 — 구현 중. Maven reactor에서 제외, 소스 디렉터리 보존
- 현황: Mermaid 코드 → UMLet 캔버스 — 구현 완료. 탭별 비동기 파싱, 최신 결과만 EDT 반영, 오류 시 마지막 캔버스·수동 요소·이동 위치 보존, 재그리기 시 명령 기록 초기화, 빈 코드의 생성 요소 삭제를 자동 검증함. main CI 통과; 최신 화면 배치 수동 검수 남음
- 현황: 시퀀스 고정 위치·이전 화면 배치 입력 분리(#66) — 구현 완료. `SequenceLayoutInputsTest` 7건과 진짜 파서 저장·다시 열기 검증, main CI 통과. `previous` 위치 보존에 따른 긴 메시지 간격·참여자 삽입 순서는 그대로이며, sequence 담당과 재배치 규칙 협의 및 실제 화면 검수 남음
- 현황: Node 브리지 CI 검증 — 완료. Node 22.22.2 브리지 검사·테스트, `NodeMermaidParserTest` 5건 이상 실행과 skip·실패·오류 0건 검사, Maven 검사·standalone ZIP 업로드를 main CI에서 확인함
- 현황: 캔버스 상자 이동 → 코드 — 구현 완료. 클래스·참여자 머리 상자의 마우스 이동을 `%% @layout`으로 기록하는 자동 검증과 main CI 통과. #43의 실제 화면 확인 보고 있음. 방향키·되돌리기 이동의 즉시 위치 기록은 지원하지 않음
- 현황: 캔버스 연결선 꺾임·끝점 → 코드와 저장·다시 열기(#60·#63) — 구현 완료. `RelationRoutesToCodeTest`의 꺾임·끝점 경로, 자동 경로 복귀, 떨어진 끝점 재부착 검증과 main CI 통과. lollipop·시퀀스 메시지는 경로 저장 대상에서 제외; 최신 화면 회귀 검수 남음
- 현황: 클래스 연결선 글자 크기·전경색 재그리기 보존(#63·#65) — 구현 완료. 같은 관계 ID의 `fontsize=`·`fg=` 유지, ID 변경 시 분리, MMD 미저장·닫기 경고를 자동 검증함. main CI 통과; 실제 화면 검수 남음
- 현황: 캔버스 크기·클래스 색·글자 크기 → 코드와 저장·다시 열기(#59·#64) — 구현 완료. `CanvasStylesToCodeTest`에서 편집 후 이동·재그리기·저장·재열기, 클래스·참여자 머리 상자의 모서리 변경 시 위치·크기 동시 기록을 검증함. main CI 통과; 실제 마우스 모서리 조작 검수 남음
- 현황: 저장·불러오기(#43·#62) — 구현 완료. MMD 저장·열기·닫기 확인·코드만 있는 탭 보호, 저장 전 모든 상자 위치 기록을 자동 검증함. main CI 통과. 기존 실화면 보고와 최근 저장 메뉴 변경의 남은 검수는 아래에 구분함
- 현황: MMD·UXF 열기 통합 — 구현 완료. 열기 하나(Ctrl+O)로 `.mmd`·`.uxf`를 고르고, 최근 파일·끌어 놓기·우클릭 열기도 확장자로 나눠 엶. `.uxf` 탭 상태 줄 안내. `SwingDialogsTest`·`CodeEditorPanelTest` 추가, 로컬 `clean install -P checks` 통과; CI와 실제 화면 검수 남음
- 현황: PNG·JPG 내보내기(#43) — 구현 완료. `ImageExportTest`의 캔버스 전체 내보내기·파일 재읽기와 main CI 통과. #43에 흰 배경·필터 전환 수동 확인 보고 있음
- 현황: macOS 코드창 Cmd+C/V/X/A(#57) — 구현 완료. `CodeEditorPanelTest.cmdShortcutsGoToTheCodeAreaNotTheMenu`와 main CI 통과; 기본 테마의 실제 단축키 회귀 검수 남음
- 현황: macOS 코드창 이동·선택·단어 지우기 키(#75) — 구현 완료. 맥에서만 Cmd+←/→/↑/↓, Option+←/→, 각 Shift 선택, Option+Backspace/Delete(14개). `CodeEditorPanelTest`가 Metal 테마·바깥 바인딩 경쟁으로 14개를 모두 재현하고, `macEditingKeysAreAllTested`가 묶은 키와 테스트 표를 대조함. 결정: Cmd+Backspace 안 만듦, Ctrl+A/E·Option+→ 위치 그대로, 메뉴 우선 키는 Cmd+S/O/N/W/E/P/G, 키 처리 통합은 발표 뒤. 실제 맥 키보드 확인 남음
- 현황: 코드창 되돌리기·다시 하기 — 구현 완료. Cmd/Ctrl+Z, Cmd/Ctrl+Shift+Z·Y. 같은 EDT 작업의 편집을 한 번에 되돌림, 탭 전환·파일 열기 때 기록 비움. 캔버스 기록이 비면 편집 메뉴 되돌리기도 코드 기록을 씀(상자 이동 되돌리기). `CodeEditorPanelTest` 2건 추가; CI와 실제 화면 검수 남음
- 현황: 데스크톱 화면 정리(#58) — 구현 완료. 코드창·캔버스 유지, 오른쪽 패널 숨김, easy-uml 이름·로고·글자 크기 메뉴를 적용함. `ApplicationNameTest`·`FontSizeMenuTest`와 main CI 통과; OS별 화면 배치·메뉴 수동 검수 남음
- 현황: 글자 크기 메뉴 32까지(fix/app/font-size-32) — 구현 완료. 메뉴에 28·32 추가, `@font`·`fontsize=` 읽기·쓰기와 상자 크기 계산에는 32보다 작은 상한이 없어 그대로 둠. `FontSize32Test`의 메뉴 값·클래스·시퀀스 상자 크기·저장·다시 열기 검증 통과; CI와 노트북 실제 화면(28·32 글 잘림, PNG 내보내기) 검수 남음
- 현황: Windows Java·Node 포함 실행 묶음(#55·#62) — 구현 완료. 패키징 스크립트·배치 실행기 반영됨. Windows ZIP의 실행·아이콘·제품명·권한 조건 확인은 별도 검수 대상으로 남음
- 현황: 코드창 분할선 위치 저장·복원(#67) — 구현 완료. `CodeDividerPersistenceTest` 7건의 설정 파일 저장·로드·새 분할 창 복원, 기본값·접힘·잘못된 설정·창 크기 보정과 main CI 통과. 폭 조절·접힘 후 재실행, 좁은 창·OS별 테마의 실제 화면 수동 검수 남음

자동 검증 근거는 아래 테스트 소스와 위 제품 코드 기준의 main CI 실행이다. 개별 테스트 건수는 그 실행에서 확인한 값이며 다른 PR의 테스트 수와 합산하지 않는다.

| 범위 | 테스트 근거 |
| --- | --- |
| 코드창·비동기 적용·생성 요소 수명 | [CodeEditorPanelTest](../umlet-standalone/src/test/java/com/easyuml/app/CodeEditorPanelTest.java), [DiagramApplierTest](../umlet-standalone/src/test/java/com/easyuml/app/DiagramApplierTest.java), [ApplierHistoryAndEmptyCodeTest](../umlet-standalone/src/test/java/com/easyuml/app/ApplierHistoryAndEmptyCodeTest.java) |
| 위치·꾸밈·경로 저장 후 새 창 재열기 | [SaveAndReopenTest](../umlet-standalone/src/test/java/com/easyuml/app/SaveAndReopenTest.java), [CanvasStylesToCodeTest](../umlet-standalone/src/test/java/com/easyuml/app/CanvasStylesToCodeTest.java), [RelationRoutesToCodeTest](../umlet-standalone/src/test/java/com/easyuml/app/RelationRoutesToCodeTest.java) |
| 시퀀스 fixed·previous 입력과 기존 배치 한계 | [SequenceLayoutInputsTest](../umlet-standalone/src/test/java/com/easyuml/app/SequenceLayoutInputsTest.java), [#66](https://github.com/ReuHomi/easy-uml/pull/66) |
| 코드창 폭 저장·복원 | [CodeDividerPersistenceTest](../umlet-standalone/src/test/java/com/easyuml/app/CodeDividerPersistenceTest.java), [#67](https://github.com/ReuHomi/easy-uml/pull/67) |
| 파일·닫기 확인·내보내기 | [MermaidFileControllerTest](../umlet-standalone/src/test/java/com/easyuml/app/MermaidFileControllerTest.java), [MermaidFilesTest](../umlet-standalone/src/test/java/com/easyuml/app/MermaidFilesTest.java), [ImageExportTest](../umlet-standalone/src/test/java/com/easyuml/app/ImageExportTest.java) |

#### 실제 화면 근거와 남은 확인

[#43의 검수 보고](https://github.com/ReuHomi/easy-uml/pull/43#issuecomment-7074998852)에는 예시 12개의 닫기 경고, PNG·JPG 흰 배경, 예시 11개의 이동·저장·재열기(시퀀스 묶음·note 포함), Windows `동물.mmd` 저장·열기 확인이 있다. [macOS 리뷰](https://github.com/ReuHomi/easy-uml/pull/43#pullrequestreview-6012801847)에도 상자 이동·연결선 추종·저장 후 재열기 확인이 있다. 이는 당시 빌드의 보고이며 #59 이후 변경까지 검수했다는 근거로 확대하지 않는다.

[#58의 Xvfb 검수 보고](https://github.com/ReuHomi/easy-uml/pull/58#issuecomment-7092916098)는 창 제목·아이콘·패널 숨김·예시 적용·글자 크기 메뉴를 확인했고, 노트북의 16px 아이콘·작업 표시줄/Dock·정보 창은 남겼다. eunsol22의 [#62 검토](https://github.com/ReuHomi/easy-uml/pull/62#pullrequestreview-6038445350)와 [#63 검증 보고](https://github.com/ReuHomi/easy-uml/pull/63#issuecomment-7131930898)도 저장 메뉴·내장 Java 실행기, 끝점 재부착·150% 확대·다른 선 글자 크기 보존의 근거다. 이 보고를 이후 색 보존(#65)이나 최종 Windows 묶음 전체의 수동 검수 완료로 확대하지 않는다.

- 최신 빌드 회귀 검수: 모서리 크기 변경 후 위치·크기 동시 기록(#64), 선 끝점 재부착·다른 선 편집 후 글자 크기·색 유지(#63·#65), 시퀀스 이동·참여자 추가 후 저장·재열기(#66), 코드창 폭 조절·접힘 후 재실행과 좁은 창 보정(#67).
- OS별 검수: 기본 테마의 화면 배치·글자 크기 메뉴·macOS Cmd 단축키, MMD·UXF 저장 메뉴의 파일명·덮어쓰기·취소(#62), Windows Java·Node 포함 ZIP의 일반 권한 실행·아이콘·제품명.
- [#61의 추가 사용 보고](https://github.com/ReuHomi/easy-uml/issues/61): “선 위치가 저장되지 않는다”는 선 종류·조작·저장 형식·`%% @route` 유무부터 확인해야 함. #63의 재부착 수정만으로 전체 보고를 해결한 것으로 처리하지 않음. 의존성 취약점도 현재 잠금 파일의 재감사 전까지 기존 수치를 최신 결과로 사용하지 않음.

#### 유지하는 한계

- Undo 확장은 보류함. 현재 캔버스 Ctrl+Z는 마지막 코드 반영 뒤의 편집만 되돌리며, 코드 재그리기 때 명령 기록을 비우는 절충을 유지함([#43 리뷰](https://github.com/ReuHomi/easy-uml/pull/43#pullrequestreview-6004799167)).
- 캔버스의 글 내용 → Mermaid 코드 되쓰기는 제외함. 연결선 글자 크기·전경색도 MMD 저장 대상에서 제외하며 편집 중 보존과 닫기 경고만 지원함.

## 4. 약속 목록

| 약속 | 파일 | 정하는 영역 | 쓰는 영역 | 상태 |
| --- | --- | --- | --- | --- |
| 모델 JSON 형식 | `docs/contracts/model-json.md` | parser | class, sequence, sync | 구현 중. lollipop 이름 규칙 보강 |
| 요소 짝짓기(ID) 규칙 | `docs/contracts/id-rule.md` | class, sync | class, sequence, sync | 구현 중. 관계 ID를 `@route`가 씀 |
| 배치 정보 주석 형식 | `docs/contracts/layout-comment.md` | sync | class, sequence, app | 구현 중. 7절 `@size`·`@font`·클래스 `style` 되쓰기(#45), 8절 `@route`(#45 2단계) 추가 |
| 파서 호출 시점·오류 표시 | `docs/contracts/parser-invocation.md` | app, parser | parser, app | 완료. 300ms 지연 호출, 최신 결과만 EDT 반영, 오류 표시·마지막 캔버스 유지 |

## 5. 의존성

| 이름 | 버전 | 쓰는 영역 | 이유 |
| --- | --- | --- | --- |
| UMLet (upstream) | master, 가져온 시점의 마지막 커밋 | 전체 | 기반 코드 |
| mermaid (npm) | 12.0.0 | parser | 공식 ClassDB·SequenceDB 재사용. 수정본 문법과 짝이라 고정 |
| jsdom (npm) | 30.1.1 | parser | 공식 클래스 해석 코드의 브라우저 기능을 Node에서 흉내 |
| jison (npm, dev) | 0.4.18 | parser | 수정본 문법 컴파일. Mermaid 빌드와 같은 버전 |
| Gson (Maven) | 2.14.0 | app, parser, class, sequence, sync | Java 8 호환 JSON 읽기·쓰기, umlet-standalone에서 제공 |

## 6. 현황

현황은 각 영역 절의 `- 현황:` 줄에 적는다. 영역 PR은 자기 절의 줄만 고친다.

- 형식: `- 현황: <기능> — <상태>. <비고>`
- 상태는 다섯 가지만 쓴다: `미구현`, `구현 중`, `구현 완료`(코드 완성, 통합 미검증), `완료`(통합 검증까지), `보류`(이유 명시)
