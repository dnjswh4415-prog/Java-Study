-- V1: five missing concept-specific practice exercises; existing question ids/text/keys stay unchanged.
MERGE INTO questions
(id, topic_id, prompt, option_a, option_b, option_c, option_d, correct_choice, explanation) KEY (id) VALUES
(106,1,'try-with-resources에서 리소스 생성은 성공했고, 본문이 RuntimeException을 던졌습니다. close() 자체는 정상 종료합니다. 블록을 빠져나갈 때 옳은 설명은?',
 '예외가 발생했으므로 close()는 호출되지 않는다', '예외가 있어도 close()가 호출되고 본문의 예외가 전파된다', 'close()를 호출하려면 catch에서 반드시 수동 호출해야 한다', 'GC가 실행될 때까지 종료가 연기된다',2,
 'try-with-resources는 본문이 예외로 끝나도 생성된 리소스의 close()를 호출합니다. 이 문항에서는 close()가 정상 종료하므로 본문의 RuntimeException이 전파됩니다. 종료도 실패하는 suppressed exception 상황은 별도입니다.'),
(107,1,'String expected = new String("ready"); String input = new String("ready");입니다. if (input == expected)가 실행되지 않았습니다. null은 없다는 전제에서 문자열 내용으로 판단하도록 고치려면?',
 'input.hashCode() == expected.hashCode()만 비교한다', 'input.length() == expected.length()만 비교한다', 'input.toString() == expected.toString()으로 바꾼다', 'input.equals(expected)로 비교한다',4,
 '두 new 표현식이 만든 참조는 다르지만 내용은 같습니다. String.equals는 내용 동등성을 비교합니다. 길이나 해시 코드가 같다는 것만으로 문자열 내용이 같다고 보장할 수 없습니다.'),
(206,2,'@GetMapping("/books/{bookId}")에서 GET /books/17?edition=2를 처리합니다. 경로의 17과 쿼리의 2를 각각 받는 선언은?',
 '@RequestParam("bookId") Long id, @PathVariable("edition") int edition', '@RequestBody Long id, @RequestBody int edition', '@PathVariable("bookId") Long id, @RequestParam("edition") int edition', '@RequestHeader("bookId") Long id, @RequestHeader("edition") int edition',3,
 '@PathVariable은 URI 템플릿의 bookId를, @RequestParam은 쿼리 매개변수 edition을 바인딩합니다. 이름을 명시해 자바 매개변수명 보존 설정에 의존하지 않습니다.'),
(306,3,'고객을 orders와 LEFT JOIN한 뒤 고객별 주문 수를 구합니다. 주문이 없는 고객도 0건이어야 합니다. orders.id는 NULL이 아닌 기본 키일 때 적절한 집계는?',
 'COUNT(o.id)', 'COUNT(*)', 'COUNT(c.id)', 'SUM(1)',1,
 '일치하는 주문이 없는 고객의 결합 행에서는 오른쪽 o.id가 NULL입니다. COUNT(o.id)는 이 NULL을 제외해 0을 반환합니다. COUNT(*)와 COUNT(c.id)는 남아 있는 고객의 결합 행도 세므로 주문이 없어도 1이 됩니다.'),
(307,3,'customers에는 기본 키 id=7만 있고, orders.customer_id는 NULL 허용 외래 키로 customers(id)를 즉시 검사합니다. 다른 제약·트리거·변경이 없을 때 허용되는 입력 값은?',
 '9만 허용된다', '7과 9는 허용되고 NULL은 금지된다', '모든 정수가 허용된다', '7과 NULL은 허용되고 9는 거부된다',4,
 '비NULL 외래 키 값은 참조 대상 키에 존재해야 하므로 7은 허용되고 9는 거부됩니다. 이 문항은 단일 열이며 NULL을 허용하므로 NULL 자체는 참조 대상 행 없이도 허용됩니다. NOT NULL 제약을 추가하면 NULL 허용 여부가 달라집니다.');

