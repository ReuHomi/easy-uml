# 2026-11-23 캔버스 크기·클래스 색·글자 크기 → 코드 (#45 1단계)

- 브랜치: `feat/sync/size-color-font` / 작성: 김은솔 / 기록: 20:55

## 변경
- 약속 `layout-comment.md` 7절: `%% @size`, `%% @font`, 클래스 `style` 되쓰기 규칙 추가(뜻 바꾸지 않는 추가)
- sync: `BoxComments`, `ClassStyles`, `CanvasStyles`, `BoxLook` 추가. 사용법 `docs/sync/canvas-styles.md`
- class(영역 밖): `ClassDiagramConverter.convert`에 sizes·fonts 인자, `ScaledTextMeasurer`, `BoxSizer`가 `fontsize=` 줄 무시, `ColorText` CSS 회색 이름 → UMLet 이름
- sequence(영역 밖): `SequenceDiagramConverter.convert`에 머리 상자 sizes·fonts 인자
- app(영역 밖): `DiagramApplier.reportStyles`·`stylesToPin`·`rememberStyled`, `CodeEditorPanel.onBoxesRestyled`, 저장 때 꾸밈 기록, `hasCanvasOnlyEdits`에서 코드에 적은 꾸밈 제외. `umlet-swing` `Controller.addCommandListener`
- 테스트 50건 추가(sync 31, class 9, sequence 4, app 6). `SaveAndReopenTest` 1건 수정. `README.md` 한계 설명 갱신

## 남은 일
- 실제 화면에서 마우스로 크기 끌기 추가 확인
- 참여자 색 형식, 관계선·메시지 글자 크기·색, 선 꺾임(2단계), 글 내용(3단계)

## 결정
- 상자 크기 == max(`@size`, 필요 크기). 코드만으로 그림이 정해져 저장 → 다시 열기가 같음
- 색 결과를 `ClassColors.resolve`로 다시 계산해 확인. 뒤 `classDef`에 가려지면 새 `style` 줄, 못 적으면 캔버스에만 있는 편집으로 남김
- 메뉴 편집은 `Controller` 명령 알림으로 감지. 마우스를 누르는 동안은 건너뛰고 놓을 때 한 번 기록
- 영역별로 나누지 않고 한 PR로 올림. 형식·그리기·화면 연결이 함께 있어야 동작을 확인할 수 있음
