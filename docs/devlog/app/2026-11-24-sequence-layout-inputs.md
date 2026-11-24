# 2026-11-24 시퀀스 고정 위치와 이전 화면 배치 입력 구분

- 브랜치: `refactor/app/sequence-layout-inputs` / 작성: 최정빈 / 기록: 23:19

## 변경
- `DiagramApplier`: 주석이 있는 이름만 `fixed`, 현재 참여자 머리 상자 위치는 원점·확대 비율을 보정한 `previous`로 전달함. 주석 수정 우선·이후 화면 이동 보존 규칙 유지함.
- `SequenceLayoutInputsTest`: 입력 구분, 50% 확대·이동, 주석 수정·삭제, 저장 뒤 이동, 참여자 삽입, 긴 메시지, 다이어그램 종류 전환·코드 복원 7건 검증함.
- `SaveAndReopenTest`: 참여자 추가·이동 뒤 저장·다시 열기 검증 추가함. Java 11 오프라인 `clean install -P checks` 통과, 전체 495건 실패·오류·건너뜀 0건. 테스트 JVM에 headless와 로컬 Byte Buddy agent 지정함.
- UMLet PNG 렌더링 재현: 짧은 메시지를 길게 고쳐도 A·B의 x=20·180 유지됨. C를 맨 앞에 선언해 추가하면 x=300에 배치되어 입력 순서와 달라짐. 두 규칙 모두 이번 변경에서 유지함.
- `docs/ARCHITECTURE.md`: app 절의 입력 구분과 검증 현황만 갱신함.

## 남은 일
- sequence 담당과 긴 메시지의 간격 확대 및 새 참여자 삽입 시 순서·기존 참여자 이동 규칙 협의 필요함. 현재 `docs/sequence/design.md` 9절은 `fixed`와 `previous` 모두 위치 보존을 요구함.
- GitHub 최신 요청 확인·sequence 담당 리뷰 요청·PR 등록·CI와 실제 GUI 수동 검수 남음. 플러그인은 활성 상태이나 세션에 호출 도구가 없고 CLI 연결도 실패함.

## 결정
- sequence 공개 함수와 배치 규칙은 바꾸지 않고 app의 입력만 분리함. 긴 메시지 편집 때 기존 간격이 그대로인 현상은 재현했으며 이번 변경으로 해결됐다고 판정하지 않음.
