# grammar

Mermaid 12.0.0 문법 파일과 위치 출력 수정본을 둔다.

- upstream/: Mermaid 저장소 태그 mermaid@12.0.0의 원본. 고치지 않는다.
- patched/: upstream에 위치 출력 수정을 적용한 판. 빌드는 이 파일을 쓴다.
- patches/: upstream과 patched의 차이. Mermaid 버전을 올릴 때 새 원본에 다시 적용한다.

수정 원칙
- 문법 규칙은 고치지 않는다. 동작 코드에 yy.loc 호출만 더한다.
- 모든 호출은 yy.loc && yy.loc(...) 형태다. loc 함수가 없는 DB에서도 동작한다.
- 수정 줄 수: classDiagram 21줄, sequenceDiagram 7줄.
- namespace 안 클래스는 classStatements 규칙에서 class 위치를 보낸다(3줄).
- 줄임 표기 `class Dog:::warm`은 classStatement 규칙에서 `:::warm` 부분의 위치를 `cssClassInline`으로 보낸다(2줄).

수정본을 바꾸는 순서
1. patched/의 .jison을 고친다.
2. 저장소 루트에서 차이 파일을 다시 만든다.
   diff -u --label a/mermaid-bridge/grammar/patched/<이름>.jison --label b/mermaid-bridge/grammar/patched/<이름>.jison mermaid-bridge/grammar/upstream/<이름>.jison mermaid-bridge/grammar/patched/<이름>.jison > mermaid-bridge/grammar/patches/<이름>.diff
3. npm run check:patch와 npm test를 실행한다.
