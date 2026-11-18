# 2026-11-18 Mermaid 코드 캔버스 적용 연결

- 브랜치: `feat/app/mermaid-canvas-apply` / 작성: 최정빈 / 기록: 22:49

## 변경
- `CodeEditorPanel`, `StandaloneGUIBuilder`: 탭별 코드·상태 관리, `ParseService` 비동기 호출, 최신 결과만 EDT에서 적용.
- `DiagramApplier`: class·sequence 요소 생성·교체, 수동 요소와 이동 위치 보존. `ParseService` 요청별 콜백 추가.
- 검증: JDK 11 `mvn -B -pl umlet-standalone -am clean install -P checks` 성공. 전체 289 테스트, SpotBugs 오류 0. Node 브리지 테스트 47건 및 패치 검사 통과.

## 남은 일
- 실제 앱 실행 후 화면 배치 수동 검수. 저장·불러오기와 역방향 동기화는 후속 작업.

## 결정
- 탭별 상태와 요청 버전을 분리해 탭 전환·동일 문자열의 이전 파싱 결과가 다른 캔버스에 반영되지 않도록 처리.

## 문제
- JDK 25에서 SpotBugs가 class-file major 71을 처리하지 못함 → CI와 같은 JDK 11로 전체 검사 재실행 성공.
