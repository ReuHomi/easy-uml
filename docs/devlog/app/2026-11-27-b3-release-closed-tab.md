# 2026-11-27 #110 B3: 닫은 다이어그램 탭을 메모리에서 풀기

- 브랜치: `fix/app/b3-release-closed-tab` / 작성: 김은솔 / 기록: 00:39

## 변경
- `DiagramApplier.dispose` 추가: 등록부(`APPLIERS`)에서 자기를 지우고 controller command listener를 뗌. 같은 handler의 더 새 applier 등록은 그대로
- `CodeEditorPanel.forgetClosedTabs`: 탭 묶음에서 빠진 탭의 상태를 지우며 applier를 dispose. `close()`도 모든 applier를 dispose
- `CodeEditorPanel.onTabRemoved`: 탭이 빠지면(ContainerListener, 한 차례 미룸) 위 정리와 `HandlerElementMap.removeHandler`. 선택되지 않은 탭을 닫으면 선택 변경 이벤트가 오지 않아 따로 봄
- `HandlerElementMap.removeHandler` 추가(umlet-swing, 영역 밖): 닫은 캔버스의 요소 → handler 항목을 지움
- 테스트 `ClosedTabReleaseTest` 4건: 배경 탭 닫기, 선택된 탭 닫기, 탭 닫고 편집기 닫기(이슈 재현 순서)에서 `WeakReference<DiagramHandler>`가 GC 20회 안에 비워짐. 남은 탭의 RouteMenu·색 되쓰기 동작. dispose 두 번·나중 등록 보존

## 남은 일
- #110 B4·B5
- 다시 그릴 때 버리는 생성 요소도 `HandlerElementMap`에 남음(탭이 열려 있는 동안). 이번 범위 밖

## 결정
- 이슈 수정 방향(applier dispose)만으로는 풀리지 않음. UMLet 원본 `HandlerElementMap`(정적 HashMap, 지우는 함수 없음)이 요소 → handler를 잡음. 실제 앱에서 경로 확인: `HandlerElementMap.gridElementToHandlerMapping → DiagramHandler`. 둘 중 하나만 빼도 테스트 실패
- 맵을 WeakHashMap으로 바꾸지 않고 닫을 때 지우는 함수를 더함. 값(handler)이 키(요소)를 잡아 약한 키가 풀리지 않고, 다른 UMLet 경로가 handler를 못 찾을 위험이 있음
- 편집기 `close()`에서는 맵을 지우지 않음. 창 닫기 중 UMLet이 .uxf 저장 확인 등으로 요소의 handler를 찾을 수 있음

## 문제
- 테스트에서 `CurrentDiagram`(UMLet의 지금 다이어그램 정적 값)이 닫은 handler를 잡음 → 실제 앱은 탭을 닫을 때 `StandaloneGUI`가 남은 탭으로 바꿈. 테스트에서 같은 일을 함
