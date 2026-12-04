-- V1: one independently authored scenario per existing concept, not shuffled copies.
-- Add only new ids; existing question text, answer keys and saved sessions are unchanged.
MERGE INTO questions
(id, topic_id, prompt, option_a, option_b, option_c, option_d, correct_choice, explanation) KEY (id) VALUES
(115,1,'AutoCloseable을 구현한 A와 B를 try (A a = new A(); B b = new B())로 순서대로 생성했습니다. 생성과 본문이 정상 종료되고 close도 예외를 던지지 않을 때 종료 호출 순서는?', 'A 다음 B', 'B 다음 A', 'A만 종료', 'GC가 결정하므로 순서가 없다',2,'try-with-resources는 리소스를 선언한 역순으로 종료하므로 b.close() 다음 a.close()입니다. 생성과 종료의 예외 상황은 이 문항에서 제외했습니다.'),
(116,1,'String a = new String("coach"); String b = new String("coach");일 때 a == b와 a.equals(b)의 결과는 순서대로?', 'true, true', 'true, false', 'false, false', 'false, true',4,'new로 각각 생성한 String 객체의 참조는 다르므로 ==는 false입니다. 문자열 내용은 같으므로 equals는 true입니다.'),
(117,1,'StringBuilder name = new StringBuilder("A"); var names = java.util.List.of(name); name.append("B"); 이후 names.get(0).toString()의 결과는?', 'AB', 'A', 'append에서 UnsupportedOperationException', 'List.of에서 컴파일 오류',1,'List.of는 리스트의 추가·삭제·원소 교체를 막지만 원소 객체를 복제하거나 불변으로 만들지 않습니다. 같은 StringBuilder를 변경했으므로 내용은 AB입니다.'),
(118,1,'ReportService가 생성자에서 Mailer 인터페이스를 받고 메일 전송을 위임합니다. 실제 메일 없이 호출 내용을 확인하는 단위 테스트의 구성으로 적절한 것은?', '실제 SMTP 서버를 반드시 실행한다', 'ReportService 안에서만 실제 Mailer 구현을 new로 생성한다', '호출 내용을 저장하는 Mailer 테스트 구현을 생성자로 전달한다', 'Mailer의 모든 메서드를 static으로 바꾼다',3,'서비스가 인터페이스로 협력 객체를 받으면 같은 계약의 테스트 구현을 전달해 외부 메일 전송 없이 호출을 관찰할 수 있습니다. 인터페이스 자체가 테스트를 자동 수행하지는 않습니다.'),
(215,2,'@GetMapping("/orders/{orderId}") 메서드에서 GET /orders/42?orderId=99 요청의 경로 값 42를 Long 인자로 받으려 합니다. 적절한 선언은?', '@RequestParam("orderId") Long id', '@PathVariable("orderId") Long id', '@RequestBody Long id', '@RequestHeader("orderId") Long id',2,'@PathVariable("orderId")는 URI 경로의 42를 바인딩합니다. @RequestParam은 이 요청의 쿼리 매개변수 99를 대상으로 하므로 다릅니다.'),
(216,2,'서비스의 생성자가 OrderService(Repository repo)이고 repo를 final 필드에 저장합니다. Spring 컨테이너 없이 단위 테스트에서 테스트용 저장소를 주입하는 방법은?', 'final을 제거해야만 한다', '@Autowired 필드를 추가해야만 한다', '전역 static 저장소를 반드시 만든다', 'Repository를 구현한 대역을 new OrderService(fakeRepo)에 전달한다',4,'생성자 주입은 컨테이너 밖에서도 일반 객체 생성으로 의존성을 전달할 수 있습니다. final 필드는 생성자에서 한 번 초기화할 수 있으므로 제거할 필요가 없습니다.'),
(217,2,'Bean Validation이 설정된 Spring MVC에서 @Valid @RequestBody CreateRequest를 받습니다. DTO의 name에 @NotBlank가 선언되어 있고 name이 공백뿐인 문자열일 때 옳은 설명은?', '제약 위반이며 검증 오류 처리 대상이다', '@Valid가 공백을 자동으로 정상 이름으로 바꾼다', '서비스의 정상 실행과 저장이 보장된다', '@NotBlank는 null만 검사하므로 공백은 허용된다',1,'@NotBlank는 공백뿐인 문자열을 허용하지 않습니다. @Valid로 DTO 제약 검사를 요청하면 검증 오류 처리 대상이 됩니다. 오류 응답의 구체 형태는 컨트롤러 서명과 예외 처리 설정에 따라 달라집니다.'),
(218,2,'외부에서 트랜잭션 프록시를 통해 호출한 서비스 메서드가 같은 DB 트랜잭션으로 재고 변경 후 예약 저장을 합니다. 기본 롤백 규칙이며 예약 저장에서 RuntimeException이 밖으로 전파될 때 DB 변경은?', '재고 변경만 반드시 커밋된다', 'HTTP 응답만 취소되고 DB는 항상 커밋된다', '해당 트랜잭션의 DB 변경이 함께 롤백된다', '기본 규칙에서는 RuntimeException이 롤백을 일으키지 않는다',3,'같은 트랜잭션에 참여한 DB 변경은 기본 규칙에서 밖으로 전파된 RuntimeException으로 롤백됩니다. 프록시 호출과 동일 DB 트랜잭션을 전제하며 외부 API 호출의 취소까지 보장하지는 않습니다.'),
(315,3,'테이블의 amount 값이 세 행에 각각 10, NULL, 20이고 WHERE 조건이 없습니다. SELECT COUNT(*), COUNT(amount) 결과는?', '2, 2', '3, 2', '3, 3', '2, 3',2,'COUNT(*)는 세 입력 행을 모두 세고 COUNT(amount)는 NULL을 제외한 두 값을 셉니다. NULL을 0으로 바꿔 세는 함수가 아닙니다.'),
(316,3,'부서별 급여 합계를 구한 뒤 합계가 1000을 초과하는 부서만 남기려 합니다. SELECT dept, SUM(salary) FROM employees GROUP BY dept 뒤에 올 조건은?', 'WHERE SUM(salary) > 1000', 'ORDER BY SUM(salary) > 1000', 'LIMIT 1000', 'HAVING SUM(salary) > 1000',4,'HAVING은 그룹별 집계 결과를 필터링합니다. WHERE는 집계 전에 개별 행을 고르고 ORDER BY는 정렬하므로 이 요구와 다릅니다.'),
(317,3,'customers(id)가 기본 키이고 현재 id=1만 있습니다. orders.customer_id가 customers(id)를 참조하는 즉시 검사 외래 키일 때 다른 변경 없이 customer_id=9인 주문을 INSERT하면?', '참조 대상이 없어 외래 키 제약 위반이다', 'customers에 id=9가 자동 생성된다', 'customer_id가 자동으로 NULL로 바뀐다', '외래 키는 조회에만 관여하므로 항상 성공한다',1,'NULL이 아닌 외래 키 값 9에 해당하는 대상 키가 없으므로 제약 위반입니다. 외래 키는 참조 행을 자동 생성하거나 입력 값을 자동 수정하지 않습니다.'),
(318,3,'조회에서 거의 사용하지 않는 열의 인덱스를 유지하면서 INSERT와 해당 열 UPDATE가 매우 빈번합니다. 유지 여부를 판단하는 근거로 적절한 것은?', '인덱스는 쓰기 비용이 없으므로 무조건 유지한다', '인덱스가 있으면 모든 조회가 반드시 사용한다', '실제 실행 계획·조회 이득과 인덱스 갱신·저장 비용을 함께 측정한다', '인덱스를 없애면 외래 키도 항상 자동 제거된다',3,'인덱스는 테이블 변경 시 동기화 비용과 저장 공간이 필요하며 실행 계획에서 사용하지 않을 수도 있습니다. 사용 빈도와 실제 비용·효과를 확인해야 하며 무조건 삭제하라는 뜻은 아닙니다.');

