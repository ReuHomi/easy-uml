# 2026-11-24 연결선 편집 결함 수정 (#61)

- 브랜치: `fix/app/route-edit-regressions` / 작성: MeatYogurtSoup / 기록: 20:22

## 변경
- `DiagramApplier`: `%% @route`를 쓰지 않아도 떨어진 끝점을 상자에 다시 붙임. 꺾임점과 되돌리기 기록은 유지함.
- `DiagramApplier`: 같은 ID의 클래스 연결선을 다시 그릴 때 `fontsize=`를 유지함. `.mmd`에는 쓰지 않고 닫기 경고는 유지함.
- `RelationRoutesToCodeTest`: 끝점 재부착·저장 후 다시 열기와 다른 선을 꺾은 뒤 글자 크기 유지 검증.

## 남은 일
- 연결선의 색 등 `fontsize=` 외의 캔버스 전용 설정은 다시 그리면 사라짐.
