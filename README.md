# Java Study Coach — 정식 로드맵 V7 시제품

## 사용자 확정 로드맵과 실제 상태

| 버전 | 계획 | 실제 상태 |
| --- | --- | --- |
| V1 | 학습 AI·계획·진단 시험·기록 | 규칙 기반 계획·기록만 구현, 학습 AI/진단 미구현 |
| V2 | Java/Spring/DB 문제은행·인출 시험·자동 복습 | 9문제 객관식·이유 기록·복습 시제품 |
| V3 | RAG·공식 문서 학습 | 미구현. 개념 카드 9장은 공식 문서 RAG가 아님 |
| V4 | BFS 개념 연결·맞춤 심화 | 미구현. 과거 임시 V4인 오답노트는 별도 기능 |
| V5 | Multi-Agent 학습 회의·검증 | GPT 설명→Claude 비판→GPT 수정→Claude 재검토. 모델 자체 검토이지 독립 사실 검증 아님 |
| **V6** | **Java/SQL 실행·자동 채점** | **각 1문제, Docker 격리 실행·출력 비교, 기본 비활성화** |
| **V7** | **집중 관리·브라우저 확장** | **서버 저장 집중/일시정지/휴식·기록·통계, 선택적 Chrome MV3 사이트 차단 시제품** |
| V8 | 경험 축적·전략 개선·면접 | 미구현 |

이전 저장소의 V1~V5 이름은 정식 로드맵과 일치하지 않습니다. 부족한 V1/V3/V4를 완료했다고 표시하지 않습니다. 모든 기능은 로컬 단일 사용자용이며 인증이 없어 **인터넷에 공개 배포하지 마세요.**

## V7 집중 관리와 브라우저 확장 (시제품)

1. Java 21·Maven 3.9+로 `mvn test` 후 `mvn spring-boot:run`을 실행하고 `http://127.0.0.1:8080/focus.html`을 엽니다. V7 집중 관리는 Docker나 유료 AI 키 없이도 사용할 수 있습니다.
2. 목표(2~120자), 집중 5~120분, 휴식 1~30분을 지정하세요. 한 번에 한 세션만 실행하며 집중→휴식→완료, 집중 중 일시정지·재개, 휴식 건너뛰기, 중단을 지원합니다. 상태는 로컬 H2에 저장되어 페이지를 닫거나 서버를 재시작해도 시간 경과를 계산합니다. 서버가 오래 꺼져 있었다면 다음 조회 시 만료된 집중·휴식이 한꺼번에 완료 처리될 수 있습니다. **완료나 집중시간 통계는 설정 타이머의 경과이지 실제 집중·학습을 증명하지 않습니다.** 기존 홈의 25분 타이머는 별개이며 기록되지 않습니다.
3. Chrome 120+에서 `chrome://extensions` → 개발자 모드 → '압축해제된 확장 프로그램을 로드' → 프로젝트의 `focus-extension/` 폴더를 선택합니다. 확장 팝업에서 차단할 **일반 ASCII 도메인**(한 줄당 하나, 최대 20개)을 입력하고 '집중 중 방해 사이트 차단'을 체크한 뒤 저장합니다. **기본값은 OFF**이며, 차단할 도메인은 자동으로 미리 등록되지 않습니다.
4. 확장은 로컬 서버 `127.0.0.1:8080`의 현재 상태만 약 1분 간격으로 확인하고, 집중 단계에만 선택한 도메인과 하위 도메인의 **새 최상위 페이지 탐색**을 차단합니다. 팝업의 '지금 동기화'를 누르면 즉시 갱신됩니다. 휴식·일시정지·중단·서버 연결 오류에는 차단 규칙을 해제하도록 설계했습니다. 이미 열린 탭, 다른 브라우저/앱/기기, 별도 허용하지 않은 시크릿 모드는 제어하지 못합니다. Chrome 규칙 적용 자체가 실패하면 해제가 보장되지 않을 수 있으므로 팝업에서 차단을 끄거나 확장을 사용 중지하세요. 확장은 방문 기록·열린 탭·페이지 내용을 읽지 않고, 설정한 도메인·차단 스위치·마지막 동기화 상태만 브라우저 로컬 저장소에 보관합니다.

