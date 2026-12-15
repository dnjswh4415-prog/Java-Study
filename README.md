# Java Study Coach — 통합 로컬 학습실

Java 21 · Spring Boot 3.5.12 · React · H2 기록 DB · 별도 MySQL 8.4 실습. **단일 사용자 로컬 앱이며 인증이 없습니다. 인터넷 또는 공용 터널에 공개하지 마세요.** 15차 기능 구현과 #36 전체 CI 통과는 실제 사용자 PC·외부 공급자 검증을 의미하지 않습니다.

## 처음 실행
1. Java 21, Maven 3.9+, Git 설치. Docker/Ollama는 선택.
2. 기존 파일 DB가 있으면 실행 중인 앱을 종료하고 백업을 먼저 보관.
3. `mvn -B test` 후 `mvn spring-boot:run`.
4. http://127.0.0.1:8080/learn/ 에서 오늘의 학습 계획 시작. 기본 설정으로 AI와 Docker를 호출하지 않습니다.

[최신 15차 기능·백업 복구](docs/DAILY_LEARNING_FINALIZATION.md) · [실제 PC 검증](docs/RELEASE_VALIDATION.md) · [기존 상세 체크리스트](docs/PC_CHECKLIST.md)

| 학습 영역 | 현재 기능 |
|---|---|
| 학습 콘텐츠 | Java 26, Spring 10, MySQL 11, H2 2개 단원 |
| 직접 실습 | Java/H2 Docker 채점, 별도 MySQL, Spring 계약 테스트, JVM/동시성 |
| 장기 학습 | 기록 기반 추천·BFS, 인출·백지 시험, 기술 면접 및 통합 복습 |
| AI | 공식 근거·로컬 임베딩, 동의형 코드 코치·전문가 회의·면접, 공통 일일 예산 |
| 실무 | 독립 Commerce 프로젝트, JWT 회전, 재고·멱등성·테스트 PG 승인/취소 |
| 보호 | 로컬 집중 타이머, 선택형 확장 프로그램, H2 백업 및 새 폴더 복구 |

## 상세 문서
[개념/코딩](docs/INTEGRATED_LEARNING_COURSE.md) · [Spring](docs/SPRING_BOOT_COURSE.md) · [MySQL](docs/MYSQL_COURSE.md) · [공식 근거](docs/GROUNDED_LEARNING.md) · [학습 경로](docs/ADAPTIVE_LEARNING_PATH.md) · [인출](docs/RETENTION_LAB.md) · [전문가](docs/EXPERT_COUNCIL.md) · [면접](docs/ADAPTIVE_INTERVIEW.md) · [Commerce 실습](labs/commerce-api/README.md). 과거 V1~V8 안내는 역사적 기준이며 최신 통합 앱의 범위와 다릅니다.

<details><summary>기존 V1~V8 시제품 상세 기록 (역사 자료)</summary>

# Java Study Coach — 로컬 학습 시제품

> **V3 corpus v2 변경 안내** — PR #20의 `c991830` 기준으로 원문을 8건/12개로 확대했습니다. 코드 검증 상태는 해당 PR의 Java 21 CI와 병합 기록을 별도로 확인하세요. 실제 PC/Ollama 검증 완료를 뜻하지 않습니다. [변경·평가 한계](docs/V3_RETRIEVAL_EVALUATION.md)와 [V3 이후 진행 기준](docs/NEXT_STAGES_GATES.md)을 먼저 확인하세요. PR #19/#20의 4건/5개 안내는 당시 corpus v1 기록입니다.

Java 21 / Spring Boot 3.5 / H2 기반 단일 사용자 학습 앱입니다. **인증이 없으므로 인터넷에 공개하지 마세요.** Java 21·Maven 3.9+ 환경에서 `mvn test` 후 `mvn spring-boot:run`으로 실행하고 `http://127.0.0.1:8080/`에 접속합니다. 기존 H2 파일 DB가 있다면 앱을 종료한 뒤 `study-coach-db.mv.db`를 먼저 백업하세요. 새 스키마와 시드 데이터는 재시작 시 적용되지만, 순차 데이터 마이그레이션·자동 복원은 없습니다. [사용자 PC 점검 체크리스트](docs/PC_CHECKLIST.md)는 아직 수행되지 않은 절차입니다.

