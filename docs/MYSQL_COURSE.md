# 7차 MySQL 전문 학습실
/learn/#/mysql: 10단원, 6개 실제 SELECT 채점 문제, 각 문제 공개/추가 데이터셋 2개. 결과 행과 열의 순서 및 NULL을 정확히 비교. 학습 기록 H2와 실제 MySQL 실행을 분리한다. 신규 읽기/제출만 H2에 기록, 기존 H2 SQL 문제는 그대로 유지. AI 호출 없음.
MySQL 8.4.6 전용 로컬 Docker Compose. 포트 33316은 loopback에만 바인딩. 학습 앱은 course_a/b SELECT 전용 계정으로 각 데이터셋에 연결하며 운영 DB 주소, root, operator는 사용하지 않는다. 고정 자격은 공개된 폐기 가능한 실습 전용이며 실제 데이터·비밀번호를 넣지 않는다. 단일 SELECT/WITH 제한, 다중 문장·파일 권한·변경 권한 차단, 연결/쿼리 제한, 결과 제한. 보안 경계는 DB 권한과 전용 컨테이너이며 문자열 검사만으로 보안이 보장되지 않는다. 임의 사용자에게 공개하지 않는다. 추가 데이터셋은 저장소에 있으므로 시험용 비밀이 아니다.
준비: docker compose -f labs/mysql-course/compose.yml up -d --wait. PowerShell $env:MYSQL_COURSE_ENABLED="true"; mvn spring-boot:run. 종료: docker compose -f labs/mysql-course/compose.yml down -v. 기존 운영 MySQL에 연결 금지.
DDL/DML, 인덱스, MVCC, 잠금은 별도 course_lab에서 신뢰된 테스트 코드로 검증한다. 브라우저는 변경 SQL을 실행하지 않는다. 결과 비교는 제한된 데이터에 대한 관찰이지 완전한 정답 증명이 아니다. MySQL 8.0 계열의 모든 동작과 동일하다는 보장도 없다. Spring JPA 실습 자체는 여전히 H2, MySQL 전환/성능 부하는 후속 범위.

실제 테스트: `MYSQL_SMOKE=true MYSQL_COURSE_ENABLED=true mvn -Dskip.frontend=true -Dtest=MysqlRealTest test` (Bash), PowerShell은 $env: 설정을 사용. 실제 MySQL 8.4 서버 버전, 6개 정답/12 데이터 케이스, 읽기 계정 쓰기 및 다른 스키마 접근 거부, FK/CHECK, PreparedStatement, 인덱스 메타데이터/EXPLAIN, rollback/MVCC, lock timeout/deadlock을 검증한다. 단원 예제는 채점 문제 정답과 다른 예시로 구성한다. SQL 문법 및 실행 제한 오류는 점수로 저장하지 않는다. CI와 사용자의 PC, 실무 성능은 별개다.

## 7차 보완: 변경 SQL 및 JPA
DDL/DML/트랜잭션 3문제는 고정된 실습 문법만 허용하고 course_mutation의 stock/reservations를 실행 전후 초기화한다. DDL은 실제 PK/FK/CHECK 위반으로, DML은 두 초기 재고와 최종 행으로, 트랜잭션은 독립 연결의 가시성과 rollback/commit으로 검증한다. 임의 DDL 콘솔이나 운영 DB 권한은 제공하지 않는다. 이전 compose 실습 볼륨은 down -v 후 재생성해야 신규 계정이 만들어진다. Spring 독립 프로젝트의 mysql 프로필은 course_jpa 전용 DB만 사용하며 Hibernate create-drop으로 폐기된다. H2 기본 실행은 유지한다.

7차 보완: MySQL 코치는 명시 동의 후 현재 SQL/공개 단원 자료를 한 번 로컬 Ollama로 전달한다. 실제 채점 결과를 읽거나 실행하지 않는 정적 검토이며, 결과·실행 계획·성능을 지어내지 않도록 요청한다. 통합 복습은 기존 일정과 Spring/MySQL 현재 revision 제출의 규칙 기반 복습일을 읽기 전용으로 제공한다. 신규 예측/채점은 별도 평가 근거로 학습 분석에도 나타난다. AI 설명은 저장되지 않는다.

## 자유 SQL 및 EXPLAIN
별도 mysql-playground 엔드포인트는 명시 활성화 후 매 요청 새 MySQL 컨테이너(네트워크 없음, 임시 데이터, 호스트 마운트 없음, 제한 계정, 시간/출력/CPU/메모리 제한)에서 SQL 스크립트를 실행한다. 사용자 지정 테이블·DDL/DML/트랜잭션 가능, 관리자·파일·외부 연결은 범위 밖. 자유 실험은 채점이나 기록에 합산하지 않는다. 로컬 단일 사용자 전용이며 Docker 자체를 완전한 보안 경계로 간주하지 않는다. 선택한 EXPLAIN은 읽기 전용 공개 스키마에서 서버가 직접 실행해 모델에 전달하고 원본도 표시한다. 일반 EXPLAIN은 추정 계획이며 실행 시간 측정이 아니다.
