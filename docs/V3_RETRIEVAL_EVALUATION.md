# V3 원문 확대·실제 검색 서비스 평가

## 범위와 검증 경계

PR #20 main `c991830`을 기준으로 공식 문서 4건/발췌 5개를 **8건/12개**로 확대했습니다. 기존 5개 인용문과 해시는 유지합니다. corpusVersion은 `v3-excerpts-2`입니다. 구버전 설명 요청은 409로 거부하고 재검색해야 합니다.

추가 원문은 고정 Spring 6.2.12 문서의 생성자 DI·단위 테스트 대역·기본 프록시 모드 자기 호출과 PostgreSQL 17의 COUNT·외래 키/NULL입니다. 원문·문단 위치·버전·확인일·SHA-256과 `official-evidence/update-history.json`에 갱신 이력을 기록합니다. 문서 전체나 모든 예외 조건을 포함한 자료는 아닙니다.

- [Spring DI·테스트](https://github.com/spring-projects/spring-framework/blob/e354390837e62c77a7ac386960df33fb357724b8/framework-docs/modules/ROOT/pages/core/beans/dependencies/factory-collaborators.adoc)
- [Spring 프록시·자기 호출](https://github.com/spring-projects/spring-framework/blob/e354390837e62c77a7ac386960df33fb357724b8/framework-docs/modules/ROOT/pages/data-access/transaction/declarative/annotations.adoc)
- [PostgreSQL 17 집계](https://www.postgresql.org/docs/17/functions-aggregate.html#FUNCTIONS-AGGREGATE-TABLE)
- [PostgreSQL 17 외래 키](https://www.postgresql.org/docs/17/ddl-constraints.html#DDL-CONSTRAINTS-FK)

문항/정답 시드·DB 스키마·학습 기록 로직·유료 제공처·Ollama 기본 OFF는 변경하지 않습니다. [PR #19](V3_OFFICIAL_EXCERPTS.md)와 [PR #20](V3_LOCAL_CITATIONS.md)의 4건/5개 안내는 당시 corpus v1에 관한 기록입니다.

## 검색과 서버 측 제한

`EvidenceQueryRules`는 `HAVING과`, `List.copyOf는`처럼 명시된 한글 조사를 허용하고 `playlist`, `somewhere`, `List.ofstream` 같은 단어 내부 부분 일치를 거부합니다. 목록·색인 등 소수의 편집 어휘를 추가했습니다. 형태소 분석·임베딩·의미 검색은 아닙니다. 등록되지 않은 조사·의역은 놓칠 수 있습니다.

검색 응답의 `explanationAllowed`는 **규칙상 호출 가능 여부**이지 근거 충분성/사실성 점수가 아닙니다. `scopeNotice`에 제한 이유를 표시합니다.

- Python/파이썬/JavaScript/자바스크립트·인덱스 펀드/수익률/플레이리스트/음악 앱의 일부 표현은 검색과 설명을 보수적으로 제한합니다.
- H2 질문은 PostgreSQL 발췌를 보여줄 수 있지만 설명은 허용하지 않습니다.
- 설명 POST도 서버가 다시 검색하여 제한되면 **Ollama 준비 확인/호출 전에 422**로 거부합니다. 화면 숨김만의 제한이 아닙니다.
- 화면은 필수 범위 필드가 없거나 타입이 잘못되면 설명을 열지 않습니다.
- 비교 질문도 막을 수 있는 단순 키워드 규칙입니다. 다른 표현으로 우회될 수 있으며 의미적 근거 판단·주입 방어·보안 경계가 아닙니다.

## 평가 자료와 실제 Java 검증

평가 질문은 같은 조력자가 작성한 개발 자료로 **독립/보류/전문가 평가가 아닙니다**.

- `evaluation/v3-challenge-cases-v2.json`: 기존 30개 질문의 문장 유지. DI 추가로 N02의 분류/기대 근거만 부분 근거 질문으로 조정했습니다.
- `evaluation/v3-expanded-source-cases.json`: 새 원문용 설명·거절 초안 12개.
- `evaluation/v3-retrieval-regressions.json`: 조사·오탐·범위 제한 회귀 16개.

`OfficialRetrievalEvaluationTest`는 **실제 OfficialEvidenceService**와 실제 corpus 로더로 16개 회귀 및 30개 질문을 실행하고 `target/v3-actual-retrieval-evaluation.json`에 관찰을 기록합니다. CI가 이 파일을 artifact로 보관합니다. 추가 12개 질문의 검색 근거도 검사합니다. 이전 임시 참조 순위 계산·서명 대역 하네스는 이 통합 검증의 대체물이 아니므로 CI의 통과 기준에서 제외했습니다.

**남은 누락 N02:** `생성자로 주입할 빈을 Qualifier로 고르는 코드를 알려줘`는 DI 기대 발췌를 찾지 못하며, 예상 누락으로 명시해 숨기지 않습니다. 현재 발췌 자체도 Qualifier 코드 전체의 충분한 근거가 아닙니다.

검색 ID 포함 여부는 문장 정확성·실제 인용 뒷받침·거절 적절성·일반화 성능·학습 효과가 아닙니다. 자동 검사는 `factVerified=false`, `correctAnswers=NOT_SCORED`, `semanticFactCheck=NOT_PERFORMED`를 유지합니다. 모델의 거절도 사람이 판단해야 합니다.

이 개발 작업의 기존 로컬 검증은 JavaScript 43개 및 독립 키워드 규칙 23개 단언 통과입니다. Python 평가 도구 테스트는 후속 보완 후 19개입니다. **Java 전체 테스트는 로컬에서 완료하지 못했으며, PR의 Java 21 CI 결과를 별도로 확인해야 합니다.** 테스트 코드가 있다는 사실만으로 통과로 표시하지 않습니다. 실제 모델 호출·PC 복원 검증은 하지 않았습니다.

```text
python -m unittest discover -s scripts/verification/tests -p test_local_evaluation.py -v
node --test src/test/js/*.test.cjs
mvn -B test
mvn -B -f labs/inventory-api/pom.xml test
```

## PC 실제 모델 평가

업데이트 전에 앱 완전 종료 → 원본 H2 백업 → 별도 사본 복원 가능 여부 확인이 먼저입니다. 검증된 커밋의 **전체 소스**를 새 폴더에 풀고 시험하세요. 기존 데이터에 덮어쓰지 마세요. 인증 없는 앱을 인터넷에 공개하지 않습니다.

계획만 생성(HTTP/모델 무호출):

```text
python scripts/verification/evaluate_local_v3.py plan --out my-plan-001
python scripts/verification/evaluate_local_v3.py plan --suite evaluation/v3-expanded-source-cases.json --out my-extra-plan-001
```

동일 PC 앱과 Ollama를 준비하고 전송 내용을 확인한 후에만 선택 실행:

```text
python scripts/verification/evaluate_local_v3.py run --case P01 --case P04 --case P07 --out my-run-003 --ack-local-transfer
python scripts/verification/evaluate_local_v3.py run --out my-run-030 --ack-local-transfer
python scripts/verification/evaluate_local_v3.py run --suite evaluation/v3-expanded-source-cases.json --out my-run-012 --ack-local-transfer
```

도구는 127.0.0.1의 catalog/search/explain만 허용하고 프록시/리디렉션을 거부합니다. 검색 0건·범위 제한·잘못된 범위 응답은 설명 POST를 하지 않습니다. 자동 재시도/유료 전환 없음, 기존 결과 폴더 덮어쓰기 없음. API 왕복 시간은 순수 추론 속도나 GPU 벤치마크가 아닙니다.

`human-review.csv`에 문장 정확성·실제 인용 뒷받침·거절 적절성을 PASS/FAIL/UNCLEAR로 평가하고 판단 근거를 적습니다. 질문/결과에 비밀·개인정보를 넣지 마세요. 실패·502·503·검색 누락·모델 거절도 보존합니다. [후속 단계 기준](NEXT_STAGES_GATES.md)에 따라 문항 교정과 V4→V7을 별도 변경으로 진행합니다. V8은 범위 밖입니다.
