# 2026-11-28 #106 B9: 잘못된 시퀀스 색 주석이 뒤의 올바른 주석을 가리던 문제

- 브랜치: `fix/sync/106-b9-sequence-style-color` / 작성: 김은솔 / 기록: 05:10

## 변경
- `SequenceStyles.isUmletColor`: UMLet이 `bg=`·`fg=` 값으로 읽는 색인지 판정. `Theme.PredefinedColors` 이름(대소문자 무시)이거나 `Integer.decode`가 읽는 수(`#ff0000` 등). UMLet `Theme.forString`과 같은 기준
- `SequenceStyles.colorsOf`: 값이 있어도 UMLet이 못 읽는 색이면 뺌. 그래서 못 읽는 값만 있는 줄은 "색이 있는 첫 줄"이 되지 못하고, 뒤의 올바른 줄이 쓰임. 한 줄에 섞이면 읽는 값만 씀. 두 읽기 함수(`read`, `readSource`)와 쓰기(`write`의 고칠 줄·새 줄 위치)가 모두 이 함수를 써서 같은 기준
- 테스트
  - `SequenceStylesTest` 3건: 이슈 예시와 섞인 줄·UMLet에 없는 CSS 이름, 색 판정, 못 읽는 줄이 있을 때 쓰기·되돌리기
  - `SequenceStylesBridgeTest`(새 파일, 진짜 파서) 2건: 이슈 테스트(`read` == `readSource` == `{S={bg=yellow}}`), 들여쓴 줄·메시지 대상

## 남은 일
- 없음

## 결정
- 약속(`layout-comment.md` 9절)의 "색이 있는 첫 줄만 유효"에서 "색"을 UMLet이 읽는 색으로 봄. 이슈의 등급 판단대로 약속 변경 없음
- `purple`처럼 CSS에는 있지만 UMLet에 없는 이름도 못 읽는 색으로 봄. 수정 전에도 UMLet이 버려 색이 없었음
- 못 읽는 값만 있는 줄은 쓰기에서 건드리지 않음. 기본 색으로 되돌릴 때만 같은 속성이라 함께 지움

## 문제
- 수정 전 확인: 이슈 코드에서 S 머리 상자가 `bg=notacolor`(색 없음). 캔버스에서 파랑으로 바꾸면 못 읽는 첫 줄을 고쳐 `fill:blue`가 되고 `fill:yellow` 줄은 그대로 남음
- 이 환경에서는 `ImageExportTest` 1건이 실패하지만 로컬 빌드용 대체 `OutputHandler` 때문(main에서도 같음)
