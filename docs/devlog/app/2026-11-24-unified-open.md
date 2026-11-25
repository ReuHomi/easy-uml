# 2026-11-24 열기 통합(.mmd·.uxf)

- 브랜치: `feat/app/unified-open` / 작성: Claude / 기록: 23:30

## 변경
- `MenuBuilder`: Mermaid "열기..."와 UMLet "Open..."을 UMLet 열기 항목 하나("열기...", Ctrl+O)로 합침.
- `SwingDialogs.chooseFilesToOpen`: 형식 3개(지원하는 파일 기본, `.mmd`, `.uxf`), 여러 파일 선택, "모든 파일" 없음. `chooseFileToOpen`과 `MermaidFileController.open()` 삭제.
- `BaseGUI`: `chooseFilesToOpen`·`opensItself`·`openItself` 훅 추가(기본 구현은 UMLet 원래 동작).
- `Main.doOpenFromFileChooser`·`doOpenHelper`: 열기 창을 GUI에 묻고, `.mmd`는 GUI가 열게 한 뒤 최근 파일에 추가. 최근 파일·끌어 놓기·명령줄도 같은 길로 확장자별로 열림.
- `StandaloneGUI`: 훅 구현(`.mmd` → `MermaidFileController.open(File)`). `.uxf` 탭의 코드창 상태 줄에 "코드 없이 그림만 엽니다" 표시(`CodeEditorPanel.showNote`).
- `DiagramPopupMenu`: 우클릭 Open을 "열기..."로 바꿈. 테스트 `SwingDialogsTest`, `CodeEditorPanelTest` 1건 추가.

## 남은 일
- `.uxf`로 연 탭에 코드를 입력하면 기존 그림 옆에 생성 요소가 겹쳐 그려지고, 닫을 때 `.uxf` 저장 대신 `.mmd` 저장과 캔버스 편집 버림을 물음. 막을지 팀 결정 필요.
- 우클릭 메뉴에 MMD 저장 항목 없음(`DiagramPopupMenu`는 umlet-swing이라 app 컨트롤러를 못 봄). 필요하면 `BaseGUI` 훅으로 추가.
- `.mmd` 저장은 최근 파일에 들어가지 않음(`.uxf` 저장은 UMLet이 넣음).
- CI 확인 남음.

## 결정
- 열기 경로를 `Main.doOpen` 하나로 모음. 메뉴·우클릭·최근 파일·끌어 놓기를 따로 고치지 않아도 됨. 여러 파일 선택은 UMLet 쪽에 맞춤.

## 문제
- 작업 환경에서 빌드·테스트 불가 → Maven 저장소 접속 차단 → 로컬 `mvn -B -pl umlet-standalone -am clean install -P checks` 통과(빌드·전체 테스트·SpotBugs), IntelliJ 실행 확인.
