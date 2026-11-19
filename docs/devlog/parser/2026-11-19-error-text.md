## 2026-11-19 — 코드창 오류 문구 한국어 안내

> 기록 시각: 19:55

### 구현 내역

- `ErrorText.forUser`에서 오류 종류에 따라 상태 줄 문구를 만든다. 문법 오류에는 1부터 세는 줄·칸과 원문 조각, 문법에서 허용하는 낱말의 안내를 표시한다.
- `CodeEditorPanel`은 해석 결과를 만든 원문과 첫 오류를 `ErrorText`에 넘긴다. 파서 호출 약속 4절과 아키텍처의 parser 절에 화면 문구를 만드는 위치를 기록했다.
- JDK 11에서 `mvn -B -pl umlet-standalone -am clean install -P checks`를 통과했다. Standalone 테스트 178건에 `ErrorTextTest` 8건과 Node 파서 테스트 5건이 포함되며 실패·오류·건너뜀은 0건이다.
- 실제 Node 파서로 예시 `08-error-class`를 해석했을 때 `CodeEditorPanel`의 상태 줄에 기대한 한국어 문구가 들어오는 것을 확인했다.

### 구현 방법

`SourceRange.textOf`로 문제가 된 원문을 가져온다. 기대 낱말을 화면용 표현으로 바꾼 뒤 중복을 제거하고, 먼저 나온 세 표현까지 안내한다.
