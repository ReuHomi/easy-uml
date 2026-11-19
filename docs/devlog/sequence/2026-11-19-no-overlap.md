# 2026-11-19 시퀀스 새 참여자 겹침 방지

- 브랜치: `fix/sequence/no-overlap` / 작성: MeatYogurtSoup / 기록: 19:50

## 변경

- `SequenceLayouter.place`에서 재배치 시 새 머리 상자에 최소 40px의 가로 간격 적용.
- `SequenceLayout.getElements()` 추가 및 `SequenceDiagramConverter.convert`의 격자 계약 정정.
- 중간 삽입의 고정·이전 위치 경로와 맨 앞 삽입을 JUnit으로 검증.

## 남은 일

- 활성 막대·블록·note 그리기.
- 중간에 넣은 참여자는 화면에서 오른쪽 끝에 놓일 수 있다. 순서를 맞추려면 app이 사용자가 옮긴 참여자만 fixed로 넘겨야 한다(B와 함께 정한다).

## 결정

- 고정·이전 위치가 정해진 참여자를 그대로 두기 위해 새 참여자를 오른쪽으로만 옮김.
