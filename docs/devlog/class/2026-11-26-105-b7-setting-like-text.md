# 2026-11-26 #105 B7: 설정 모양의 멤버·라벨 글

- 브랜치: `fix/class/105-b7-setting-like-text` / 작성: Claude / 기록: 16:05, 2026-12-01 23:58 다시 씀(리뷰 반영, main 위로 다시 쌓음)

## 변경
- `StringStyle.TEXT_GUARD`(U+200B) 추가. `analyzeFormatLabels`가 서식을 뗀 뒤 양끝 보호 표시를 지움(`removeGuard`). `umlet-elements` 수정
- `PanelText.isDirective`: `키=`, `//`, 구분선(`-`, `--`, `-.`, `-..`), `{innerclass`, `innerclass}`
- `PanelText.guardedLine(wrap, body)`: 줄이 지시문이거나 body 양끝이 서식이면 wrap 안쪽에 보호 표시. `memberLine`·`nameLine`이 사용
- `PanelText.guardedLabelLine`: 관계 라벨의 `< `, ` >`, ` ^`, ` v` 쪽에도 보호 표시. `labelLine`이 사용
- `nameLine`·`labelLine`: 여러 줄 라벨을 줄마다 처리. 이름은 줄마다 굵게(이전에는 첫 줄 앞·끝 줄 뒤에만 `*`)
- `UmletTextTest`: 진짜 `Class`·`Relation` 요소, trim 없이 비교. 리뷰의 경우 전부와 문법이 만든 설정(색, 구분선, `lt=`). `StringStyleGuardTest` 추가

## 남은 일
- `umlet-elements` 변경에 담당 2명 이상 승인(AGENTS.md 2절)
- sequence `PanelText.escapeLine`도 앞 공백 방식. 같은 보호 표시로 바꿀지는 sequence 담당 판단

## 결정
- 앞·끝 공백 대신 보호 표시. 공백은 그려져 멤버가 들여 쓰이고 라벨 위치가 바뀜(리뷰 측정 70.46px → 74.35px)
- UMLet 표기는 모두 줄 양끝을 보므로 양끝 표시 하나로 막힘. 글을 그리고 재는 길(`TextPrintFacet`, `DrawHandler.print·textWidth`, `TextSplitter`)이 모두 `analyzeFormatLabels`를 지남
- U+200B는 지우지 않는 경로가 남아도 보이지 않음. 사용자 글 가운데의 U+200B는 지우지 않음
- 관계 양끝 글(`m1=`, `m2=`)의 서식은 범위 밖

## 문제
- Maven 저장소 접근 불가 → JavaCC 생성 클래스 빈 껍데기(커밋하지 않음)로 `javac` 컴파일. classdiagram·sync·sequence·parser 331건 통과(수정 전 322건). app 테스트는 Mockito·umlet-swing이 없어 CI에서 확인
