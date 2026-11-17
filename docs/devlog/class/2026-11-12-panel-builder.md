# 2026-11-12 클래스·연결선 패널 글 만들기

- 브랜치: `feat/class/panel-builder` / 작성: Claude / 기록: 15:10

## 변경
- `ClassTextBuilder`: `ClassNode` → 상자 패널 글(표시, 굵은 이름, field·method 칸, 색 줄)
- `RelationTextBuilder`: `Relation` → `lt=`·`m1=`·`m2=`·라벨. lollipop 쪽은 인터페이스 이름을 끝 글에 둠
- `ClassColors`: `style`·`classDef`·`cssClass` → 클래스별 `bg=`·`fg=`
- `PanelBuilderExamplesTest`: 예시 01·02·04·10을 `FakeMermaidParser`로 읽어 패널 글 확인(9건)
- `docs/class/design.md` 5절 색 우선순위 정정, `docs/ARCHITECTURE.md` class 현황 갱신

## 결정
- `style`이 `classDef`보다 늘 이김. 설계 초안의 "나중 문장이 이김"은 Mermaid 11.16 렌더링 결과(`style` 앞뒤 순서를 바꿔도 `style` 색)와 달라 고침
- 1단계에서 lollipop 관계도 패널 글은 만듦. 그릴지 말지(양쪽 다 lollipop 등)는 2단계 변환기에서 정함

## 남은 일
- 2단계: `BoxSizer`, `ClassLayouter`, `RelationRouter`, 공개 함수 `ClassDiagramConverter.convert`
- 사용자 글이 서식·설정 줄로 읽히는 경우의 보호(설계 4절)
- Mermaid 11.16 렌더링에서는 `classDef` 색이 클래스 다이어그램에 보이지 않음. 고정 버전 12.0.0에서 다시 확인 필요
