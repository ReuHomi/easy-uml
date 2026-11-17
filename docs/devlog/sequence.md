# devlog: sequence

형식은 .agents/skills/devlog-writer/SKILL.md를 따른다.

## 2026-11-10 시퀀스 변환·배치 설계

- 브랜치: `docs/sequence/conversion-design` / 작성: 김재웅 / 기록: 16:20

### 변경
- `docs/sequence/design.md`: 모델 JSON(§5) → UMLet 라이프라인·메시지 설계. 머리 상자 글, 메시지 `lt` 표기, 처음 배치, 다시 맞추기, 공개 함수, 테스트와 기준 값(예시 07)
- `docs/ARCHITECTURE.md`: sequence 절 작성, 현황표 시퀀스 행, 최종 갱신 날짜

### 결정
- 라이프라인은 머리 상자와 몸통 `UMLGeneric` 두 개, 메시지는 몸통 변에 닿는 `Relation`. 이동 시 연결선이 따라오게 하기 위함
- 1차 범위는 참여자·메시지. 나머지 문장은 `skipped`로 돌려줌
- 좌표는 class 설계와 같은 확대 100%(grid 10) 기준 px
