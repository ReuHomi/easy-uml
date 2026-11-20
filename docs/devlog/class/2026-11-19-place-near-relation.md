# 2026-11-19 새 클래스를 관계 근처 빈 칸에 두기

- 브랜치: `feat/class/place-near-relation` / 작성: Claude / 기록: 22:00

## 변경
- `ClassDiagramConverter`: 새 클래스 자리를 `relatedBox`(붙일 상자), `besideRelated`(direction 다음 쪽), `firstFree`(한 방향으로 밀어 첫 빈 칸)로 계산. `convert` Ensures 보강
- `ClassDiagramConverterTest`: 옛 "늘 오른쪽 열" 테스트를 관계 상자 아래 규칙으로 바꾸고 5건 추가(열 + 짝 끌어오기, 겹침 없음 2경우, direction 4방향, 장애물 건너뛰기, 붙일 상자 고르기)
- `docs/class/design.md` 9절: 새 클래스 자리 규칙 표
- `docs/ARCHITECTURE.md` class 절: 배치 설명, 현황 줄(캔버스 반영은 #33으로 끝남)

## 남은 일
- 실제 화면에서 모양 확인(글꼴 실측 크기, 확대 배율)
- 고정 위치 상자와 처음 배치 상자의 겹침(convert Ensures 괄호)은 그대로. 필요하면 같은 `firstFree`로 처리 검토

## 결정
- 밀기 방향을 하나로 고정. 2차원 탐색보다 결과 예측이 쉽고 늘 끝남(장애물 수 + 1번 안에 멈춤)
- 간격은 층 사이 80, 층 안 60으로 처음 배치(8절)와 같은 값 사용

## 문제
- Maven 저장소 접근 불가 → JUnit 4.13.2와 `umlet-elements` 소스로 `javac` 직접 컴파일, class·sync 80건과 parser·sequence 49건 통과 → CI에서 다시 확인 필요