확장 구현 참고: [Chrome declarativeNetRequest](https://developer.chrome.com/docs/extensions/reference/api/declarativeNetRequest), [alarms](https://developer.chrome.com/docs/extensions/reference/api/alarms).

API: `GET /api/focus/current`, `POST /api/focus/sessions`, `POST /api/focus/sessions/{id}/pause|resume|skip-break|stop`, `GET /api/focus/history?limit=10`, `GET /api/focus/stats`. 기존 DB는 앱을 종료하고 파일을 백업한 뒤 업그레이드하세요. `focus_sessions` 테이블만 추가합니다. 서버는 루프백에 묶이지만 **인증이 없으므로 같은 PC의 다른 프로그램이 API에 접근할 수 있습니다.** 공개 서버로 사용하지 마세요.

CI는 집중 타이머 전이·재시작·요청 검증 테스트, 확장 프로그램의 도메인 검증/차단 상태 테스트, 기존 V6 실컨테이너 스모크 테스트를 실행합니다. **실제 Chrome에서 확장을 수동 설치·사용해 본 결과는 CI 테스트와 별개입니다.**

## V6 안전한 실행 준비

**기본값 OFF:** Docker 이미지가 없으면 서버에서 제출 코드를 실행하지 않습니다. Java·SQL 모두 **네트워크 차단, 읽기 전용 루트, 권한 축소, CPU/메모리/프로세스/시간 제한을 둔 일회용 컨테이너**에서만 평가합니다. 앱 데이터베이스나 Docker 소켓을 컨테이너에 마운트하지 않습니다. 격리가 완전한 보안 경계는 아니며 공개용 코드 채점기로 사용하면 안 됩니다. [Docker 실행 옵션](https://docs.docker.com/reference/cli/docker/container/run).

Java 21, Maven 3.9+, Docker Engine을 준비한 후 프로젝트 루트에서:

```bash
mvn test
mvn dependency:copy-dependencies -DincludeArtifactIds=h2 -DincludeScope=runtime -DoutputDirectory=grader-image/lib
docker build -t java-study-judge:0.6.0 grader-image
GRADER_SMOKE=true mvn -Dtest=DockerSandboxSmokeTest test
GRADER_ENABLED=true mvn spring-boot:run
```

Windows는 환경변수 설정을 사용 중인 셸 문법에 맞춰 변경하세요. **격리 이미지 빌드**는 JDK 기반 이미지를 다운로드할 수 있지만 **실행 컨테이너**는 이미지 자동 다운로드를 끄고 네트워크를 차단합니다. `grader-image/lib/`는 Git에서 제외됩니다. 루트리스 Docker 등 추가 방어를 권장합니다. 이미지/데몬 오류는 503을 반환하며 채점 실패로 기록하지 않습니다.

- 화면: `http://127.0.0.1:8080/grader.html`
- 문제: Java 표준 입력의 두 정수 합 출력(3테스트), SQL H2 `employees` 테이블의 부서별 집계(2데이터셋). SQL은 컨테이너 내부 임시 DB의 조회 권한만 있는 사용자로 실행합니다.
- API: `GET /api/grade/challenges`, `GET /api/grade/status`, `POST /api/grade/submissions` (`{"challengeId":601,"code":"public class Main { ... }"}`), `GET /api/grade/submissions`.
- 제출 코드와 결과는 **로컬 H2 파일 DB의 `code_submissions`**에 저장됩니다. 코드가 GPT·Claude로 전송되지는 않습니다. 기존 DB 파일은 업그레이드 전 앱을 종료하고 백업해 두세요.
- 자동 테스트는 모의 컨테이너 API 테스트와, CI에서 격리 이미지를 만든 뒤 실행하는 실컨테이너 Java/SQL 스모크 테스트로 나눕니다. CI 통과와 사용자 로컬 환경의 동작은 별도 확인이 필요합니다.

## V5 GPT × Claude 회의(기존 기능)

Java 21/Maven으로 앱을 실행합니다. GPT와 Claude 회의가 필요하면 `OPENAI_API_KEY`, `OPENAI_MODEL`, `ANTHROPIC_API_KEY`, `ANTHROPIC_MODEL`을 **로컬 환경 변수**로 설정하세요. 키를 GitHub/채팅에 올리지 마세요. 키 미설정이면 회의만 거부되고 일반 학습은 동작합니다. 기본 회의 시도 제한은 하루 5회(실패 포함), 회의당 최대 4 API 호출입니다. 실제 유료 API 키 호출은 CI에서 수행하지 않습니다.

- 학습 홈: `http://127.0.0.1:8080/`
- 회의: `http://127.0.0.1:8080/meetings.html`
- 내부 개념 카드: `http://127.0.0.1:8080/concepts.html`

질문·선택한 카드·모델 간 답변은 외부 두 API에 전송될 수 있으므로 명시적 동의가 필요합니다. 회의 기록은 로컬 DB에 저장합니다. Claude 검토 PASS는 **모델 간 검토**일 뿐 공식 문서 확인이 아닙니다. V3 공식 RAG 및 V4 BFS는 여전히 없습니다.
