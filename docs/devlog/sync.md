# devlog: sync

형식은 .agents/skills/devlog-writer/SKILL.md를 따른다.

## 2026-11-10 배치 주석·짝짓기 약속 작성

- 브랜치: `docs/sync/layout-comment` / 작성: 조성 / 기록: 20:30

### 변경
- `docs/contracts/layout-comment.md`: `%% @layout <이름> <x> <y>` 형식, 좌표 기준(상자 왼쪽 위, 확대 100% 절대 px, 정수) 작성
- `docs/contracts/id-rule.md`: 클래스·참여자 ID `name`, 관계 ID 묶음 키 5칸 + 묶음 내 순번 작성
- `docs/ARCHITECTURE.md`: 약속 목록 표, 최종 갱신 날짜

### 결정
- 손으로 옮긴 상자만 기록. 처음 배치가 결정적이므로 주석 최소화
- 짝 없는 `@layout` 줄 자동 삭제 안 함. 입력 중 이름이 잠시 바뀌어도 위치 보존
- 크기·연결선 꺾임점·메시지 위치 미기록. class·sequence 설계 9절과 일치
- 시퀀스 참여자 기준점은 머리 상자 왼쪽 위. sequence 설계 3절과 일치
- 관계 화살표 방향 정규화 안 함. 관계 ID 사용처 없음, 한계로 기록

### 남은 일
- `LayoutComments` 읽기·쓰기 코드 PR (`umlet-standalone`, JUnit 4)
- 고정 위치 전달 타입을 class·sequence의 `Map<String, Point>`와 맞춤
- 예시 06 `%% @layout gap 40` 형식 불일치. parser·sequence에 확인 요청
