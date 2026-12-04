# Java Study Coach — V8 + 선택적 로컬 AI 학습 보충 해설

## 사용자 확정 로드맵과 실제 상태

| 버전 | 계획 | 실제 상태 |
| --- | --- | --- |
| V1 | 학습 AI·계획·진단 시험·기록 | 규칙 기반 계획·기록, 선택적 Ollama 풀이 후 해설 및 Java·Spring·DB 각 1문제 기초 점검 시제품. 포괄적 학습 AI·충분한 규모의 진단은 미구현 |
| V2 | Java/Spring/DB 문제은행·인출 시험·자동 복습 | 9문제 객관식·이유 기록·복습 시제품 |
| V3 | RAG·공식 문서 학습 | 미구현. 개념 카드 9장은 공식 문서 RAG가 아님 |
| V4 | BFS 개념 연결·맞춤 심화 | 미구현. 과거 임시 V4인 오답노트는 별도 기능 |
| V5 | Multi-Agent 학습 회의·검증 | GPT 설명→Claude 비판→GPT 수정→Claude 재검토. 모델 자체 검토이지 독립 사실 검증 아님 |
| **V6** | **Java/SQL 실행·자동 채점** | **각 1문제, Docker 격리 실행·출력 비교, 기본 비활성화** |
| **V7** | **집중 관리·브라우저 확장** | **서버 저장 집중/일시정지/휴식·기록·통계, 선택적 Chrome MV3 사이트 차단 시제품** |
| **V8** | **경험 축적·전략 개선·AI 기술 면접** | **기존 풀이·채점·집중·면접 기록을 활용한 규칙 기반 전략과 GPT 질문→Claude 피드백 시제품** |

이전 저장소의 V1~V5 이름은 정식 로드맵과 일치하지 않습니다. V1은 아직 부분 구현이며 V3/V4는 미구현입니다. 모든 기능은 로컬 단일 사용자용이며 인증이 없어 **인터넷에 공개 배포하지 마세요.**

## V1 기초 점검 (진단 시험 시제품)

Java 21·Maven으로 앱을 실행한 뒤 `http://127.0.0.1:8080/diagnostic.html`을 직접 엽니다. 새 진단을 누르면 기존 문제은행에서 **Java·Spring·DB 주제별 가장 앞 문제 1개**, 총 3개를 골라 로컬 H2 DB에 진단 세션을 저장합니다. 모든 답을 한꺼번에 제출하기 전에는 정답/해설을 보여주지 않으며, 제출은 **1회만** 허용합니다. 결과는 정오답, 주제별 복습 권장, 문제 링크로 보여주며 페이지를 다시 열어도 마지막 진단을 확인할 수 있습니다. 진단 결과는 기존 객관식 풀이 `attempts`·복습 예약에 반영하지 않습니다.

서버 API: `POST /api/diagnostics`로 시작, `GET /api/diagnostics/{id}`로 재조회, `POST /api/diagnostics/{id}/submit`으로 `{"answers":[{"questionId":101,"choice":1}, {"questionId":201,"choice":1}, {"questionId":301,"choice":2}]}` 형식으로 3개 모두 제출합니다. 완료 전 조회 응답에는 정답을 포함하지 않습니다. 새 테이블 `diagnostic_sessions`, `diagnostic_items`를 추가하므로 기존 H2 파일 DB는 앱을 종료하고 백업한 뒤 업그레이드하세요.

**한계:** 문제 수가 너무 적고 기존 학습 문제를 재사용하므로, 실력·자격을 판정하는 검증된 진단이 아닙니다. 현재 결과는 규칙 기반이며 AI/공식 문서 RAG가 아닙니다. 외부 GPT·Claude API나 로컬 Ollama도 호출하지 않습니다. CI는 입력 검증·답안 비공개·재제출 거부·기존 복습 일정 분리 등을 확인하지만 실제 사용자 PC에서의 사용은 별도 검증이 필요합니다.

## 선택적 로컬 LLM: 풀이 후 보충 해설 (시제품)

