# 2026-11-16 배치 주석 읽기·쓰기

- 브랜치: `feat/sync/layout-comments` / 작성: 조성준 / 기록: 18:00

## 변경
- `LayoutComments.java`: 주석 목록·원문에서 이름별 위치 읽기, 이동한 상자 주석 갱신·추가
- `LayoutCommentsTest.java`: 중복 첫 줄 우선, 형식 검사, 원문 보존, 삽입 위치, 읽기·쓰기 왕복 검증
- `docs/sync/layout-comments.md`: 공개 함수 입력·출력, 사용법, 호출 조건 기록
- `docs/ARCHITECTURE.md`: sync 구조와 구현 현황 갱신

## 남은 일
- JDK 11 Maven 빌드와 테스트 실행
- parser 담당에게 `PipelineSupport.fixedPositions` 대역 교체 요청
- app 담당과 이동 이벤트·코드창 갱신 연결

## 결정
- 기존 계약 유지. 현재 모델에 없는 이름은 읽기 결과에 보존하고 소비자가 적용 대상만 조회
- 좌표는 UMLet Point에 맞춰 Java int 범위를 호출 조건으로 명시
