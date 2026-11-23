# 2026-11-23 Node 포함 Windows 실행 묶음

- 브랜치: `feat/parser/windows-package` / 작성: MeatYogurtSoup / 기록: 09:53

## 변경

- `scripts/package-windows.mjs`에서 standalone 배포 ZIP, 해시를 확인한 Node v22.22.2, Mermaid 운영 의존성을 Windows ZIP으로 묶음.
- `packaging/windows/easy-uml.bat`과 `docs/parser/windows-package.md`에 실행 방법을 추가하고 `dist-package/`를 Git에서 제외함.
- Windows의 한글·공백 경로에서 ZIP 생성 완료. 묶음 브리지와 두 Node 실행 파일에서 예시 01·07의 결과가 기대 모델과 일치함. 개발 전용 패키지 17개 제외를 확인함.
- Windows JDK 11 Maven 검사 통과. umlet-elements 114건, umlet-swing 6건, umlet-standalone 274건(건너뜀 1건), 실패·오류 0건. SpotBugs 발견 0건.

## 남은 일

- Linux에서 패키징을 확인하고 Windows에서 GUI 체크리스트를 실행함.
