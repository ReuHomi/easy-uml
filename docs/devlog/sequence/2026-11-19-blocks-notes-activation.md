# 2026-11-19 시퀀스 활성 막대·묶음·note 그리기

- 브랜치: `feat/sequence/blocks-notes-activation` / 작성: MeatYogurtSoup / 기록: 23:01

## 구현 내역

- `StatementLayout`에서 세로 커서와 참여자별 활성 막대 스택을 처리한다. 틀은 안쪽부터 가로 범위를 합치고, 각 구분선은 틀의 좌우를 잇는 별도 `Relation`으로 만든다.
- `SequenceNote`에서 글 줄·크기·패널 글을 계산한다. `SequenceLayouter`는 note와 메시지를 같은 문장 순회에서 보고 참여자 간격을 보정한다.
- 예시 07의 요소 명세와 예시 06·PR #35의 기존 배치를 검증했다. 실제 UMLet 요소를 화면 없이 만들어 레이어와 메시지의 몸통 부착을 확인했다.

## 검증

- Node 22.23.2에서 `npm ci`와 `npm run build:grammar` 통과.
- Temurin 11.0.33에서 `mvn -B -pl umlet-standalone -am clean install -P checks` 통과.
- JUnit 311건(`umlet-elements` 114, `umlet-swing` 6, `umlet-standalone` 191, `umlet-parent`·`umlet-res` 0). 실패·오류·건너뜀 0건. SpotBugs 지적·분석 오류 0건, Java 8 API 검사 통과.
- Swing 화면의 육안 확인과 마우스 조작은 별도로 실행하지 않았다.

## 결정

- 예시 07의 첫 메시지는 머리 상자 최하단 `B`에서 20을 띄우고 `loop` 40과 메시지 오프셋 20을 적용해 `B + 80`에 배치한다.
- 기준 D의 글은 공백 포함 7자이므로 note 폭은 `7 × 10 + 30 = 100`이다.
- 예시 07의 구분선은 커서를 290에서 330으로 진행시킨다. 마지막 커서는 610, 몸통 아래 끝은 630이다.
- 새 요소의 키는 배치 주석에 쓰지 않는다. 틀의 위·아래 선은 몸통과 겹치는 폭 20px 구간에서 가려진다.
