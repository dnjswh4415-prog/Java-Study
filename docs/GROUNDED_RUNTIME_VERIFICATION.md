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

## 남은 범위
MySQL 실행 검증은 실제 제품/버전 확인과 전용 격리 환경에서만 확장한다. H2 결과를 MySQL 근거로 쓰지 않는다. 고정 실험은 일반화, 성능, 모든 예외 및 사용자 환경 검증을 대신하지 않는다. 실제 로컬 모델 정확도, 49개 단원 내용의 독립 검토, 장기 학습 효과는 별도 과제다.
