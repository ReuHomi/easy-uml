# 2026-11-23 시퀀스 참여자 부분 묶음

- 브랜치: `feat/sequence/participant-group` / 작성: MeatYogurtSoup / 기록: 09:43

## 변경

- 머리 상자·몸통·활성 막대 패널 끝에 `group=seq-<name>`을 추가함. 이름에 공백이 있으면 그룹 줄을 생략함.
- 예시 07과 실제 UMLet 요소로 그룹 선택 및 설정처럼 보이는 글의 배경색·전경색을 검증함.

## 검증

- Java 11의 `javac --release 8` 및 JUnit 4로 시퀀스 56건, `umlet-elements` 114건, `umlet-swing` 6건 통과. 해당 검증의 실패·건너뜀 0건.
- Node 22.23.2에서 npm 레지스트리 조회 실패로 브리지 설치·문법 빌드 미완료. Maven 플러그인 확인 단계에서 멈춰 SpotBugs 미실행.

## 남은 일

- 표준 빌드와 실제 Swing 화면의 드래그 → 배치 주석 반영 확인.
