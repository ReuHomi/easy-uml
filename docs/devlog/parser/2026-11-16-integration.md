# 2026-11-16 통합 테스트 틀: 글 → 진짜 파서 → 클래스 변환

- 브랜치: `test/parser/integration` / 작성: ReuHomi / 기록: 07:20

## 변경
- `umlet-standalone/src/test/java/com/easyuml/parser/integration/PipelineSupport.java`: 도우미(`nodeReady`, `draw`, `fixedPositions`, `keys`, `boundsOf`, 글꼴에 흔들리지 않는 `MEASURER`)
- `.../integration/ClassPipelineTest.java`: 9건. 예시 클래스 글의 key 짝, 글 A 해석·변환, 결정성, 다시 맞추기, 배치 주석 → 고정 위치, 상자 이동 한 바퀴, 색 전달, 오류 위치, 클래스 50개 3초
- `docs/parser/integration-tests.md`: 확인하는 것, 요구사항(R1~R20)과 테스트의 대응표, 테스트를 더하는 방법
- `docs/ARCHITECTURE.md` parser 절: 통합 테스트 줄과 현황 줄 추가
- 빌드(-P checks, JDK 11): umlet-standalone 테스트 99 → 108, 실패 0, 건너뜀 0. 제품 코드 변경 없음

## 결정
- `fixedPositions`에서 같은 이름이 여러 번이면 첫 줄이 이김. `layout-comment.md` 4절 기준. 이 함수는 sync의 읽기 함수가 생기면 지움
- `locateBridgeDirectory()`가 패키지 전용이라 `PipelineSupport`가 같은 조건(`easyuml.bridge.dir`, 위쪽 폴더의 `mermaid-bridge/src/main.mjs`)으로 직접 찾음

## 남은 일
- sequence 변환이 들어오면 `SequencePipelineTest` 추가
- sync의 읽기·쓰기 함수가 들어오면 `fixedPositions`와 `movedBoxRoundTripThroughComment`의 주석 줄 붙이기를 교체
- app: CI에서 `npm ci`와 `npm run build:grammar` 뒤에 돌려야 이 테스트가 건너뛰어지지 않음
