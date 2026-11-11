# devlog: class

형식은 .agents/skills/devlog-writer/SKILL.md를 따른다.

## 2026-11-09 클래스 변환·배치 설계 초안

- 브랜치: `docs/class/conversion-design` / 작성: Claude / 기록: 01:25

### 변경
- `docs/class/design.md`: 모델 JSON → UMLet 클래스 상자·연결선 설계 초안. 패널 글, 색, 연결선 표기, 크기, 처음 배치, 다시 맞추기, 경로, 공개 함수, 테스트 계획
- `docs/ARCHITECTURE.md`: class 절 작성, 최종 갱신 날짜

### 결정
- 계산 4단계는 캔버스 접근 없는 함수, 캔버스 반영은 적용 단계 한 곳. AGENTS.md 5절 국소성
- 좌표는 확대 100%(grid 10) 기준 px. UMLet `.uxf`와 `Relation` 점 목록 저장 기준과 같음
- 처음 배치는 직접 구현한 계층형 배치. 의존성 추가 없음, 결과 결정적
- `style=autoresize` 대신 미리 크기 계산. 자동 크기 변경 시 연결선 끝점이 테두리에서 떨어짐
- 3자리 색을 6자리로 확장. `ColorOwn.java:41`의 `Integer.decode`가 `#f9f`를 `0x000f9f`로 해석

### 남은 일
- 열린 질문 4건(설계 14절) 팀 확인
- 영역 밖 요청 4건(설계 15절): parser Java 모델 형식, `id-rule.md`, `layout-comment.md` 좌표 기준, `DiagramApplier` 위치

## 2026-11-11 1단계 글 변환 함수

- 브랜치: `feat/class/text-builder` / 작성: Claude / 기록: 09:42

### 변경
- `umlet-standalone/src/main/java/com/easyuml/classdiagram/PanelText.java`: `<<`·`>>` 이스케이프, 제네릭 `~T~` → `<T>`(중첩 지원), 멤버 줄(`$` 밑줄, `*` 기울임), 굵은 이름 줄, 표시 줄
- `umlet-standalone/src/main/java/com/easyuml/classdiagram/ColorText.java`: 3자리 색 → 6자리, `fill`·`stroke` → `bg=`·`fg=`
- `umlet-standalone/src/main/java/com/easyuml/classdiagram/RelationNotation.java`: `fromEnd`·`toEnd`·`line` → `lt=` 값
- `umlet-standalone/src/test/java/com/easyuml/classdiagram/*Test.java`: 위 세 클래스 JUnit 16개
- `docs/ARCHITECTURE.md`: class 절 코드 위치

### 결정
- parser Java 모델이 아직 없어서 모델 없이 문자열만 받는 함수부터 만듦. `ClassTextBuilder`는 모델이 들어온 뒤 이 함수들을 묶어 만든다
- 위치는 `umlet-standalone`. 이후 `DiagramApplier`가 `ElementFactorySwing`을 쓰고, app의 `com.easyuml.app`도 같은 모듈에 있음
- 이스케이프 테스트는 UMLet 실제 `StringStyle.replaceNotEscaped`, 색 테스트는 실제 `ColorOwn`으로 확인. 패널 글이 화면에 원문대로 보이는지를 직접 봄
- 제네릭 닫힘 판단: 열린 괄호가 있고 다음 글자가 식별자 시작이 아니면(`~`, 공백, 끝, `,` 등) 닫힘. `List~List~int~~`, `Map~K, V~` 모두 맞음

### 문제
- 이 환경은 Maven 저장소에 접속할 수 없어 `mvn test`를 못 돌림 → JUnit 4.13.2 jar와 `umlet-elements` 소스를 직접 `javac --release 8`로 컴파일해 16개 통과 확인 → CI의 `mvn` 결과로 다시 확인 필요

### 남은 일
- `*`·`_`·`/`로 감싸인 사용자 줄, `키=값`·`--`·`//` 줄의 서식 보호(설계 4절)
- parser Java 모델 PR 이후 `ClassTextBuilder`(클래스 → 패널 글), `RelationTextBuilder`(관계 → `lt`·`m1`·`m2`·라벨), `style`·`classDef`·`cssClass` 문장에서 속성 부분 떼기
