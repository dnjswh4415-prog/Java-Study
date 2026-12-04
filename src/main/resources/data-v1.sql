-- V1 additive seed: retain existing questions/diagnostic history; do not rewrite older rows.
MERGE INTO questions
(id, topic_id, prompt, option_a, option_b, option_c, option_d, correct_choice, explanation) KEY (id) VALUES
(113, 1, 'List.of로 만든 리스트에 가변 객체를 넣으면 어떻게 되나요?', '리스트와 원소의 상태가 모두 변경 불가능해진다', '리스트에 원소를 추가할 수 없지만 원소 객체의 상태는 바뀔 수 있다', '리스트에 원소를 자유롭게 추가할 수 있다', '가변 객체는 아예 넣을 수 없다', 2, 'List.of가 반환한 리스트의 구조는 수정할 수 없지만 원소 객체까지 자동으로 불변이 되지는 않습니다.'),
(114, 1, '인터페이스 타입을 생성자 매개변수로 받는 서비스를 테스트할 때 구현을 바꿔 끼우려면?', '서비스 내부에서 구현 객체를 직접 생성한다', '인터페이스를 삭제한다', '모든 필드를 static으로 만든다', '같은 인터페이스를 구현한 테스트 대역을 생성자로 전달한다', 4, '생성자에서 인터페이스 계약을 받으면 테스트에서 대역 구현을 전달하기 쉽습니다.'),
(213, 2, '입력 DTO 필드에 @NotBlank를 선언했을 때 컨트롤러 요청에서 그 제약을 검사하려면?', 'SQL에 NOT NULL만 추가한다', '@Valid 등으로 요청 DTO 검증을 요청한다', '@Repository를 DTO에 붙인다', '어떤 설정도 없이 항상 자동 검사된다', 2, 'DTO에 제약을 선언한 뒤 @Valid 등으로 검증을 요청해야 합니다. 유효성 실패 처리는 별도로 고려합니다.'),
(214, 2, '재고 감소와 예약 기록 저장을 한 업무 단위로 처리할 때 어느 위치의 트랜잭션 경계가 적절한가요?', 'CSS 파일', '브라우저만', '두 DB 작업을 묶는 서비스 메서드', 'HTTP 응답 헤더만', 3, '두 DB 변경을 같은 서비스 작업의 트랜잭션으로 묶어 중간 실패 시 함께 롤백하도록 설계합니다.'),
(313, 3, '외래 키 제약 조건의 대표적인 목적은?', '참조하는 값이 대상 키에 존재하는지 보장한다', '항상 모든 조회를 빠르게 한다', '행 수를 자동 집계한다', '모든 열의 NULL을 허용한다', 1, '외래 키는 참조 대상의 키 값과의 관계를 제약하여 참조 무결성을 돕습니다.'),
(314, 3, '쓰기 작업이 많은 열에 인덱스를 추가하기 전에 검토할 점은?', '인덱스의 유지 비용은 없다', '모든 쿼리가 반드시 더 빨라진다', '제약 조건을 모두 제거한다', '조회 이득과 공간·쓰기 유지 비용을 비교한다', 4, '인덱스는 조회를 도울 수 있으나 저장 공간과 쓰기·갱신 유지 비용이 생깁니다.');

MERGE INTO question_meta
(question_id, track, difficulty, prerequisite_concept_id, source_url, version_label) KEY (question_id) VALUES
(113,'DIAGNOSTIC','BASIC',NULL,NULL,'Java 21'),
(114,'DIAGNOSTIC','BASIC',NULL,NULL,'Java 21'),
(213,'DIAGNOSTIC','BASIC',NULL,NULL,'Spring Boot 3.5'),
(214,'DIAGNOSTIC','BASIC',NULL,NULL,'Spring Framework'),
(313,'DIAGNOSTIC','BASIC',NULL,NULL,'SQL concept'),
(314,'DIAGNOSTIC','BASIC',NULL,NULL,'SQL concept');

-- Hand-authored practice targets; no diagnosis-specific writes to attempts/review_schedules.
MERGE INTO diagnostic_practice_links (diagnostic_question_id, practice_question_id)
KEY (diagnostic_question_id) VALUES
(111,104),(112,105),(113,103),(114,102),
(211,202),(212,201),(213,204),(214,203),
(311,305),(312,305),(313,301),(314,302);
