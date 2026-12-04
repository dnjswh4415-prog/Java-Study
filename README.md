# Java Study Coach — 로컬 학습 시제품

Java 21 / Spring Boot 3.5 / H2 기반 단일 사용자 학습 앱입니다. **인증이 없으므로 인터넷에 공개하지 마세요.** Java 21·Maven 3.9+ 환경에서 `mvn test` 후 `mvn spring-boot:run`으로 실행하고 `http://127.0.0.1:8080/`에 접속합니다. 기존 H2 파일 DB가 있다면 앱을 종료한 뒤 `study-coach-db.mv.db`를 먼저 백업하세요. 새 스키마와 시드 데이터는 재시작 시 적용되지만, 순차 데이터 마이그레이션·자동 복원은 없습니다. [사용자 PC 점검 체크리스트](docs/PC_CHECKLIST.md)는 아직 수행되지 않은 절차입니다.

## 정식 로드맵 대비 현황

| 단계 | 정식 목표 | 현재 범위와 한계 |
| --- | --- | --- |
| V1 | 학습 AI·계획·진단·기록 | 규칙 기반 계획·기록, 선택적 로컬 AI 보충 해설, 주제별 1문제 진단 시제품. 충분한 규모의 진단/포괄적 AI는 아님 |
| V2 | 문제은행·인출 시험·복습 | Java/Spring/DB 연습 15문제, 전용 진단 6문제, 이유 기록과 자동 복습. 콘텐츠 규모 작음 |
| V3 | 공식 문서 RAG | 직접 작성한 공식 문서 **네 건의 요약**만 오프라인 검색하여 선택적으로 로컬 Ollama에 전달. 원문 전체 색인/임베딩/사실 검증 미구현 |
| V4 | BFS·맞춤 심화 | 수동으로 정한 개념 관계 10개를 BFS로 탐색. 사용자 숙련도 기반 개인화는 미구현 |
| V5 | Multi-Agent 회의·검증 | 요청한 **GPT와 Claude 두 제공처만** 사용, 동의 후 GPT→Claude→GPT→Claude. 모델 자체 검토이며 독립 사실 검증 아님 |
| V6 | Java/SQL 채점 | 각 1문제, Docker 격리 실행; 기본 OFF. 완전한 보안 경계 아님 |
| V7 | 집중·브라우저 확장 | H2 기반 집중 기록과 선택형 Chrome 사이트 차단 시제품 |
| V8 | 경험·전략·면접 | 기록 집계 규칙 기반 전략, 동의 후 GPT 질문→Claude 피드백. 실제 합격 판정 아님 |

과거 임시 V1~V5 명칭은 위 정식 로드맵과 다릅니다. 이번 확장은 V1~V4의 **작은 시제품**이며 로드맵의 완성을 뜻하지 않습니다. 실제 사용자 PC와 유료 API 사용은 CI로 검증되지 않았습니다.

## 이번 확장: 문제·진단·학습 연결·근거