MERGE INTO question_meta
(question_id, track, difficulty, prerequisite_concept_id, source_url, version_label) KEY (question_id) VALUES
(106,'PRACTICE','BASIC',104,'https://docs.oracle.com/javase/tutorial/essential/exceptions/tryResourceClose.html','Java 21 (JDK 8 tutorial reference)'),
(107,'PRACTICE','BASIC',105,NULL,'Java 21'),
(206,'PRACTICE','BASIC',202,'https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-requestmapping.html','Spring MVC (unversioned reference)'),
(306,'PRACTICE','INTERMEDIATE',304,'https://www.postgresql.org/docs/17/functions-aggregate.html','SQL concept (H2 examples / PostgreSQL 17 reference)'),
(307,'PRACTICE','BASIC',301,'https://www.postgresql.org/docs/17/ddl-constraints.html','SQL concept (H2 examples / PostgreSQL 17 reference)');

MERGE INTO concept_cards
(id, topic_id, practice_question_id, title, why_it_matters, practical_example, misconception, example_code) KEY (id) VALUES
(106,1,106,'예외 발생 시 리소스 종료','예외가 발생하는 실행 경로에서도 사용한 자원을 종료해야 합니다.','try-with-resources의 본문이 실패해도 성공적으로 생성된 리소스를 닫습니다.','본문에 예외가 생기면 close가 생략되는 것은 아닙니다. close 자체의 예외 처리도 별도로 이해해야 합니다.',NULL),
(107,1,107,'문자열 참조와 내용 비교','입력과 기준값의 내용이 같은지 비교할 때 참조 비교와 구분합니다.','서로 다른 new String 객체도 내용이 같으면 equals가 true입니다.','해시 코드나 길이가 같은 것만으로 문자열 내용의 동등성을 보장하지 않습니다.','new String("ready").equals(new String("ready"))'),
(206,2,206,'경로 변수와 쿼리 매개변수','URL의 경로와 쿼리에서 값을 가져오는 위치를 구분합니다.','/books/17?edition=2에서 PathVariable로 17, RequestParam으로 2를 받습니다.','PathVariable은 쿼리 매개변수를 읽는 애너테이션이 아닙니다.',NULL),
(306,3,306,'COUNT와 NULL·외부 조인','오른쪽 행이 없는 LEFT JOIN 결과를 주문 1건으로 잘못 세지 않도록 합니다.','주문 없는 고객도 보존하면서 COUNT(o.id)로 주문 수 0을 구합니다.','COUNT(*)가 언제나 실제 주문 수와 같은 것은 아닙니다.',NULL),
(307,3,307,'외래 키와 NULL 허용','참조 무결성과 필수 입력 제약의 차이를 구분합니다.','대상에 없는 비NULL 키는 거부하지만 NULL 허용 외래 키의 NULL은 허용할 수 있습니다.','외래 키를 선언한 것만으로 NOT NULL까지 선언되는 것은 아닙니다.',NULL);

-- Editorial content correspondence only; these are not validated learner mastery dimensions.
MERGE INTO practice_concept_tags (question_id, concept_key) KEY (question_id) VALUES
(106,'JAVA_RESOURCES'),(107,'JAVA_EQUALS'),(103,'JAVA_LIST_IMMUTABLE'),(102,'JAVA_INTERFACE_TEST'),
(206,'SPRING_PATH_VARIABLE'),(201,'SPRING_CONSTRUCTOR_DI'),(204,'SPRING_DTO_VALIDATION'),(203,'SPRING_TRANSACTION'),
(306,'DB_COUNT_NULL'),(305,'DB_HAVING'),(307,'DB_FOREIGN_KEY'),(302,'DB_INDEX_TRADEOFF');

-- Changes affect new diagnostics; saved session link snapshots remain untouched.
MERGE INTO diagnostic_practice_links (diagnostic_question_id, practice_question_id) KEY (diagnostic_question_id) VALUES
(111,106),(115,106),(112,107),(116,107),(211,206),(215,206),(311,306),(315,306),(313,307),(317,307);