**보완 순서:** [정식 V1→V7 작업 계획과 검증 경계](docs/V1_TO_V7_PLAN.md). V8은 이번 순차 보완 범위에서 제외하며 기존 기능은 유지합니다.

**V1 학습 흐름:** [목표·계획·기록·로컬 개념 질문](http://127.0.0.1:8080/v1-learning.html) (앱 실행 뒤 열기) · [기능 완료 기준과 남은 검증](docs/V1_COMPLETION.md). 이 화면은 기존의 진단·문제 풀이 화면으로 이어지는 경로입니다.

## 정식 로드맵 대비 현황

| 단계 | 정식 목표 | 현재 범위와 한계 |
| --- | --- | --- |
| V1 | 학습 AI·계획·진단·기록 | 목표·규칙 계획·풀이/진단 기록과 선택적 로컬 Ollama 개념 질문을 하나의 화면으로 연결. 회차당 주제별 한 문항 진단의 측정 타당성 및 PC 실사용은 미검증 |
| V2 | 문제은행·인출 시험·복습 | 객관식 연습 20문제·진단 24문제와 별도로 인출 12개 개념·24문항, 제출 후 참고 답안·자기평가·개념별 독립 복습. 모드별 계획·최근 기록 통합 화면. 자동 정오답/AI 채점이 아니며 콘텐츠·전문가 검토·PC 검증은 남음 |
| V3 | 공식 문서 RAG | 공식 문서 8건의 원문 발췌 12개·편집 키워드 검색과 별도 동의 후 선택적 Ollama 설명. 서버는 JSON·검색된 인용 ID 포함 여부만 검사하며 의미/사실성은 미검증. 전체 수집·의미 검색·근거 충분성 판정·독립 검색 평가는 아직 없음 |
| V4 | BFS·맞춤 심화 | 수동으로 정한 개념 관계 10개를 BFS로 탐색. 사용자 숙련도 기반 개인화는 미구현 |
| V5 | Multi-Agent 회의·검증 | 요청한 **GPT와 Claude 두 제공처만** 사용, 동의 후 GPT→Claude→GPT→Claude. 모델 자체 검토이며 독립 사실 검증 아님 |
| V6 | Java/SQL 채점 | 각 1문제, Docker 격리 실행; 기본 OFF. 완전한 보안 경계 아님 |
| V7 | 집중·브라우저 확장 | H2 기반 집중 기록과 선택형 Chrome 사이트 차단 시제품 |
| V8 | 경험·전략·면접 | 기록 집계 규칙 기반 전략, 동의 후 GPT 질문→Claude 피드백. 실제 합격 판정 아님 |

과거 임시 V1~V5 명칭은 위 정식 로드맵과 다릅니다. V1/V2의 기능 동선·콘텐츠 개선과 V3의 한정된 발췌 검색·선택적 설명은 진단의 타당성이나 전체 RAG·실사용 검증 완료를 뜻하지 않습니다. 실제 사용자 PC와 유료 API 사용은 CI로 검증되지 않았습니다.

## 진단·학습 계획 (V1 보완)

[자세한 사용법·한계](docs/V1_GUIDED_DIAGNOSTIC.md) · 화면: `http://127.0.0.1:8080/diagnostic.html`. Java·Spring·DB 진단 전용 문항은 주제별 4개 개념에 2문항씩 각 8개(총 24개)이며 한 회차에는 주제별 1개씩 총 3개를 선택합니다. 덜 노출된 개념을 먼저 고르고, 같은 개념에서는 덜 본 문항을 우선합니다. 미제출 회차도 노출로 세며, 결과의 이전 노출 횟수는 진단 시작 시점에 고정됩니다. 과거 기록의 알 수 없는 횟수는 0회로 추정하지 않습니다. 제출 전에 정답을 숨기고 한 번만 채점하며 결과는 로컬 H2에 저장합니다. 각 문항의 관련 연습 링크는 수동으로 지정했습니다. 전용 연습 5개를 추가해 새 진단의 12개 개념·24문항 모두 편집 검토상 같은 개념의 연습에 연결합니다. 이전 진단의 연결은 업그레이드 시 보존하므로 과거 결과에는 인접 연결이 남을 수 있습니다. [문항·연습 연결 검토표](docs/V1_ITEM_REVIEW.md)는 정답 근거와 이 한계를 구분하며 전문가 검증을 대신하지 않습니다. 진단 제출만으로 일반 연습 기록이나 복습 일정은 바꾸지 않습니다.

가장 최근 **완료한** 진단에서 틀린 문항에 수동 연결된 새 연습 문제는 `GET /api/study-plan`에서 먼저 제안합니다. 예정일이 된 복습은 계속 우선합니다. 진단 점수나 반복 응시로 실력 향상을 판단할 수 없습니다. 결과 화면에서 직접 클릭하고 `LOCAL_AI_ENABLED=true`로 Ollama를 켠 경우에만 `POST /api/diagnostics/{id}/ai-guide`가 내부 문항·선택·정답·해설을 **같은 PC의 로컬 모델**에 보내 설명을 생성합니다. 해설은 진단별 로컬 DB에 캐시되며 유료 GPT·Claude로 자동 전환하지 않습니다. 생성 결과는 사실 검증된 공식 근거가 아닙니다.

`/v1-learning.html`은 목표·추천 계획·최근 풀이/완료 진단·14일 풀이 횟수와 내부 개념 카드 질문을 연결합니다. `GET /api/v1/activity`는 활동 기록만, `POST /api/v1/tutor`는 사용자 요청이 있을 때만 내부 카드 한 장과 질문을 Ollama로 전송하고 성공 답변만 H2에 저장합니다. `GET /api/v1/tutor/history`로 질문을 재조회합니다. 질문과 풀이 이유에 비밀·개인정보를 적지 마세요.

## 선택지 없는 인출 연습 (정식 V2 보완)

`http://127.0.0.1:8080/recall.html`에서 Java·Spring·DB 인출 12개 개념·24문항을 풉니다. 모든 개념에 기초·적용 문항을 하나씩 두고 같은 개념 안에서 덜 본 문항을 우선합니다. 기초/적용은 편집 분류이며 검증된 실력별 난이도가 아닙니다. `/study-hub.html`에서 객관식/인출 계획·최근 기록을 합산 없이 나란히 봅니다. [두 번째 보완 기록](docs/V2_HUB_AND_VARIANTS.md) · [전체 12개 개념 문항 커버리지·내용 검토 범위](docs/V2_CONTENT_COVERAGE.md). **내 답을 먼저 저장 → 내부 참고 답안·점검 기준 확인 → 자기평가 → 별도 자동 복습** 순서이며 외부 AI를 호출하지 않습니다. 자기평가는 객관식 정답률·일일 목표에 합산하지 않습니다. 같은 문제의 미완료 기록은 이어 열고, 제출한 답·평가는 한 번만 저장합니다. 과거 문제/답안/기준/연결은 회차 스냅샷으로 보존합니다. 기한 복습을 우선하며 조기 GOOD/HARD 반복으로 복습일·연속 횟수를 늘리지 않습니다. [API·복습 규칙·검증 경계](docs/V2_RECALL.md). 개념별 문항 다양화·전문가 검토·실제 PC 검증은 남아 있으며 V2 전체 완성이 아닙니다.

## 문제·학습 경로·공식 근거

- **Java 심화 학습실** (`/java-course.html`): Java 21의 기초·객체지향·컬렉션·예외 12개 단원에서 결과 예측, 반례, 실무 선택 기준, 공식 문서를 확인합니다. 36개 구현·디버깅·응용 문제와 재고 예약 미니 프로젝트는 힌트와 참고 풀이로 스스로 비교하며, 브라우저에서 코드를 실행하거나 자동 채점하지 않습니다. 단원 완료와 연습 초안은 같은 브라우저에 남습니다. 준비 답변 24개는 모델 없이 찾을 수 있고, 자유 질문은 기존 로컬 Ollama 설정을 켜고 별도 버튼을 눌렀을 때만 보냅니다. 성공한 자유 질문 답변은 선택 단원의 기록에서 다시 볼 수 있습니다. 생성 답변은 독립적으로 검증된 공식 해설이 아닙니다.
- `/official-evidence.html` (정식 V3 한정 범위): 공식 문서 8건의 짧은 원문 12개를 편집 키워드로 찾고 버전·절/문단 위치·확인일·SHA-256을 봅니다. GET `/api/v3/evidence/catalog`·`/search`는 모델/DB 무호출. 검색 뒤 전송 동의·별도 버튼이 있어야 POST `/api/v3/evidence/explain`이 같은 PC Ollama를 한 번 호출하며 유료 API로 전환하지 않습니다. 질문과 서버 재검색 발췌만 보내고 앱 DB에 저장하지 않습니다. 검색 0건·자료 버전 불일치·모델 OFF는 호출 전 거부, 잘못된 JSON·검색 밖/없는 인용 ID는 출력 거부입니다. **검색 일치나 유효한 인용 ID는 충분한 근거·문장 의미·사실성 검증이 아닙니다.** 기존 네 자체 요약 기반 AI 설명은 별개로 유지합니다. [원문 확대·실제 검색 서비스 평가](docs/V3_RETRIEVAL_EVALUATION.md) · [PR #19 발췌 기반](docs/V3_OFFICIAL_EXCERPTS.md) · [선택적 설명·인용 ID 검사와 검증 한계](docs/V3_LOCAL_CITATIONS.md).
- `/learning-path.html`: 연습 문제 20개와 난이도·선행 개념·일부 공식 출처 메타데이터, 수동 작성 개념 연결 10개의 BFS 탐색을 표시합니다. `GET /api/curriculum`, `GET /api/concept-paths/{id}`를 사용합니다. 연결은 학습 순서이지 개인화된 실력 평가가 아닙니다. 진단 문항은 일반 연습 API에서 제외합니다.
- `GET /api/knowledge/search?query=...`: Java 21 List, Spring 의존성 주입/트랜잭션, PostgreSQL 17 인덱스의 공식 문서 링크와 직접 쓴 요약 총 4건을 키워드로 찾습니다. `POST /api/knowledge/explain`은 선택적 Ollama가 켜졌을 때만 검색된 요약으로 학습용 문장을 생성합니다. 근거가 없으면 답하지 않으며, 반환된 링크는 **서버가 선정한 출처**일 뿐 모델 답변에 대한 문장별 검증이 아닙니다. PostgreSQL과 H2의 동작을 동일시하지 마세요. [Java 21 List](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/List.html) · [Spring DI](https://docs.spring.io/spring-framework/reference/core/beans/dependencies/factory-collaborators.html) · [Spring 트랜잭션](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html) · [PostgreSQL 17 인덱스](https://www.postgresql.org/docs/17/indexes.html).
- [Java·Spring·DB 재고 예약 통합 실습](labs/inventory-api/README.md): **별도 Maven 프로젝트의 참고 구현과 테스트**입니다. `mvn -B -f labs/inventory-api/pom.xml test`로 독립 실행하며 기존 학습 앱에서 Spring 제출 코드의 자동 채점을 하지는 않습니다.

## 로컬 AI 실행

RAM 32GB·RTX 4060 사용자를 기준으로 기본은 OFF, 기본 모델은 `qwen3:4b`입니다. VRAM 실측치와 다른 프로그램 점유량은 모릅니다. [Ollama](https://ollama.com/download)를 같은 PC에 설치한 뒤 `ollama pull qwen3:4b`를 실행하세요. 앱 실행 시 macOS/Linux: `LOCAL_AI_ENABLED=true mvn spring-boot:run`, PowerShell: `$env:LOCAL_AI_ENABLED='true'; mvn spring-boot:run`. 설치된 모델을 변경하려면 `OLLAMA_MODEL`을 지정하세요. 앱에서 Ollama 주소는 `127.0.0.1:11434`로 고정입니다. `/local-tutor.html`에서 답을 제출한 뒤 **직접 버튼을 눌러** 보충 설명을 요청합니다. 내부 문제·정답·내가 쓴 이유는 로컬 Ollama로 보내고 설명을 로컬 DB에 캐시합니다. 비밀나 개인정보를 입력하지 마세요. Ollama 실패 시 503이 반환되며 GPT·Claude 유료 API로 **자동 전환하지 않습니다**. AI 설명의 사실성은 검증되지 않았습니다. 모델 배포 파일 크기는 [4B](https://ollama.com/library/qwen3:4b) 약 2.5GB이며 실행 VRAM과 동일하지 않습니다.

## 기존 기능 실행과 제한

- `/meetings.html`(V5): `OPENAI_API_KEY`, `OPENAI_MODEL`, `ANTHROPIC_API_KEY`, `ANTHROPIC_MODEL`을 **사용자 PC 환경변수에만** 설정한 뒤 외부 전송에 동의해야 호출됩니다. 키를 채팅·GitHub에 올리지 마세요. 학습 회의 시도는 하루 최대 5회 제한(실패 포함). Claude의 PASS는 공식 문서 기반의 독립 검증이 아닙니다.
- `/grader.html`(V6): 기본 OFF. Java 21, Docker Engine과 Maven으로 다음을 **프로젝트 루트에서 순서대로** 준비하세요. Java 합 출력과 H2 SQL 부서별 집계 각 1문제뿐입니다. Docker 격리를 완전한 보안 경계로 간주하지 마세요.

  ```bash
  mvn test
  mvn dependency:copy-dependencies -DincludeArtifactIds=h2 -DincludeScope=runtime -DoutputDirectory=grader-image/lib
  docker build -t java-study-judge:0.6.0 -t java-study-judge:trace-1 grader-image
  GRADER_SMOKE=true mvn -Dtest=DockerSandboxSmokeTest,JavaTraceTest test
  GRADER_ENABLED=true mvn spring-boot:run
  ```

- `/focus.html`(V7): 집중·휴식·중단 기록과 통계. `focus-extension/`을 Chrome 120+ 확장 개발자 모드에서 압축 해제 로드합니다. 차단 도메인과 사용 여부를 직접 지정해야 하며 기본 OFF입니다. 확장은 집중 중 해당 사이트의 **새 최상위 페이지 탐색만** 막고 이미 열린 탭·다른 브라우저/앱은 차단하지 못합니다.
- `/coach.html`(V8): 규칙 기반 전략 집계와 선택적 GPT 질문→Claude 피드백. 면접 시작 하루 3회 제한(학습 회의 5회와 별도). 면접 답과 모델 피드백은 로컬 H2에 저장되고, 사용자 동의가 있을 때만 선택 카드/질문/답변을 외부 전송합니다. 풀이 이유와 제출한 Java/SQL 코드는 면접 외부 API에 보내지 않습니다.

**검증 경계:** Java 21 CI의 모의 Ollama/GPT/Claude 응답 및 선택적 Docker 스모크는 사용자 PC의 Ollama·Docker·Chrome 작동이나 실 API 품질을 대신하지 않습니다. 앱은 루프백에 묶여 있지만 같은 PC의 다른 프로그램에서 로컬 API에 접근할 수 있습니다. 기존 DB는 업그레이드 전 앱을 종료하고 백업하세요.

</details>
