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

## 2026-11-11 시퀀스 변환·배치 구현

- 브랜치: `feat/sequence/converter` / 작성: 김재웅 / 기록: 10:20

### 변경
- `com.easyuml.sequence`: `SequenceDiagramConverter.convert`, 머리 상자 글·크기, 배치, 메시지 경로, 이스케이프. 결과 `SequenceLayout`
- 테스트 4개 클래스 30개: 예시 06·07 기준 값, 다시 맞추기, UMLet 붙음·따라옴, UMLet 해석
- `docs/sequence/design.md`: 리뷰 반영(parser 타입 이름, Requires `model != null`, 9절 맨 앞 새 참여자·겹침), 고정 위치 정수, 이스케이프·크기 규칙
- `docs/ARCHITECTURE.md`: sequence 절, 현황표 시퀀스 행, 최종 갱신 날짜

### 결정
- 입력은 parser의 `SequenceModel`(PR #15). 테스트 입력은 `FakeMermaidParser`
- 공용 `ElementSpec`·`TextMeasurer`가 아직 없어 이 패키지에 둠
- UMLet은 `<<`·`>>`만 `\` 이스케이프 지원. 나머지는 줄 앞뒤 공백으로 막음
- UMLet 요소 테스트는 `ComponentSwing` 대신 화면 없는 `HeadlessComponent` 사용

### 남은 일
- 캔버스 적용 단계 연결(app 합의 후), `-x`·`.x`·`<<<->>>` 화면 확인
