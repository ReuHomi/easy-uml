# 2026-11-15 줄임 표기(:::) 색 적용과 styleName 칸

- 브랜치: `feat/parser/inline-style` / 작성: ReuHomi / 기록: 12:32

## 변경
- `docs/contracts/model-json.md` 4절: `styles`는 코드 순서, `styles` 항목에 `styleName` 칸(`cssClass`만 값, 그 밖은 `null`), 줄임 표기 규칙, 예시 11 행. 11절 변경 절차를 `AGENTS.md` 규칙 참조로 고침
- `docs/contracts/examples/11-class-inline-style.{mmd,json}` 추가. `04-class-extras.json`은 `styleName` 칸만 늘어남
- `mermaid-bridge/grammar/patched/classDiagram.jison`: `classStatement` 2줄에 `:::` 부분 위치 전달 추가. 수정 줄 수 19 → 21, 차이 파일과 `grammar/README.md` 갱신
- `mermaid-bridge/src/class.mjs`: 줄임 표기를 `kind: "cssClass"` 항목(`range`·`text`는 `:::이름` 부분)으로 넘기고, `styles`를 `range.start.offset` 순으로 정렬
- `StyleRule`: `styleName` 필드, 5칸 생성자, `getStyleName()`. 4칸 생성자는 `styleName`을 `null`로 두고 남김
- `ModelJsonTest`: 예시 수 조건을 9개 이상으로 바꾸고 테스트 2건 추가(예시 04, 예시 11)
- 검증: `npm run check:patch` 두 문법 OK. `npm test` 45 → 47건 통과. 빌드 명령 `-P checks` 통과, `umlet-standalone` 테스트 51 → 54건

## 영역 밖 수정 (class, `AGENTS.md` 3절 2번. 바뀐 줄 합계 15줄)
- `ClassColors.resolve`: 스타일 이름을 `rule.getStyleName()`에서 읽음. `null`이면 기존대로 원문 마지막 낱말. `tags`를 `LinkedHashMap`으로 바꿔 결과 키 순서를 고정
- `PanelBuilderExamplesTest`: 5칸 생성자로 만든 `cssClass` 항목 테스트 1건 추가(총 12건)

## 결정
- 원문을 그대로 `cssClass`로 넘기지 않고 `styleName` 칸을 더함. `ClassColors`가 마지막 낱말(`Dog:::warm`)을 스타일 이름으로 읽어 색이 붙지 않기 때문
- 줄임 표기의 `range`는 문장 전체가 아니라 `:::이름` 부분. 이 구간을 지우면 색 적용만 사라지고 클래스 선언은 남음

## 남은 일
- sync: 색을 지우는 편집을 만들 때 줄임 표기 항목은 `:::이름` 구간을 지움
- 알려진 차이: Mermaid는 아직 만들어지지 않은 클래스에 대한 `cssClass`·`style`을 무시함. 모델에 클래스가 생긴 시점 정보가 없어 재현하지 않음
- `docs/ARCHITECTURE.md` parser 절 `현황` 줄의 "약속 예시 10쌍 일치"는 이번에 고치지 않음
