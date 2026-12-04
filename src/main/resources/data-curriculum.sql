-- Six additional practice questions and six holdout diagnostic questions.
-- Existing 9 practice questions and their answers are unchanged.
MERGE INTO questions
(id, topic_id, prompt, option_a, option_b, option_c, option_d, correct_choice, explanation) KEY (id) VALUES
(104, 1, '체크 예외를 호출 메서드 안에서 처리하지 않는 경우 어떻게 해야 하나요?', '예외를 무시한다', 'throws로 선언해 호출자에게 전달한다', '항상 RuntimeException으로 바꾼다', '컴파일러가 자동으로 해결한다', 2, '체크 예외는 처리하거나 메서드의 throws 절에 선언해야 합니다.'),
(105, 1, 'equals가 true인 두 객체에 대해 hashCode의 요구 사항은?', '서로 다른 값을 반환해야 한다', '아무 값이나 반환해도 된다', '같은 값을 반환해야 한다', '항상 0이어야 한다', 3, '동등한 객체는 같은 해시 코드를 반환해야 해시 기반 컬렉션에서 일관되게 동작합니다.'),
(204, 2, '@RequestBody DTO의 Bean Validation 제약을 검사할 때 흔히 함께 쓰는 애너테이션은?', '@Autowired', '@Valid', '@Bean', '@Repository', 2, '@Valid는 입력 DTO의 제약 조건 검사를 요청합니다. 제약 자체와 오류 처리는 별도로 정의합니다.'),
(205, 2, '기본 프록시 방식에서 같은 서비스 객체의 this.otherMethod()가 @Transactional 메서드를 호출하면?', '항상 새 트랜잭션이 시작된다', '모든 트랜잭션이 롤백된다', '프록시를 우회하여 해당 호출의 트랜잭션 어드바이스가 적용되지 않을 수 있다', '컴파일 오류가 발생한다', 3, '기본 프록시 방식의 자기 호출은 프록시를 거치지 않아 호출 대상에 붙인 트랜잭션 어드바이스가 적용되지 않습니다.'),
(304, 3, 'LEFT JOIN에서 오른쪽에 일치하는 행이 없을 때 왼쪽 행은?', '결과에서 사라진다', '남고 오른쪽 열은 NULL로 표시된다', '두 행으로 복제된다', '오류가 난다', 2, 'LEFT JOIN은 왼쪽 행을 보존하고 일치하는 오른쪽 행이 없으면 해당 오른쪽 열을 NULL로 채웁니다.'),
(305, 3, '집계 결과에서 COUNT(*)가 2 이상인 그룹만 선택하는 절은?', 'ORDER BY', 'LIMIT', 'HAVING', 'INSERT', 3, 'HAVING은 GROUP BY로 만든 그룹의 집계 결과에 조건을 적용할 때 사용합니다.'),
(111, 1, 'try-with-resources 블록의 AutoCloseable 리소스는 언제 닫히나요?', '프로그램 종료 시에만', '블록을 벗어날 때 자동으로', 'GC가 실행될 때만', '호출자가 수동으로 닫을 때만', 2, 'try-with-resources는 블록을 떠날 때 리소스의 close를 호출합니다.'),
(112, 1, '문자열의 내용이 같은지 비교할 때 보통 사용하는 메서드는?', '==', 'hashCode', 'equals', 'toString', 3, 'equals는 문자열의 내용을 비교하고 ==는 참조가 같은지 비교합니다.'),
(211, 2, 'Spring MVC에서 URL 경로 변수 값을 메서드 인자로 받는 데 쓰는 것은?', '@RequestBody', '@Autowired', '@PathVariable', '@Repository', 3, '@PathVariable은 URI 템플릿에 있는 경로 변수 값을 메서드 인자로 바인딩합니다.'),
(212, 2, '필수 의존성을 명확히 주입하고 final 필드로 유지하기 쉬운 방식은?', '필드 주입', '생성자 주입', '정적 필드 할당', '전역 변수 조회', 2, '생성자 주입은 객체 생성 시 필수 의존성을 전달하며 필드를 final로 선언하기 쉽습니다.'),
(311, 3, 'COUNT(*)와 COUNT(column)의 차이로 옳은 것은?', 'COUNT(*)는 모든 행, COUNT(column)은 NULL이 아닌 값만 센다', '두 함수는 언제나 같다', 'COUNT(*)는 NULL인 행만 센다', 'COUNT(column)은 테이블을 삭제한다', 1, 'COUNT(*)는 행을 세고 COUNT(column)은 해당 열 값이 NULL이 아닌 행을 셉니다.'),
(312, 3, 'GROUP BY 뒤 집계가 끝난 그룹을 필터링할 때 사용하는 절은?', 'WHERE', 'HAVING', 'VALUES', 'DISTINCT만 가능', 2, 'HAVING은 집계한 그룹을 필터링하며 WHERE는 그룹화 전 행을 필터링합니다.');