- `/diagnostic.html`: Java·Spring·DB별 진단 전용 2문항 중 1문항씩, 회차별 총 3문제를 순환해 선택합니다. 일괄 제출 전 정답 비공개, 제출 1회, 로컬 H2 저장. 기존 풀이·복습과 분리됩니다. 진단 전용 문항은 일반 연습 API에서 제외합니다. 재응시 점수를 숙련도 상승의 증거로 해석하면 안 됩니다.
- `/learning-path.html`: 연습 문제 15개와 난이도·선행 개념·일부 공식 출처 메타데이터, 수동 작성 개념 연결 10개의 BFS 탐색을 표시합니다. `GET /api/curriculum`, `GET /api/concept-paths/{id}`를 사용합니다. 연결은 학습 순서이지 개인화된 실력 평가가 아닙니다.
- `GET /api/knowledge/search?query=...`: Java 21 List, Spring 의존성 주입/트랜잭션, PostgreSQL 17 인덱스의 공식 문서 링크와 직접 쓴 요약 총 4건을 키워드로 찾습니다. `POST /api/knowledge/explain`은 선택적 Ollama가 켜졌을 때만 검색된 요약으로 학습용 문장을 생성합니다. 근거가 없으면 답하지 않으며, 반환된 링크는 **서버가 선정한 출처**일 뿐 모델 답변에 대한 문장별 검증이 아닙니다. PostgreSQL과 H2의 동작을 동일시하지 마세요. [Java 21 List](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/List.html) · [Spring DI](https://docs.spring.io/spring-framework/reference/core/beans/dependencies/factory-collaborators.html) · [Spring 트랜잭션](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html) · [PostgreSQL 17 인덱스](https://www.postgresql.org/docs/17/indexes.html).
- [Java·Spring·DB 재고 예약 통합 실습](labs/inventory-api/README.md): 별도 프로젝트에서 직접 REST API, 검증, 트랜잭션, SQL과 테스트를 작성하도록 돕는 **학습 명세**입니다. 이 앱에서 Spring 과제의 실행·자동 채점은 하지 않습니다.

## 로컬 AI 실행

RAM 32GB·RTX 4060 사용자를 기준으로 기본은 OFF, 기본 모델은 `qwen3:4b`입니다. VRAM 실측치와 다른 프로그램 점유량은 모릅니다. [Ollama](https://ollama.com/download)를 같은 PC에 설치한 뒤 `ollama pull qwen3:4b`를 실행하세요. 앱 실행 시 macOS/Linux: `LOCAL_AI_ENABLED=true mvn spring-boot:run`, PowerShell: `$env:LOCAL_AI_ENABLED='true'; mvn spring-boot:run`. 설치된 모델을 변경하려면 `OLLAMA_MODEL`을 지정하세요. 앱에서 Ollama 주소는 `127.0.0.1:11434`로 고정입니다. `/local-tutor.html`에서 답을 제출한 뒤 **직접 버튼을 눌러** 보충 설명을 요청합니다. 내부 문제·정답·내가 쓴 이유는 로컬 Ollama로 보내고 설명을 로컬 DB에 캐시합니다. 비밀이나 개인정보를 입력하지 마세요. Ollama 실패 시 503이 반환되며 GPT·Claude 유료 API로 **자동 전환하지 않습니다**. AI 설명의 사실성은 검증되지 않았습니다. 모델 배포 파일 크기는 [4B](https://ollama.com/library/qwen3:4b) 약 2.5GB이며 실행 VRAM과 동일하지 않습니다.

## 기존 기능 실행과 제한

- `/meetings.html`(V5): `OPENAI_API_KEY`, `OPENAI_MODEL`, `ANTHROPIC_API_KEY`, `ANTHROPIC_MODEL`을 **사용자 PC 환경변수에만** 설정한 뒤 외부 전송에 동의해야 호출됩니다. 키를 채팅·GitHub에 올리지 마세요. 학습 회의 시도는 하루 최대 5회(실패 포함). Claude의 PASS는 공식 문서 기반의 독립 검증이 아닙니다.
- `/grader.html`(V6): 기본 OFF. Java 21, Docker Engine과 Maven으로 다음을 **프로젝트 루트에서 순서대로** 준비하세요. Java 합 출력과 H2 SQL 부서별 집계 각 1문제뿐입니다. Docker 격리를 완전한 보안 경계로 간주하지 마세요.

  ```bash
  mvn test
  mvn dependency:copy-dependencies -DincludeArtifactIds=h2 -DincludeScope=runtime -DoutputDirectory=grader-image/lib
  docker build -t java-study-judge:0.6.0 grader-image
  GRADER_SMOKE=true mvn -Dtest=DockerSandboxSmokeTest test
  GRADER_ENABLED=true mvn spring-boot:run
  ```

- `/focus.html`(V7): 집중·휴식·중단 기록과 통계. `focus-extension/`을 Chrome 120+ 확장 개발자 모드에서 압축 해제 로드합니다. 차단 도메인과 사용 여부를 직접 지정해야 하며 기본 OFF입니다. 확장은 집중 중 해당 사이트의 **새 최상위 페이지 탐색만** 막고 이미 열린 탭·다른 브라우저/앱은 차단하지 못합니다.
- `/coach.html`(V8): 규칙 기반 전략 집계와 선택적 GPT 질문→Claude 피드백. 면접 시작 하루 3회 제한(학습 회의 5회와 별도). 답과 모델 피드백은 로컬 H2에 저장되고, 사용자 동의가 있을 때만 선택 카드/질문/답변을 외부 전송합니다. 풀이 이유와 제출한 Java/SQL 코드는 면접 외부 API에 보내지 않습니다.

**검증 경계:** Java 21 CI의 모의 Ollama/GPT/Claude 응답 및 선택적 Docker 스모크는 사용자 PC의 Ollama·Docker·Chrome 작동이나 실 API 품질을 대신하지 않습니다. 앱은 루프백에 묶여 있지만 같은 PC의 다른 프로그램에서 로컬 API에 접근할 수 있습니다. 기존 DB는 업그레이드 전 앱을 종료하고 백업하세요.
