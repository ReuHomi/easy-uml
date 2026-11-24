# 2026-11-24 저장 메뉴와 Windows 실행 묶음

- 브랜치: `fix/app/save-menu-packaging` / 작성: MeatYogurtSoup / 기록: 19:42

## 변경
- `MenuBuilder`, `DiagramPopupMenu`: 이슈 #61의 저장 형식 혼동을 줄이기 위해 MMD·UXF를 메뉴 이름에 표시하고 UXF는 기존 저장 대화창만 사용함.
- `scripts/package-windows.mjs`, `easy-uml.bat`: 이슈 #61에 따라 Java 설치 없이 실행하도록 `jlink` 런타임을 Windows ZIP에 포함하고 배치 파일에서 직접 실행함.
- `docs/parser/windows-package.md`: 전체 압축 풀기 안내와 공개 배포 전 확인 항목을 추가함.

## 남은 일
- `mermaid-bridge`에서 `npm audit --omit=dev` 결과 취약점 8건(높음 6건, 낮음 2건; `undici`, `lodash-es` 등) 확인. 이 변경에서는 의존성을 갱신하지 않음. 공개 배포 전 다시 검사하고 업데이트 및 회귀 확인 여부를 정함.
