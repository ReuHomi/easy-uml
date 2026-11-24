<p align="center">
  <img src="docs/images/logo.png" alt="easy-uml 로고" width="160">
</p>

# easy-uml

Mermaid 코드로 그리고, 캔버스에서 손으로 다듬는 UML 도구입니다.

- **코드 → 그림:** 왼쪽 코드창에 Mermaid 클래스·시퀀스 다이어그램을 쓰면 오른쪽 캔버스에 바로 그려집니다.
- **그림 → 코드:** 캔버스에서 상자를 옮기면 그 위치가 코드에 `%% @layout 이름 x y` 주석으로 적힙니다. 연결선은 상자를 따라옵니다. 상자 크기·글자 크기·클래스 색, 연결선 꺾임도 `%% @size`, `%% @font`, `style`, `%% @route` 줄로 적힙니다.
- **저장·내보내기:** 코드 한 파일(`.mmd`)만 저장하면 다시 열었을 때 같은 자리에 그려집니다. 그림은 PNG·JPG로 내보냅니다.
- **오프라인:** 인터넷 없이 내 컴퓨터에서 돌아갑니다.

<!-- 화면 캡처(코드창 + 캔버스)를 여기에 넣는다 -->

## 예시

```mermaid
classDiagram
  %% @layout Animal 20 20
  class Animal {
    +String name
    +makeSound() void
  }
  class Dog
  Animal <|-- Dog
```

```mermaid
sequenceDiagram
  participant A as 사용자
  participant B as 서버
  A->>+B: 로그인
  alt 성공
    B-->>A: 토큰
  else 실패
    B-->>A: 오류
  end
  deactivate B
```

## 실행

| 필요한 것 | 버전 |
| --- | --- |
| Java | 11 이상 |
| Node.js | 22.22.2 이상의 22.x, 또는 24.15.0 이상 (Mermaid 해석에 씀) |

```
cd mermaid-bridge && npm ci && npm run build:grammar && cd ..
mvn -B -pl umlet-standalone -am clean install -P checks
```

<!-- 설치판(Node 동봉)이 나오면 "내려받아 실행" 방법으로 바꾼다 -->

## 지원 범위

| 다이어그램 | 그리는 것 |
| --- | --- |
| 클래스 | 클래스·멤버·제네릭·annotation, 관계 전부(상속·구현·합성·집약·연관·의존·lollipop), 다중성·라벨, namespace, 색(`style`, `classDef`) |
| 시퀀스 | 참여자·actor, 메시지 화살표 전부, 활성 막대, 묶음(`loop`·`alt`·`opt`·`par`·`critical`·`break`), note |

알려진 한계: 캔버스에서 바꾼 상자 위치·크기·글자 크기, 클래스 색, 클래스 연결선의 꺾임·끝점은 코드(`%% @layout`, `%% @size`, `%% @font`, `style`, `%% @route`)에 바로 적혀 `.mmd`에 저장됩니다. 글 내용, 관계선·메시지의 글자 크기·색, 시퀀스 참여자 색, 시퀀스 메시지 위치는 아직 저장되지 않습니다. 필요하면 UMLet 형식(`.uxf`)으로 따로 저장합니다.

## 구조

| 영역 | 하는 일 | 위치 |
| --- | --- | --- |
| parser | Mermaid 코드 → 모델 JSON (Mermaid 12 문법 파일에 위치 정보만 더함) | `mermaid-bridge/`, `com.easyuml.parser` |
| class | 클래스 모델 → 캔버스 요소 | `com.easyuml.classdiagram` |
| sequence | 시퀀스 모델 → 캔버스 요소 | `com.easyuml.sequence` |
| sync | 배치 주석 읽기·쓰기, 캔버스 이동 → 코드 | `com.easyuml.sync` |
| app | 화면, 캔버스 반영, 저장·내보내기 | `com.easyuml.app` |

- 처음 온 사람: [`docs/ONBOARDING.md`](docs/ONBOARDING.md)
- 전체 구조와 현황: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)
- 작업 규칙: [`AGENTS.md`](AGENTS.md)
- 영역 사이의 약속: [`docs/contracts/`](docs/contracts/)

## 만든 사람

단국대학교 2026-2 소프트웨어공학(최동빈 교수) 3팀

## 라이선스와 출처

이 프로젝트는 [UMLet](https://github.com/umlet/umlet)(GPL v3)을 바탕으로 만들었고, 같은 GPL v3를 따릅니다(`LICENCE.txt`). Mermaid 문법 파일은 [Mermaid](https://github.com/mermaid-js/mermaid)(MIT) 12.0.0에서 가져와 고쳤습니다.

UMLet 원본 README는 `docs/umlet-original-README.md`에 있습니다.