-- Links below are editorial references, not RAG or validation of an AI answer.
MERGE INTO question_meta
(question_id, track, difficulty, prerequisite_concept_id, source_url, version_label) KEY (question_id) VALUES
(115,'DIAGNOSTIC','BASIC',NULL,'https://docs.oracle.com/javase/tutorial/essential/exceptions/tryResourceClose.html','Java 21 (JDK 8 tutorial reference)'),
(116,'DIAGNOSTIC','BASIC',NULL,NULL,'Java 21'),
(117,'DIAGNOSTIC','BASIC',NULL,'https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/List.html','Java 21'),
(118,'DIAGNOSTIC','BASIC',NULL,NULL,'Java 21'),
(215,'DIAGNOSTIC','BASIC',NULL,'https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-requestmapping.html','Spring MVC (unversioned reference)'),
(216,'DIAGNOSTIC','BASIC',NULL,NULL,'Spring constructor DI / plain Java'),
(217,'DIAGNOSTIC','BASIC',NULL,'https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html','Spring MVC / Bean Validation'),
(218,'DIAGNOSTIC','BASIC',NULL,'https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html','Spring default rollback rules'),
(315,'DIAGNOSTIC','BASIC',NULL,'https://www.postgresql.org/docs/17/functions-aggregate.html','SQL concept (PostgreSQL 17 reference)'),
(316,'DIAGNOSTIC','BASIC',NULL,NULL,'SQL concept'),
(317,'DIAGNOSTIC','BASIC',NULL,'https://www.postgresql.org/docs/17/ddl-constraints.html','SQL concept (PostgreSQL 17 reference)'),
(318,'DIAGNOSTIC','BASIC',NULL,'https://www.postgresql.org/docs/17/indexes-intro.html','SQL concept (PostgreSQL 17 reference)');

-- Inherit each paired item's stable concept label and curated practice target.
MERGE INTO diagnostic_concept_tags (question_id, concept_key, concept_title) KEY (question_id)
SELECT q.id, tag.concept_key, tag.concept_title
  FROM questions q JOIN diagnostic_concept_tags tag ON tag.question_id = q.id - 4
 WHERE q.id IN (115,116,117,118,215,216,217,218,315,316,317,318);
MERGE INTO diagnostic_practice_links (diagnostic_question_id, practice_question_id) KEY (diagnostic_question_id)
SELECT q.id, link.practice_question_id
  FROM questions q JOIN diagnostic_practice_links link ON link.diagnostic_question_id = q.id - 4
 WHERE q.id IN (115,116,117,118,215,216,217,218,315,316,317,318);
