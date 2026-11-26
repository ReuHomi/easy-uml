# 2026-11-27 #110 B4: 이미지 내보내기가 실패해도 확대 배율과 임시 파일 정리

- 브랜치: `fix/app/110-b4-export-cleanup` / 작성: 김은솔 / 기록: 01:30

## 변경
- `OutputHandler.createAndOutputToFile`: 파일 스트림을 try-with-resources로 열어 실패해도 닫음. 원래 예외는 그대로, 닫기 예외는 suppressed
- `OutputHandler.createToStream`: 확대를 기본 크기로 바꾼 뒤 내보내기를 try로 감싸고, 원래 확대 복원을 finally로 옮김
- 테스트 `ImageExportTest.aFailedExportRestoresTheZoomAndLeavesNoOpenTemporaryFile`: 내보내기 배율 0으로 실패시켜 확대 15 유지, 기존 파일 그대로, 임시 파일 없음, 원래 예외가 FileSystemException으로 가려지지 않음, `/proc/self/fd`에 열린 파일 없음(Linux)

## 남은 일
- #110 B5

## 결정
- 열린 파일 검사는 `/proc/self/fd`로 함. Linux는 열린 파일도 지워져서 "임시 파일 없음"만으로는 닫힘을 확인할 수 없음. `/proc`가 없는 OS(Windows)는 그 부분만 건너뛰고, 대신 지우기 실패(FileSystemException)가 원래 예외를 가리는지로 잡음

## 문제
- 수정 전: 확대 15에서 실패하면 10으로 남음(앱에서 확인). 스트림을 닫는 줄만 되돌리면 새 테스트가 열린 `.tmp`를 찾아 실패함
