# 2026-11-15 색 우선순위를 Mermaid 처리 순서대로 고침

- 브랜치: `fix/class/style-order` / 작성: Claude / 기록: 15:58

## 변경
- `ClassColors.resolve`: 문장을 코드 순서대로 처리. `classDef`는 그 시점에 `cssClass` 표시가 있는 클래스에만 적용, 같은 이름 `classDef`는 합침, 속성마다 마지막 값
- `PanelBuilderExamplesTest`: 예시 04의 `Duck` 기대값을 색 없음으로 바꿈. 순서별 경우 4건으로 교체(총 11건)
- `docs/class/design.md` 5절: 우선순위 규칙과 근거

## 결정
- PR #20 리뷰 지적이 맞음. 11.16에서 `classDef` 색이 안 보인 이유는 버그가 아니라 처리 순서였음. `classDef`가 `cssClass`보다 먼저 나오면 적용되지 않음(`ClassDB.defineClass`가 정의 시점에 이미 표시된 클래스에만 덧붙임)
- `style`이 늘 이긴다는 #20의 결론은 틀림. `style`과 `classDef` 중 나중 문장이 이김. 실제 렌더링 7가지 경우와 결과가 같음
- 예시 04(`classDef` 다음 `cssClass`)는 Mermaid에서 `Duck`에 색이 없으므로 우리도 색을 붙이지 않음

## 남은 일
- 고정 버전 12.0.0으로 같은 경우를 다시 그려 확인(작업 환경에서 npm을 쓸 수 없어 못 함). 바뀌었다면 이 규칙과 테스트를 고침
- `class Dog:::warm` 줄임 표기는 모델에 표시가 없어 아직 색이 붙지 않음. parser에 확인 필요
