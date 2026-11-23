# Windows 실행 묶음

## 만드는 법

저장소 루트에서 실행한다. 빌드에 Node v22.22.2 이상 v23 미만, npm, JDK 11(`jar` 명령 포함), Maven이 필요하다. Windows에서는 `tar.exe`, Linux에서는 `unzip`, macOS에서는 `unzip` 또는 `tar`를 사용한다. 세 번째 명령은 Windows용 묶음을 만든다.

```sh
cd mermaid-bridge && npm ci && npm run build:grammar && cd ..
mvn -B -pl umlet-standalone -am clean install -P checks
node scripts/package-windows.mjs
```

위 명령은 POSIX 셸, Windows 명령 프롬프트 또는 PowerShell 7에서 실행할 수 있다. Node 공식 배포 ZIP을 이미 가지고 있으면 마지막 명령에 `--node-zip "경로"`를 붙인다. 스크립트는 두 경우 모두 공식 `SHASUMS256.txt`와 SHA-256을 비교한다. 해시 목록을 받을 수 없으면 계산값을 출력하고 스크립트에 기록된 공식 값과 비교한다.

## 쓰는 법

1. Windows x64 PC에서 Java 11 이상이 설치되어 있고 명령 프롬프트에서 `java -version`이 동작하는지 확인한다.
2. `easy-uml-win.zip`의 압축을 모두 푼다.
3. `easy-uml-win` 폴더의 `easy-uml.bat`를 더블클릭한다.
4. 실행 오류를 확인하려면 `easy-uml-debug.bat`를 더블클릭한다.

## 묶음 구조

| 경로 | 내용 |
| --- | --- |
| `app/umlet.jar` | Maven이 만든 UMLet 시작 JAR |
| `app/lib/` | JAR 매니페스트에서 참조하는 라이브러리 |
| `app/img/`, `app/palettes/`, `app/custom_elements/` | UMLet 배포 리소스 |
| `node/node.exe` | Node v22.22.2 Windows x64 실행 파일 |
| `mermaid-bridge/` | `src/`, 컴파일된 문법 `dist/`, npm 설정·잠금 파일 및 운영용 `node_modules/` |
| `easy-uml.bat`, `easy-uml-debug.bat` | 일반 실행과 콘솔 출력이 남는 실행 |
| `LICENSE`, `README.txt` | 저장소의 `LICENCE.txt`와 실행 안내 |

Maven은 `umlet-standalone/target/`에 `umlet-standalone-15.2.0-SNAPSHOT.jar`와 `umlet-standalone-15.2.0-SNAPSHOT.zip`을 만든다. 배포 ZIP 안에는 `Umlet/umlet.jar`가 있다. `umlet-standalone/pom.xml`은 JAR 매니페스트에 시작 클래스 `com.baselet.standalone.MainStandalone`과 `lib/` 기준 클래스패스를 쓴다. `umlet-standalone/src/assembly/dep.xml`은 의존 JAR을 `Umlet/lib/`에 복사하고 `umlet-res`와 배포 리소스를 `Umlet/`에 푼다. 따라서 `java -jar app/umlet.jar`로 시작하며 라이브러리와 리소스의 상대 위치를 유지한다. `MainStandalone`은 인자 없이 시작하면 `StandaloneGUI`를 연다. 배치 파일은 `easyuml.node`와 `easyuml.bridge.dir`에 묶음 안의 절대 경로를 넘긴다.

`mermaid-bridge/package-lock.json`에서 Mermaid 12.0.0과 jsdom 30.1.1의 운영 의존성에는 운영체제·CPU 제한이나 설치 스크립트 표시가 없고, jsdom의 선택 피어인 `canvas`는 잠금 파일에 설치 항목이 없다. 스크립트는 `npm ci --omit=dev --ignore-scripts`로 별도 폴더에 설치하고, 운영 패키지에 네이티브 바이너리 파일이 있으면 중단한다. 운영 브리지에 `jison`은 필요하지 않다.

## 알려진 한계

- Windows x64 묶음이다. macOS용 실행 묶음은 제공하지 않는다.
- Java를 포함하지 않는다. 대상 PC의 PATH에서 Java 11 이상을 실행할 수 있어야 한다.
- 묶음을 만들 때 Maven·npm 의존성과 Node 배포 파일을 받는다. 만들어진 묶음은 Node를 따로 설치하지 않은 PC에서 인터넷 연결 없이 사용할 수 있다.

## Windows 확인 체크리스트

- [ ] 인터넷 연결과 별도 Node 설치 없이 한글·공백이 있는 경로에서 `easy-uml.bat`로 실행한다.
- [ ] Mermaid 클래스 또는 시퀀스 코드를 입력해 캔버스에 그려지는지 확인한다.
- [ ] 상자를 옮겨 연결선이 따라오고 코드에 `%% @layout` 줄이 갱신되는지 확인한다.
- [ ] `.mmd`로 저장하고 다시 열어 배치가 유지되는지 확인한다.
- [ ] PNG로 내보내고 저장한 이미지가 열리는지 확인한다.
