# 2026-11-24 연결선 전경색 재그리기 보존

- 브랜치: `fix/app/relation-color-preservation` / 작성: 최정빈 / 기록: 22:35

## 변경
- `DiagramApplier`: 같은 관계 ID의 `fg=`를 새 요소에 이어줌. 코드에 색을 적지 않으며 닫기 경고 기준은 색을 붙이기 전 값으로 유지함.
- `RelationRoutesToCodeTest`: 다른 선 꺾기·자동 경로 복귀 뒤 색 유지, 저장·닫기 경고, MMD 재열기의 기존 기본색, 관계 ID가 바뀐 선에 색을 옮기지 않는 동작을 검증함.
- 수정 전 첫 재현 테스트에서 `red` 대신 `null`로 실패함. 수정 후 연결선 통합 테스트 11건, 전체 Maven `clean install -P checks` 489건 통과(실패·오류·건너뜀 0건). SpotBugs·Java 8 API 검사 통과. Mac에서는 headless·Byte Buddy 시작 에이전트를 사용함.

## 남은 일
- 실제 화면 마우스 조작 검수는 별도 추적함. 다른 캔버스 전용 설정과 MMD 색 저장은 이번 변경 범위 밖임.