-- Additional authored concept cards for the six new practice questions.
MERGE INTO concept_cards
(id, topic_id, practice_question_id, title, why_it_matters, practical_example, misconception, example_code) KEY (id) VALUES
(104,1,104,'체크 예외와 throws','호출자가 오류 처리를 결정해야 할 때 체크 예외를 선언합니다.','파일 입력 작업이 실패할 수 있으면 처리하거나 throws로 전달합니다.','throws 선언만 하면 예외가 해결되는 것은 아닙니다.','void load() throws java.io.IOException { throw new java.io.IOException(); }'),
(105,1,105,'equals와 hashCode 계약','동등한 객체를 해시 기반 컬렉션에서 일관되게 찾는 데 중요합니다.','같은 키로 취급할 두 값 객체는 같은 해시 코드를 반환해야 합니다.','같은 해시 코드라고 반드시 equals가 true인 것은 아닙니다.',NULL),
(204,2,204,'입력 DTO 검증','웹 진입점에서 입력 제약을 검사해 잘못된 요청을 구분합니다.','@Valid @RequestBody와 DTO의 @NotBlank를 함께 쓸 수 있습니다.','@Valid만 붙이면 모든 입력이 자동으로 안전해지지는 않습니다.',NULL),
(205,2,205,'트랜잭션 프록시 자기 호출','트랜잭션 경계가 실제 프록시 호출에서 작동하는지 이해합니다.','서비스의 외부 호출과 내부 this.method() 호출의 트랜잭션 적용이 다를 수 있습니다.','내부 호출 대상 메서드에 @Transactional을 붙인 것만으로 적용을 보장하지 않습니다.',NULL),
(304,3,304,'LEFT JOIN과 NULL','기준 테이블 행을 보존하며 연결된 데이터가 없을 때도 조회할 수 있습니다.','고객 목록과 주문 테이블을 LEFT JOIN하면 주문 없는 고객도 나올 수 있습니다.','오른쪽 테이블 조건을 WHERE에 추가하면 원치 않게 행이 빠질 수 있습니다.',NULL),
(305,3,305,'집계 후 HAVING','그룹별 집계 결과에 조건을 적용합니다.','부서별 COUNT(*)가 2 이상인 부서만 남길 때 HAVING을 사용합니다.','WHERE는 집계 전에 행을 필터링하며 HAVING과 같은 역할이 아닙니다.',NULL);

-- Version labels describe the learning target, not an assertion of formal certification.
-- Source URLs are attached only to the items checked against the linked official reference.
MERGE INTO question_meta
(question_id, track, difficulty, prerequisite_concept_id, source_url, version_label) KEY (question_id) VALUES
(101,'PRACTICE','BASIC',NULL,NULL,'Java 21'),
(102,'PRACTICE','BASIC',NULL,NULL,'Java 21'),
(103,'PRACTICE','BASIC',NULL,'https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/List.html','Java 21'),
(104,'PRACTICE','INTERMEDIATE',101,NULL,'Java 21'),
(105,'PRACTICE','INTERMEDIATE',102,NULL,'Java 21'),
(201,'PRACTICE','BASIC',NULL,'https://docs.spring.io/spring-framework/reference/core/beans/dependencies/factory-collaborators.html','Spring Framework'),
(202,'PRACTICE','BASIC',NULL,NULL,'Spring Boot 3.5'),
(203,'PRACTICE','BASIC',NULL,'https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html','Spring Framework'),
(204,'PRACTICE','INTERMEDIATE',202,NULL,'Spring Boot 3.5'),
(205,'PRACTICE','INTERMEDIATE',203,'https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html','Spring Framework'),
(301,'PRACTICE','BASIC',NULL,'https://www.postgresql.org/docs/17/ddl-constraints.html','SQL concept (PostgreSQL 17 reference)'),
(302,'PRACTICE','BASIC',NULL,'https://www.postgresql.org/docs/17/indexes.html','SQL concept (PostgreSQL 17 reference)'),
(303,'PRACTICE','BASIC',NULL,NULL,'SQL concept'),
(304,'PRACTICE','INTERMEDIATE',301,NULL,'SQL concept'),
(305,'PRACTICE','INTERMEDIATE',302,NULL,'SQL concept'),
(111,'DIAGNOSTIC','BASIC',NULL,NULL,'Java 21'),
(112,'DIAGNOSTIC','BASIC',NULL,NULL,'Java 21'),
(211,'DIAGNOSTIC','BASIC',NULL,NULL,'Spring Boot 3.5'),
(212,'DIAGNOSTIC','BASIC',NULL,NULL,'Spring Framework'),
(311,'DIAGNOSTIC','BASIC',NULL,NULL,'SQL concept'),
(312,'DIAGNOSTIC','BASIC',NULL,NULL,'SQL concept');

-- Directed learning progression used by BFS. Each edge is manually reviewed.
MERGE INTO concept_links (from_concept_id, to_concept_id) KEY (from_concept_id, to_concept_id) VALUES
(101,104),(102,105),(102,201),(201,202),(202,204),(303,203),(203,205),
(301,304),(301,302),(302,305);
