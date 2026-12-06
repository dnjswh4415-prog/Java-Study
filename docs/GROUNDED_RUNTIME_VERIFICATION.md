# 공식 근거 학습실: 실행 검증의 범위

기준: Java 21 / Spring Framework 6.2. AI 호출 없이 등록된 입력만 직접 실행한다. 사용자가 제공한 코드/SQL이나 모델 출력은 이 경로에서 실행하지 않는다.

| 카드 | 실제 확인 범위 |
| --- | --- |
| UNIT-string-value | 서로 다른 String 객체의 값/참조 |
| UNIT-deep-numbers | int 곱셈과 long 변환 시점 |
| J21-STREAM | 순차 filter/limit 소비와 지연 실행 |
| J21-OPTIONAL | orElseGet 공급자 호출 횟수 |
| J21-LIST | List.copyOf의 구조 변경과 가변 요소 공유 |
| J21-EQUALS | 해시 충돌과 서로 다른 Map 키 |
| UNIT-deep-resources | 역순 종료 및 억제 예외 |
| J21-FUTURE | thenCombine의 정상/예외 완료 |
| S62-TX | 독립 H2 JDBC의 기본 checked/runtime 롤백 |
| S62-PROXY | 외부 프록시 호출과 같은 객체 내부 호출 |

GET /api/workbench/grounded/experiments: 등록된 ID만 반환.
POST /api/workbench/grounded/experiment/{sourceId}: 카드의 분야와 허용 목록 확인 후 서버의 고정 실험 실행. Java 버전과 예상/실제 결과 및 범위를 반환.
Spring은 요청마다 고유한 임시 H2 및 별도 Spring 컨텍스트를 생성하고 폐기한다. 사용자의 저장 데이터 및 실제 MySQL을 건드리지 않는다.
PASS는 이 입력의 예상/관찰 일치만 뜻한다. FAIL은 불일치, UNVERIFIED는 지원 버전 외 실행 제외. AI 주장 전체의 의미적 사실성은 별도 검토 대상이다. 관련 카드 실험을 주장 옆에서도 실행할 수 있지만 PASS를 주장 인증으로 승격하지 않는다.

## 검증 명령
- mvn -B -Dskip.frontend=true -Dtest=GroundedExperimentTest test (Java 21)
- npm test (frontend)
- 기존 CI: 전체 Java/React, 실제 Chromium/Spring HTTP, MySQL 및 Docker 실습 회귀. 신규 실제 브라우저 시나리오는 AI 예산을 0으로 둔 상태로 Java Stream과 Spring 자기 호출을 실행한다.

## 실제 MySQL 8.4 실험 (기본 OFF)
로컬 Docker에 `mysql:8.4.6` 이미지를 준비한 뒤 `GROUNDED_MYSQL_ENABLED=true`로 서버를 실행한다. 이미지 자동 다운로드 없음. 매 실험마다 네트워크 없는 컨테이너와 임시 파일시스템을 사용하고 실행 후 제거를 시도한다. 호스트 포트/볼륨/기존 DB는 사용하지 않는다. 실행 슬롯 1개, 고정 SQL, 명령별 시간 및 출력 제한. 서버 `SELECT VERSION()`으로 8.4 계열 확인. CLI 세션 두 개로 동시성과 스냅샷을 재현한다.

| 카드 | 실제 확인 범위 |
| --- | --- |
| M84-INDEX / M84-EXPLAIN | 복합 인덱스 열 순서, 후보 인덱스, rows 추정값. 선택 인덱스와 추정값은 관찰 범위에 표시. |
| M84-COUNT | LEFT JOIN의 COUNT(*)와 COUNT(자식 ID) |
| M84-UNIQUE | nullable UNIQUE의 NULL 두 건과 비NULL 중복 오류 1062 |
| M84-MVCC | 두 세션의 RR=5,5 및 RC=4,2 |
| M84-TX | 잠금 대기 오류 1205 후 이전 갱신 유지 및 명시적 트랜잭션 종료 |
| M84-DEADLOCK | 두 세션의 교착 오류 1213 피해자 1명, 이전 갱신도 롤백 |

실제 실행 검증: `MYSQL_PLAYGROUND_SMOKE=true mvn -B -Dskip.frontend=true -Dtest=GroundedMysqlExperimentTest test` (Bash). Windows PowerShell은 `$env:MYSQL_PLAYGROUND_SMOKE='true'` 후 Maven 명령을 실행한다. CI의 기존 Docker SQL 실습 단계에 추가했다. 실험 미활성화, 실행 실패, 지원 버전 외 환경에서는 성공을 표시하지 않는다. MySQL 기동/정리에는 Docker 환경이 필요하다. 정리 실패 시 남아 있는 `spring-project-db-` 컨테이너를 직접 확인한다. H2 결과를 MySQL 근거로 쓰지 않는다.

## 남은 범위 고정 실험은 일반화, 성능, 모든 예외 및 사용자 환경 검증을 대신하지 않는다. 실제 로컬 모델 정확도, 49개 단원 내용의 독립 검토, 장기 학습 효과는 별도 과제다.


## AI 오답 구별 훈련 및 로컬 검토 모델 평가
- 편집된 고정 사례 36개(개념 12개 × 3개 판정). JAVA 18, SPRING 6, MYSQL 12. 실제 모델 생성 로그가 아니다.
- 판정: SUPPORTED_BY_SUMMARY(제공 요약에 부합), CONTRADICTED(모순), UNCERTAIN(요약만으로 판단 불가).
- 학습 화면은 선택 분야의 사례 순서를 섞고, 제출 후 정답·근거·실습을 제공한다. 학습 점수는 화면 세션의 연습 결과이며 DB 숙련도에 합산하거나 독립 시험으로 인증하지 않는다.
- GET /api/workbench/grounded/counterexamples?domain=JAVA, POST /api/workbench/grounded/counterexamples/grade. 임의 AI 답변의 자동 의미 판정 API가 아니다.
- 정답 라벨·해설은 로컬 모델에게 전송하지 않는다. 기존 /check-claims API를 호출해 실제 검색 근거와 세 주장만 보낸다.
- 실제 검토 모델 평가 (서버와 로컬 Ollama를 사용자가 먼저 활성화):
  `python scripts/verification/check_claim_review_local.py --domain JAVA --max-calls 2 --ack-local-transfer --out target/claim-review-java`
- 분야별 최대 1~6회 검토 요청(기본 2회, 한 번에 세 주장), 별도 검색은 모델 호출 없음. 자동 재시도 없음. 429에서는 중단하며 미채점 사례는 분모에서 누락하지 않는다. 기존 서버 AI 예산도 유지된다.
- observations.json에는 실제 응답 라벨/이유, HTTP 결과를 남기며 summary.json은 일치율, 평가 커버리지, 오답 또는 근거 부족에 대한 잘못된 지지 건수, 혼동 행렬을 구분한다. 실제 PC의 모델 정확도나 임의의 새 주장에 대한 보편적 검증을 보장하지 않는다.
- 테스트: Java GroundedCounterexampleTest, React 상호작용, Python test_claim_review_local. CI에서는 실제 모델을 호출하지 않는다.
