# 2026-11-21 C: Mermaid 코드 저장·불러오기, PNG·JPG 내보내기, PR #33 리뷰 4·7번

- 브랜치: `feat/app/uml-C-save-load` / 작성: Claude / 기록: 00:19 (08:25 추가)

## 변경
- `MermaidFiles`: .mmd 읽기(UTF-8 엄격, BOM 제거, 줄바꿈 `\n`, 5MB 제한), 쓰기(임시 파일 후 교체, 권한 유지)
- `ImageExport`: UMLet `OutputHandler`로 캔버스 전체 PNG·JPG, 내보낸 뒤 선택 복구
- `MermaidFileController`·`SwingDialogs`·`UmletTabs`: 열기·저장·다른 이름으로·내보내기·닫기 확인, 파일 메뉴 Ctrl+O·S·Shift+S·E
- 닫기 확인: 바뀐 코드는 .mmd 저장을 묻고, `.mmd`에 없는 캔버스 편집(추가·삭제·글·크기·꺾임·코드에 안 적힌 이동)은 `DiagramApplier.hasCanvasOnlyEdits`로 찾아 버릴지 물음
- `BaseGUI` 훅 2개(`confirmCloseDiagram`, `canReuseEmptyDiagram`), `Main.lastTabIsEmpty`가 훅을 물음
- 리뷰 4번: `DiagramApplier.apply` 뒤 되돌리기 기록 비움. 리뷰 7번: 코드가 공백뿐이면 생성 요소 지움(`DiagramApplier.clear`)
- 테스트 5개 파일 41건

## 남은 일
- CI의 SpotBugs·animal-sniffer 결과 확인(작업 환경은 Maven 저장소 접근 불가, javac·JUnit·Xvfb 실행만 확인)
- `docs/parser/integration-tests.md`의 R16·R17·R18 행에 `SaveAndReopenTest`·`ImageExportTest` 기록(parser 담당)
- 리뷰 5번(생성 요소의 크기·색·꺾임을 다음 해석 때 유지)은 범위 밖
- 코드창 글 되돌리기(Ctrl+Z)는 없음. 필요하면 `UndoManager` 검토

## 결정
- 저장 형식은 코드 글 그대로의 .mmd. 캔버스 직접 편집은 담지 않고, 닫을 때 버릴지 묻고 .uxf 저장을 안내함
- 다시 그릴 때 UMLet 되돌리기 기록 전체를 비움. 수동 편집의 되돌리기도 함께 사라지는 절충(옛 요소가 되살아나 겹치는 문제가 더 큼)
- 코드를 비우면 캔버스도 비움. 빈 .mmd를 다시 열었을 때와 같게(R17)

## 문제
- 저장 뒤 파일 권한 600 → `Files.createTempFile` 권한 → 기본 권한으로 만들고 기존 권한 복사
- 상자 삭제 → 다시 그림 → Ctrl+Z에서 옛 상자가 겹쳐 2개 → `RemoveElement.undo`가 옛 요소를 넣음 → apply 때 기록 비움
- 코드만 있고 그림이 없는 탭이 Ctrl+N·.uxf 열기 때 "빈 탭"으로 바뀌어 코드 유실 가능 → `canReuseEmptyDiagram` 훅
- 생성 요소 삭제·방향키 이동을 닫기 확인이 놓침 → 그린 요소 목록·위치와 대조
