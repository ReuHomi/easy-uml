# 2026-11-17 시퀀스 변환·배치 구현

- 브랜치: `feat/sequence/converter` / 작성: 김재웅 / 기록: 16:30

## 변경
- `com.easyuml.sequence`: `SequenceDiagramConverter.convert`(다른 영역이 부르는 공개 함수), 머리 상자 글·크기, 배치, 메시지 경로, 이스케이프. 결과 `SequenceLayout`
- 테스트 4개 파일 31건: 예시 06·07 기준 값, 다시 맞추기, sync 주석 고정 위치, UMLet 붙음·따라옴, UMLet 해석
- `docs/sequence/design.md`: #12 리뷰 반영(parser 타입 이름, Requires `model != null`, 9절 맨 앞 새 참여자·겹침), 고정 위치 정수, class 공용 타입
- `docs/ARCHITECTURE.md`: sequence 절과 현황
- 영역 밖 수정: `com.easyuml.classdiagram.ElementSpec` 주석의 key 목록에 시퀀스 key 추가(2줄)

## 남은 일
- 캔버스 반영(`DiagramApplier`, app), 통합 테스트에 시퀀스 경로 추가(parser)
- 활성 막대·블록·note 그리기

## 결정
- `ElementSpec`·`TextMeasurer`는 class 것을 씀. app의 `DiagramApplier` 하나로 class·sequence 결과를 함께 적용하기 위함
- UMLet은 `<<`·`>>`만 `\` 이스케이프 지원. `키=`·`//`·`--` 줄은 앞 공백, 서식 문자로 감싼 줄은 뒤 공백으로 막음
- UMLet 요소 테스트는 `ComponentSwing` 대신 화면 없는 `HeadlessComponent` 사용
