# 2026-11-26 #105 B7: 설정 모양의 멤버·라벨 글

- 브랜치: `fix/class/105-b7-setting-like-text` / 작성: Claude / 기록: 16:05

## 변경
- `PanelText.guardSetting`: `키=`·`//`·`--`로 시작하는 줄 앞에 공백. UMLet은 이 경우 이스케이프가 없고 줄을 trim하지 않음
- `PanelText.guardFormat`: 양끝이 같은 서식 문자(`_ * /`)인 글 끝에 공백. `analyzeFormatLabels`가 떼지 않음
- `memberLine`·`nameLine`에 적용, 관계 라벨용 `labelLine` 추가. `RelationTextBuilder`가 사용
- `UmletTextTest` 추가: 진짜 UMLet `Class`·`Relation` 요소로 3건(멤버 `bg=#ff0000`, 라벨 `lt=..`, 클래스 라벨 `*A*`) 확인. 수정 전 3건 실패 확인

## 남은 일
- 없음

## 결정
- sequence 영역 `PanelText.escapeLine`과 같은 규칙(앞 공백, 끝 공백). 영역 간 의존을 만들지 않으려고 class 안에 따로 둠

## 문제
- Maven 저장소 접근 불가, JavaCC 생성 코드 없음 → 생성 클래스 빈 껍데기(커밋하지 않음)로 `javac` 컴파일, classdiagram·sync 색 110건 통과 → CI에서 확인 필요
