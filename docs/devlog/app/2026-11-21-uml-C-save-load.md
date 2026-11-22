# 2026-11-21 C: Mermaid 코드 저장·불러오기, PNG·JPG 내보내기, PR #33 리뷰 4·7번

- 브랜치: `feat/app/uml-C-save-load` / 작성: Claude / 기록: 00:19 (08:25, 11-22 추가)

## 변경
- `MermaidFiles`: .mmd 읽기(UTF-8 엄격, BOM 제거, 줄바꿈 `\n`, 5MB 제한), 쓰기(임시 파일 후 교체, 권한 유지)
- `ImageExport`: UMLet `OutputHandler`로 캔버스 전체 PNG·JPG, 내보낸 뒤 선택 복구
- `MermaidFileController`·`SwingDialogs`·`UmletTabs`: 열기·저장·다른 이름으로·내보내기·닫기 확인, 파일 메뉴 Ctrl+O·S·Shift+S·E
- 닫기 확인: 바뀐 코드는 .mmd 저장을 묻고, `.mmd`에 없는 캔버스 편집(추가·삭제·글·크기·꺾임·코드에 안 적힌 이동)은 `DiagramApplier.hasCanvasOnlyEdits`로 찾아 버릴지 물음
- `BaseGUI` 훅 2개(`confirmCloseDiagram`, `canReuseEmptyDiagram`), `Main.lastTabIsEmpty`가 훅을 물음
- 리뷰 4번: `DiagramApplier.apply` 뒤 되돌리기 기록 비움. 리뷰 7번: 코드가 공백뿐이면 생성 요소 지움(`DiagramApplier.clear`)
- 저장 직전에 화면의 모든 클래스·참여자 상자 위치를 `%% @layout`으로 적음(`CodeEditorPanel.pinBoxPositions`). 다시 열면 저장할 때 화면과 같은 그림. 위치만 적고 캔버스는 다시 그리지 않음(`DiagramApplier.rememberPinned`)
- 메뉴 이름 열기·저장·다른 이름으로 저장, 안내 문구 합니다체로 통일
- 화면만 움직인 경우(빈 곳 끌기, Ctrl+휠 확대·축소)는 캔버스 편집으로 보지 않음. UMLet이 이때 모든 요소를 같은 만큼 옮기므로, 생성 요소가 모두 같은 만큼 움직였으면 편집 아님. 탭 제목 `*`도 같은 기준(`MermaidFileController.needsSaving`)
- 저장한 적 없는 탭의 확인창은 "새 다이어그램"으로 부름. 캔버스 경고는 .uxf 저장 대신 PNG·JPG 내보내기를 안내
- 내보내기 창에서 파일 형식을 바꾸면 이름의 확장자도 따라 바뀜(`ImageExport.nameForFormat`). "모든 파일" 필터를 고르면 이름을 그대로 둠
- 저장 때 상자 위치를 코드에 적지 못하면(`CanvasMoves.writeAll` 예외) 로그를 남기고 코드만 저장
- 테스트 5개 파일 45건

## 남은 일
- CI의 SpotBugs·animal-sniffer 결과 확인(작업 환경은 Maven 저장소 접근 불가, javac·JUnit·Xvfb 실행만 확인)
- `docs/parser/integration-tests.md`의 R16·R17·R18 행에 `SaveAndReopenTest`·`ImageExportTest` 기록(parser 담당)
- 리뷰 5번(생성 요소의 크기·색·꺾임을 다음 해석 때 유지)은 범위 밖
- 코드창 글 되돌리기(Ctrl+Z)는 없음. 필요하면 `UndoManager` 검토

## 결정
- 저장하면 모든 클래스·참여자 상자에 `%% @layout` 줄이 들어감. 줄이 많아져도 이 방식으로 확정(리뷰). 이후 옛 상자는 자동 배치되지 않고 저장한 자리에 나옴
- 저장 형식은 코드 글 그대로의 .mmd. 캔버스 직접 편집은 담지 않고, 닫을 때 버릴지 묻고 그림이 필요하면 PNG·JPG 내보내기를 안내함(.uxf로 저장해도 같은 탭의 경고는 다시 뜨므로 안내에서 뺌)
- 다시 그릴 때 UMLet 되돌리기 기록 전체를 비움. 수동 편집의 되돌리기도 함께 사라지는 절충(옛 요소가 되살아나 겹치는 문제가 더 큼)
- 코드를 비우면 캔버스도 비움. 빈 .mmd를 다시 열었을 때와 같게(R17)

## 문제
- 저장 뒤 파일 권한 600 → `Files.createTempFile` 권한 → 기본 권한으로 만들고 기존 권한 복사
- 상자 삭제 → 다시 그림 → Ctrl+Z에서 옛 상자가 겹쳐 2개 → `RemoveElement.undo`가 옛 요소를 넣음 → apply 때 기록 비움
- 코드만 있고 그림이 없는 탭이 Ctrl+N·.uxf 열기 때 "빈 탭"으로 바뀌어 코드 유실 가능 → `canReuseEmptyDiagram` 훅
- 생성 요소 삭제·방향키 이동을 닫기 확인이 놓침 → 그린 요소 목록·위치와 대조
- 화면을 끌거나 Ctrl+휠로 확대·축소만 해도 "캔버스 편집 있음" 경고와 `*` → UMLet이 모든 요소를 같은 만큼 옮김(확대 후 되돌려도 -40,-40 남음) → 위치 비교를 "모두 같은 만큼 이동이면 편집 아님"으로 바꿈
- 내보내기 창에서 JPG를 골라도 이름이 diagram.png로 남아 PNG로 저장됨 → 형식 바뀜 이벤트에서 이름 확장자 교체
- 저장 → 다시 열기에서 옮기지 않은 상자가 다시 자동 배치되어 자리가 바뀜(시퀀스는 참여자 하나만 옮겨도 나머지·메시지·묶음이 밀림) → 저장할 때 모든 상자 위치를 주석으로 적음
- 위 수정 뒤 처음 Ctrl+S 하면 캔버스에서 칠한 색이 사라짐: 위치를 적으며 코드가 바뀌어 그림을 처음부터 다시 그림 → 위치만 적고 다시 그리지 않음. 저장 뒤 방향키로 옮긴 상자가 다음 코드 수정 때 저장 자리로 돌아가지 않게 적은 위치를 applier에 기억(테스트 `theFirstSaveKeepsCanvasOnlyEditsAndLaterMoves`). 상자를 마우스로 옮길 때(B의 @layout 쓰기) 꾸밈이 사라지는 것은 sync 쪽 동작이라 남음