RAM 32GB·RTX 4060을 쓰는 단일 사용자 PC를 가정합니다. GPU가 RTX 4060인지 4060 Ti(8/16GB)인지, 다른 프로그램의 VRAM 점유량은 확인되지 않았습니다. **기본 모델은 `qwen3:4b`**(Ollama 배포 파일 약 2.5GB, Q4_K_M)입니다. 4060의 실제 VRAM과 다른 프로그램의 점유량을 모르는 상태에서는 가볍게 시작하는 편이 안전합니다. 파일 크기가 실행 시 VRAM 총량과 같지는 않으므로 실제 속도·GPU 적재 여부는 사용자 PC에서 확인하세요. 여유가 있고 설명 품질을 더 시험해 보고 싶으면 `qwen3:8b`(배포 파일 약 5.2GB)로 바꿀 수 있습니다. 모델 자료: [Qwen3 4B](https://ollama.com/library/qwen3:4b), [Qwen3 8B](https://ollama.com/library/qwen3:8b).

1. [Ollama](https://ollama.com/download)를 PC에 설치하고 **같은 PC의 로컬 서버**를 실행하세요(기본 주소 `127.0.0.1:11434`). `ollama pull qwen3:4b`로 모델을 미리 내려받으세요. 이미 Ollama가 실행 중이면 `ollama serve`를 중복으로 켜지 않습니다.
2. Java 21·Maven 환경에서 앱 실행 시 환경변수 `LOCAL_AI_ENABLED=true`를 설정하세요. 더 큰 모델을 시험하려면 별도로 다운로드한 뒤 `OLLAMA_MODEL=qwen3:8b`처럼 지정합니다. 예: macOS/Linux 셸 `LOCAL_AI_ENABLED=true mvn spring-boot:run`; PowerShell `$env:LOCAL_AI_ENABLED='true'; mvn spring-boot:run`. 기본값은 **꺼짐**이며 `OLLAMA_MODEL` 기본값은 `qwen3:4b`입니다. 모델 미설치/연결 실패 시 503 응답을 내고 **GPT·Claude 유료 API로 자동 전환하지 않습니다**.
3. `http://127.0.0.1:8080/local-tutor.html`에서 문제를 풀고 이유를 제출한 뒤 **로컬 AI 보충 해설 요청** 버튼을 누르세요. 기존 학습 홈의 문제 풀이 기능은 그대로 유지됩니다. 문제·선택지·정답·내부 해설·내부 개념 카드·학습자가 적은 이유가 **같은 PC의 Ollama**로 보내집니다. 외부 GPT/Claude에는 보내지지 않으나 로컬 프로세스 및 파일 접근 권한이 있는 프로그램에는 노출될 수 있으므로 비밀/개인정보는 입력하지 마세요. 생성된 해설은 풀이별로 H2 파일 DB에 캐시되어 같은 풀이를 재요청하면 다시 생성하지 않습니다. 한 번에 한 요청만 처리합니다.

`GET /api/local-ai/availability`는 **설정 활성 여부**만 표시하며 Ollama 연결/설치 여부를 검증하지 않습니다. `POST /api/local-ai/explanations`에 `{"attemptId":123}`을 보내면 해당 **제출된 풀이**에 대해서만 생성합니다. 답 제출 응답에 `attemptId`가 추가되었습니다. 정답 판정은 기존 DB 정답표가 담당하며 모델 출력이 판정을 덮어쓰지 않습니다. 내부 개념 카드/문제 기반일 뿐 **공식 문서 검색(RAG)·출처 검증이 아니며** 모델의 환각 가능성이 있습니다. HTTP 호출 규격은 [Ollama Chat API](https://docs.ollama.com/api/chat)를 따릅니다. CI는 모의 Ollama 응답으로 시험하며 실제 사용자 GPU·Ollama 동작은 아직 검증되지 않았습니다.

## V8 학습 경험·전략 및 AI 기술 면접 (시제품)

Java 21·Maven으로 `mvn test` 후 `mvn spring-boot:run`, 브라우저에서 `http://127.0.0.1:8080/coach.html`을 엽니다. 기존 H2 DB를 사용할 때는 앱 종료 후 파일을 백업하고 업그레이드하세요. 면접 요청·기록 테이블만 추가합니다. V8 화면은 홈에서 직접 연결되지 않아 주소로 이동합니다.

- **로컬 전략(키 불필요):** 기존 객관식 풀이, 기한 지난 복습, 코드 제출 성패, V7 완료 집중 세션, 완료한 면접 횟수를 집계합니다. 주제별 최근 10회와 이전 10회를 비교하여 기한 지난 복습 → 최근 정답이 60% 미만인 주제(표본 3개 이상) → 정답 비율 하락(각 구간 3개 이상) → 아직 안 푼 주제 순으로 추천합니다. 점수나 타이머는 실제 실력/집중의 검증이 아닙니다. 현재 전략는 **규칙 기반**이며, 피드백을 바탕으로 모델을 훈련하거나 자동으로 학습 정책을 개선하는 AI는 아닙니다. API: `GET /api/v8/insights`.
- **선택적 AI 면접:** V5와 동일한 두 제공처만 씁니다. (1) 내부 개념 카드 1장을 고르고 외부 전송에 명시적으로 동의하면 GPT가 면접 질문 1개를 작성합니다. (2) 답변 20~2,000자를 작성하고 별도로 동의하면 Claude가 해당 카드에 한정해 모델 피드백을 냅니다. 풀이 이유·원본 Java/SQL 제출 코드·집중 기록은 면접 AI로 전송하지 않습니다. GPT에는 선택 카드가, Claude에는 카드·질문·답변이 전송됩니다. 답변에 비밀/개인정보를 쓰지 마세요. 카드는 자체 작성 자료로 공식 문서 RAG가 아니며, Claude 피드백은 **독립적인 사실 검증이나 실제 합격 판정이 아닙니다**.
- 면접은 서버 날짜 기준 **하루 시작 3회**(V5 학습 회의의 5회와 별도)로 제한합니다. 시작당 GPT 최대 1회, 답변당 Claude 최대 1회이며 실패한 GPT 호출도 시작 한도를 차지합니다. Claude 실패/중단 시 중복 비용을 피하기 위해 재평가하지 않습니다(앱이 호출 도중 종료되면 `EVALUATING`에 남을 수 있음). 실제 API 비용은 별도로 발생할 수 있습니다. GPT·Claude 키/모델은 아래 V5의 4개 환경변수를 로컬에 설정하세요. 키가 없으면 전략은 작동하지만 면접 API는 503입니다.
- `POST /api/v8/interviews`에 `{"conceptId":101,"consentToExternalAI":true}`, `POST /api/v8/interviews/{id}/answer`에 `{"answer":"...","consentToExternalAI":true}`. `GET /api/v8/interviews/availability`, `GET /api/v8/interviews?limit=10`, `GET /api/v8/interviews/{id}`로 상태·기록을 확인합니다. 질문·답변·모델 피드백은 로컬 H2 DB에 저장됩니다. 인증이 없으므로 인터넷 공개 배포 금지.

CI는 비용이 들지 않도록 실제 GPT/Claude 대신 모의 응답으로 동의·한도·중복 금지·전략 집계와 기존 기능을 시험합니다. **실제 유료 API 호출과 사용자 환경 사용은 검증되지 않았습니다.**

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
- 자동 테스트는 모의 컨테이너 API 테스트와, CI에서 격리 이미지를 만든 뒤 실행하는 실컨테이너 스모크 테스트로 나눕니다. CI 통과와 사용자 로컬 환경의 동작은 별도 확인이 필요합니다.

## V5 GPT × Claude 회의(기존 기능)

Java 21/Maven으로 앱을 실행합니다. GPT와 Claude 회의가 필요하면 `OPENAI_API_KEY`, `OPENAI_MODEL`, `ANTHROPIC_API_KEY`, `ANTHROPIC_MODEL`을 **로컬 환경 변수**로 설정하세요. 키를 GitHub/채팅에 올리지 마세요. 키 미설정이면 회의만 거부되고 일반 학습은 동작합니다. 기본 회의 시도 제한은 하루 5회(실패 포함), 회의당 최대 4 API 호출입니다. 실제 유료 API 키 호출은 CI에서 수행하지 않습니다.

- 학습 홈: `http://127.0.0.1:8080/`
- 회의: `http://127.0.0.1:8080/meetings.html`
- 내부 개념 카드: `http://127.0.0.1:8080/concepts.html`

질문·선택한 카드·모델 간 답변은 외부 두 API에 전송될 수 있으므로 명시적 동의가 필요합니다. 회의 기록은 로컬 DB에 저장합니다. Claude 검토 PASS는 **모델 간 검토**일 뿐 공식 문서 확인이 아닙니다. V3 공식 RAG 및 V4 BFS는 여전히 없습니다.
