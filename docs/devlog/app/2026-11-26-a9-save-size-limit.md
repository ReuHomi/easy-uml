# 2026-11-26 #110 A9: 5MB를 넘는 코드는 저장하지 않음

- 브랜치: `fix/app/a9-save-size-limit` / 작성: 김은솔 / 기록: 23:16

## 변경
- `MermaidFiles.write`: UTF-8 바이트 수가 `MAX_BYTES`(5 MiB)를 넘으면 임시 파일을 만들기 전에 `IOException`. 메시지는 read의 "5MB 초과"와 같은 뜻
- `MermaidFiles.checkSavable` 추가: 같은 검사를 저장 전에 따로 부를 수 있게 함
- `MermaidFileController.write`: 위치·꾸밈 주석을 적기(`pinBoxPositions`) 전에 `checkSavable`. 거부되면 오류 대화상자만 띄우고 코드창 글은 그대로
- 테스트 4건: `MermaidFilesTest` 3건(한도 + 1 거부와 기존 파일 유지, 한글 바이트 기준, 정확히 한도는 저장·재열기), `MermaidFileControllerTest` 1건(오류 문구, 파일·코드창·바뀜 표시 유지, 임시 파일 없음)

## 남은 일
- #110 B3·B4·B5는 항목마다 PR을 나눔

## 결정
- 크기 검사를 `pinBoxPositions` 앞에도 둠. 뒤에만 두면 저장은 거부돼도 코드창에 주석 줄이 먼저 들어감(앱에서 확인). 주석 줄 때문에 한도를 막 넘는 경우는 write가 거부하고 주석 줄은 남음
- 글자 수가 아니라 UTF-8 바이트 수로 잼. read가 파일 바이트 크기로 거부하기 때문

## 문제
- 수정 전 앱: 6 MB 코드를 Ctrl+S하면 저장 성공, 다시 열 수 없음 → write에 크기 검사 추가
