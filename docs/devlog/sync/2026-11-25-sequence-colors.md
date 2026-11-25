# 2026-11-25 시퀀스 요소 색 저장 (`%% @style`)

- 브랜치: `fix/sync/sequence-colors` / 작성: MeatYogurtSoup / 기록: 01:35

## 변경
- 약속 `layout-comment.md` 9절 추가(뜻 바꾸지 않는 추가): `%% @style <대상> fill:<색>,stroke:<색>`, 대상 표, 번호 규칙, 한계
- sync: `SequenceStyles` 추가(읽기·쓰기·대상↔key·변경 비교). `CanvasStyles`에 `sequenceChanges`·`syncedColors`·시퀀스 쓰기 분기 추가
- sequence(영역 밖): `SequenceDiagramConverter.convert` 7인자 형태(요소 key → bg·fg), `PanelText.withColors`
- app(영역 밖): `DiagramApplier`가 `@style`을 읽어 그리고, 바뀐 색을 `reportStyles`·저장 때 코드에 적고, 적은 색을 닫기 경고에서 뺌
- 문서: `docs/sync/canvas-styles.md` 한계 두 줄, `docs/sequence/design.md` 한 줄
- 테스트 35건 추가: `SequenceStylesTest` 20, `SequenceColorsPipelineTest` 6, `SequenceColorsToCodeTest` 9. 빌드 결과 standalone 422건, 실패·건너뜀 0

## 남은 일
- 실제 화면(Windows 노트북)에서 서버 머리 상자·메모·alt 틀 색, 저장·다시 열기, PNG 내보내기 확인
- 낡은 문장 정리: `README.md`, `canvas-styles.md` 한계 첫 줄, `layout-comment.md` 7절 마지막 항목, `ARCHITECTURE.md` sync 현황이 아직 "시퀀스 색은 적지 않는다"로 읽힌다

## 결정
- 색 넣는 자리는 클래스와 같이 변환기. 색은 크기·위치를 바꾸지 않으므로 인자 하나만 더하고 기존 6인자 `convert`는 그대로 위임
- 번호는 변환기 key의 번호(문장 목록 위치) 그대로. 같은 종류 안의 순서가 아니다
- 변환기가 정한 색(몸통 회색, 활성 막대·메모 흰색)을 "기본"으로 되돌리면 코드에서 뺄 값이 없어 캔버스에만 있는 편집으로 남김
- 메시지·구분선은 `stroke`만 적용. 배경은 그려지지 않음(코드 읽기로 확인, 화면 확인은 남음)
- 메시지 선 꺾임은 저장하지 않음(팀 결정, UML 시퀀스 메시지는 수평이 원칙)
