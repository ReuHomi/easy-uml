# easy-uml 아키텍처

> 최초 작성: 2026-09-30 / 최종 갱신: 2026-09-30

## 1. 개요

Mermaid 문법 코드 ↔ UMLet 캔버스 쌍방향 UML 편집기. 규칙과 맥락은 `AGENTS.md` 참고.

## 2. 전체 흐름

```
코드창(app) → parser → 모델 JSON(+위치) → class / sequence → UMLet 요소 → 캔버스(app)
캔버스 편집 → sync → 코드창(주석·코드 갱신)
```

## 3. 영역별 구조

### parser
미작성

### class
미작성

### sequence
미작성

### sync
미작성

### app
미작성

## 4. 약속 목록

| 약속 | 파일 | 정하는 영역 | 쓰는 영역 | 상태 |
| --- | --- | --- | --- | --- |
| 모델 JSON 형식 | `docs/contracts/model-json.md` | parser | class, sequence, sync | 미구현 |
| 요소 짝짓기(ID) 규칙 | `docs/contracts/id-rule.md` | class, sync | class, sequence, sync | 미구현 |
| 배치 정보 주석 형식 | `docs/contracts/layout-comment.md` | sync | class, sequence, app | 미구현 |
| 파서 호출 시점·오류 표시 | `docs/contracts/parser-invocation.md` | app, parser | parser, app | 미구현 |

## 5. 의존성

| 이름 | 버전 | 쓰는 영역 | 이유 |
| --- | --- | --- | --- |
| UMLet (upstream) | master, 가져온 시점의 마지막 커밋 | 전체 | 기반 코드 |

## 6. 현황

| 기능 | 영역 | 상태 | 비고 |
| --- | --- | --- | --- |
| UMLet 원본 가져오기 | repo | 완료 | 파일 수정 없음 |
| 웹·VS Code·Eclipse 모듈 제거 | app | 미구현 | 팀 합의 완료 |
| 코드창 + 캔버스 화면 | app | 미구현 | |
| Mermaid 클래스 문법 위치 출력 | parser | 미구현 | 실험으로 가능성 확인 |
| Mermaid 시퀀스 문법 위치 출력 | parser | 미구현 | 미실험 |
| 모델 → 클래스 상자·연결선 | class | 미구현 | |
| 모델 → 시퀀스 요소 | sequence | 미구현 | 표현 방식 미정 |
| 캔버스 편집 → 코드 반영 | sync | 미구현 | 구조 편집 범위 미정 |
| 저장·불러오기 | app | 미구현 | 저장 형식 미정 |
| PNG·JPG 내보내기 | app | 미구현 | UMLet 기능 재사용 |
