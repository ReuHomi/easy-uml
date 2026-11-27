# 2026-11-27 #110 B5: 비운 탭에 다른 파일을 열면 이전 위치를 쓰지 않음

- 브랜치: `fix/app/110-b5-reused-tab-layout` / 작성: 김은솔 / 기록: 02:03

## 변경
- `DiagramApplier.forgetLayout` 추가: 이전 배치 기록(`previousClass`·`previousSequence`·`previousComments`)만 지움. 캔버스·코드는 그대로
- `CodeEditorPanel.load`: 파일을 탭에 넣을 때 그 탭 applier의 `forgetLayout` 호출. 파일 열기만 이 경로를 씀
- 테스트 `SaveAndReopenTest` 2건: 비운 탭에 다른 파일을 열면 새 탭에서 연 것과 같은 자동 배치(이슈 재현), 같은 다이어그램 이어서 편집(코드 고침, 비웠다가 다시 써 넣기)은 옮긴 위치 유지

## 남은 일
- #110의 A9·B3·B4·B5가 모두 병합되면 이슈 닫기

## 결정
- 이슈의 두 방법 중 "다른 파일을 열 때 기록을 지움"을 고름. "기록 있는 비운 탭은 재사용하지 않음"은 빈 탭이 쌓이고, 비운 탭에 열기를 기대하는 기존 동작(`opensIntoTheBlankSelectedTab`)이 바뀜
- `clear()`(코드창을 비움)는 그대로 기록을 남김. 같은 탭에서 코드를 되살리면 같은 자리에 그리는 기존 동작

## 문제
- 수정 전 앱: A를 마우스로 (240,160)에 옮기고 코드를 비운 뒤 `class A`만 있는 파일을 열면 A가 (240,160). 수정 후 (20,20)
