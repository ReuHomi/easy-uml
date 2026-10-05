# mermaid-bridge

## 목적

Mermaid 글을 해석하고, 해석 결과에 원문 위치를 붙여 넘기는 브리지다.
이 PR의 범위는 문법 수정과 그 검증이다.

## 폴더 구조

- `grammar/`: Mermaid 12.0.0 원본 문법, 위치 출력 수정본, 둘의 차이 파일. 자세한 내용은 `grammar/README.md`.
- `scripts/`: 문법 컴파일(`build-grammar.mjs`)과 차이 파일 점검(`check-patch.mjs`).
- `test/`: 공식 비교·위치·loc 없음 테스트와 도우미, 공식 문서 예제(`fixtures/`). `dist/`는 빌드 결과이며 커밋하지 않는다.

## 명령

- `npm install`: 의존성 설치. `npm run build:grammar`: 수정본 문법을 `dist/`의 파서로 컴파일.
- `npm run check:patch`: 원본 문법에 차이 파일을 적용한 결과가 수정본과 같은지 확인.
- `npm test`: 컴파일 후 `test/*.test.mjs` 실행.

## 필요한 Node 버전

`^22.22.2 || ^24.15.0 || >=26.0.0`

## 버전 고정 이유

수정본 문법은 mermaid 12.0.0의 ClassDB·SequenceDB와 짝을 이룬다. 그래서 mermaid, jsdom, jison의 버전을 정확히 고정한다.
mermaid 버전을 올릴 때는 `grammar/README.md`의 순서를 따른다.

## 다음 PR 범위

위치 보존 전처리, DB 연결, 위치 정리, 모델 JSON 변환.
