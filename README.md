# Java Study Coach — 정식 로드맵 V6 시제품

## 사용자 확정 로드맵과 실제 상태

| 버전 | 계획 | 실제 상태 |
| --- | --- | --- |
| V1 | 학습 AI·계획·진단 시험·기록 | 규칙 기반 계획·기록만 구현, 학습 AI/진단 미구현 |
| V2 | Java/Spring/DB 문제은행·인출 시험·자동 복습 | 9문제 객관식·이유 기록·복습 시제품 |
| V3 | RAG·공식 문서 학습 | 미구현. 개념 카드 9장은 공식 문서 RAG가 아님 |
| V4 | BFS 개념 연결·맞춤 심화 | 미구현. 과거 임시 V4인 오답노트는 별도 기능 |
| V5 | Multi-Agent 학습 회의·검증 | GPT 설명→Claude 비판→GPT 수정→Claude 재검토. 모델 자체 검토이지 독립 사실 검증 아님 |
| **V6** | **Java/SQL 실행·자동 채점** | **각 1문제, Docker 격리 실행·출력 비교, 기본 비활성화** |
| V7 | 집중 관리·브라우저 확장 | 브라우저 타이머만 있음 |
| V8 | 경험 축적·전략 개선·면접 | 미구현 |

이전 저장소의 V1~V5 이름은 정식 로드맵과 일치하지 않습니다. 부족한 V1/V3/V4를 완료했다고 표시하지 않습니다. 모든 기능은 로컬 단일 사용자용이며 인증이 없어 **인터넷에 공개 배포하지 마세요.**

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
