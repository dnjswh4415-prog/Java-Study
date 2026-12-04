# Java Study Coach — 로드맵 V5 (GPT × Claude 학습 회의 시제품)

## 사용자가 확정한 로드맵과 현재 구현

| 버전 | 목표 | 현재 상태 |
| --- | --- | --- |
| V1 | 기본 학습 AI, 학습 계획, 진단 시험, 학습 기록 | 규칙 기반 계획·기록만 있음. 학습 AI/진단 시험 미구현 |
| V2 | Java·Spring·DB 문제 은행, 인출 시험, 자동 복습 | 9문제 객관식·이유 기록·간격 복습 시제품 |
| V3 | RAG 지식 베이스 및 공식 문서 기반 학습 | 미구현. 내부 개념 카드 9개는 공식 문서 RAG가 아님 |
| V4 | BFS 기반 개념 연결 및 맞춤형 심화 학습 | 미구현. 이전에 V4로 붙인 오답노트는 해당 기능이 아님 |
| **V5** | **Multi-Agent 학습 회의 및 검증 시스템** | **GPT 설명 → Claude 비판 → GPT 수정 → Claude 재검토** 시제품 (이 PR) |
| V6 | Java·SQL 코드 실행 및 자동 채점 | 미구현 |
| V7 | 집중 관리 및 브라우저 확장 프로그램 | 타이머만 있음, 확장 프로그램 미구현 |
| V8 | 경험 축적, 학습 전략 개선, AI 기술 면접 | 미구현 |

과거 임시 버전 이름과 이번 정식 로드맵은 **일치하지 않습니다**. 기존 문제·자료실·오답노트 기능은 그대로 두고, 누락된 V1·V3·V4를 완료했다고 표기하지 않습니다.

## 실제 V5 사용법

Java 21과 Maven 3.9+가 필요합니다. 실행 환경(IDE 실행 구성 또는 안전한 환경 변수 설정)에 아래 **네 변수**를 설정합니다. 키/모델 값을 저장소나 채팅에 입력하지 마세요.

- `OPENAI_API_KEY`: OpenAI API 키
- `OPENAI_MODEL`: 사용할 수 있는 GPT 모델 ID
- `ANTHROPIC_API_KEY`: Anthropic API 키
- `ANTHROPIC_MODEL`: 사용할 수 있는 Claude 모델 ID

설정하지 않아도 기존 로컬 학습 기능은 동작하지만 학습 회의 시작은 503으로 거부됩니다. 모델 접근 권한과 요금제는 각 제공처에서 확인해야 합니다. 기본 일일 한도는 **회의 시도 5회**(성공·실패 모두 포함), 회의당 최대 **외부 호출 4회**이며 `coach.ai.daily-limit`(1~20)으로 조절 가능합니다. 서버 로컬 날짜 기준으로 초기화합니다. 동일 프로세스에서 동시에 진행하는 회의는 1개로 제한합니다. 외부 오류나 타임아웃 시 부분 답변을 저장하지 않지만, 발생한 호출 비용 가능성 때문에 요청 시도는 한도에 포함됩니다.

```bash
mvn test
mvn spring-boot:run
```

- 학습 화면: `http://127.0.0.1:8080/`
- V5 회의 화면: `http://127.0.0.1:8080/meetings.html`
- 기존 개념 카드: `http://127.0.0.1:8080/concepts.html`

화면에서 카드와 질문을 선택하고, **외부 전송에 동의**해야 회의를 시작할 수 있습니다. 전송되는 것은 질문·선택한 내부 카드·회의 중 모델이 낸 답변입니다. 학습 이력/오답 메모는 전송하지 않습니다. 질문에 민감정보를 입력하지 마세요. OpenAI Responses API 요청에는 `store:false`를 설정합니다. Anthropic의 데이터 처리 및 보존 정책은 별도로 확인하세요. 키는 브라우저·DB·저장소에 보관하지 않습니다.

### 검증 범위

- Claude의 비판과 재검토, GPT 수정 답변 및 카드 스냅샷을 **로컬 H2 파일 DB에 함께 저장**해 사람이 확인할 수 있습니다.
- `MODEL_REVIEW_PASSED`는 Claude가 PASS라고 답하고 GPT 최종 답변에 선택 카드 ID가 적힌 경우뿐입니다. **모델의 자기 평가이며 독립적 사실 검증이나 공식 문서 대조가 아닙니다.** 그 밖에는 `NEEDS_HUMAN_REVIEW`입니다.
- 기존 V3의 공식 문서 기반 RAG·V4의 BFS가 없으므로 이 회의는 **현재 자체 작성 카드 한 장**으로만 근거를 제한합니다. 카드 밖의 내용, 오해 가능성, 서로 다른 모델의 합의 실패는 사용자가 별도 확인해야 합니다. 이 앱을 인터넷에 공개 배포하지 마세요(인증 없음, 로컬 단일 사용자).

### V5 API

- `GET /api/ai/meetings/availability`: 키/모델 설정 여부와 오늘 남은 시도 수. **키 값은 노출하지 않음**.
- `POST /api/ai/meetings`: `{"conceptId":101,"question":"오버로딩은 언제 사용하나요?","consentToExternalAI":true}`. 201은 4단계 회의와 검토 결과. 미설정은 503, 동의·입력 오류는 400, 오늘 한도/동시 회의는 429.
- `GET /api/ai/meetings?limit=10`: 최근 기록 1~20개 요약.
- `GET /api/ai/meetings/{id}`: 근거 카드 스냅샷과 4단계 회의 전문.

H2 DB 파일 `study-coach-db.mv.db`를 V1~V5에서 계속 쓸 경우 기존 앱을 종료한 뒤 백업하고 새 버전 실행 폴더에 복사하세요. V5는 `ai_meeting_requests`와 `ai_meetings` 테이블만 추가합니다. 메모/풀이/복습 기록은 유지되며 성공한 회의의 질문·답변은 DB에 남습니다.

## 참고한 API 문서

- [OpenAI Responses API](https://developers.openai.com/api/reference/resources/responses/methods/create)
- [Anthropic Messages API](https://platform.claude.com/docs/en/build-with-claude/working-with-messages)
- [Anthropic API 버전](https://platform.claude.com/docs/en/api/versioning)

테스트는 실제 유료 API를 호출하지 않고 모의 응답으로 4단계 순서·동의·한도·부분 실패·응답 파싱을 확인합니다. **실제 키로 성공 호출을 했다는 뜻은 아닙니다.**
