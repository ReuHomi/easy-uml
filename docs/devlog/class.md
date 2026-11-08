# devlog: class

형식은 .agents/skills/devlog-writer/SKILL.md를 따른다.

## 2026-11-09 클래스 변환·배치 설계 초안

- 브랜치: `docs/class/conversion-design` / 작성: Claude / 기록: 01:25

### 변경
- `docs/class/design.md`: 모델 JSON → UMLet 클래스 상자·연결선 설계 초안. 패널 글, 색, 연결선 표기, 크기, 처음 배치, 다시 맞추기, 경로, 공개 함수, 테스트 계획
- `docs/ARCHITECTURE.md`: class 절 작성, 최종 갱신 날짜

### 결정
- 계산 4단계는 캔버스 접근 없는 함수, 캔버스 반영은 적용 단계 한 곳. AGENTS.md 5절 국소성
- 좌표는 확대 100%(grid 10) 기준 px. UMLet `.uxf`와 `Relation` 점 목록 저장 기준과 같음
- 처음 배치는 직접 구현한 계층형 배치. 의존성 추가 없음, 결과 결정적
- `style=autoresize` 대신 미리 크기 계산. 자동 크기 변경 시 연결선 끝점이 테두리에서 떨어짐
- 3자리 색을 6자리로 확장. `ColorOwn.java:41`의 `Integer.decode`가 `#f9f`를 `0x000f9f`로 해석

### 남은 일
- 열린 질문 4건(설계 14절) 팀 확인
- 영역 밖 요청 4건(설계 15절): parser Java 모델 형식, `id-rule.md`, `layout-comment.md` 좌표 기준, `DiagramApplier` 위치
