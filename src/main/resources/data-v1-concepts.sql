-- One hand-labelled concept per current holdout question; stable keys allow more items per concept later.
-- These are editorial labels, NOT validated psychometric dimensions.
MERGE INTO diagnostic_concept_tags (question_id, concept_key, concept_title) KEY (question_id) VALUES
(111, 'JAVA_RESOURCES', 'try-with-resources와 리소스 종료'),
(112, 'JAVA_EQUALS', '문자열 내용 비교'),
(113, 'JAVA_LIST_IMMUTABLE', '수정 불가 리스트와 원소'),
(114, 'JAVA_INTERFACE_TEST', '인터페이스와 테스트 대역'),
(211, 'SPRING_PATH_VARIABLE', '경로 변수 바인딩'),
(212, 'SPRING_CONSTRUCTOR_DI', '생성자 의존성 주입'),
(213, 'SPRING_DTO_VALIDATION', '요청 DTO 검증'),
(214, 'SPRING_TRANSACTION', '서비스 트랜잭션 경계'),
(311, 'DB_COUNT_NULL', 'COUNT와 NULL 처리'),
(312, 'DB_HAVING', '집계 결과 필터링'),
(313, 'DB_FOREIGN_KEY', '외래 키와 참조 무결성'),
(314, 'DB_INDEX_TRADEOFF', '인덱스의 읽기·쓰기 비용');

-- Backfill previously saved items once, without altering scores, answers, explanations or existing labels.
INSERT INTO diagnostic_item_concepts (session_id, question_id, concept_key, concept_title)
SELECT d.session_id, d.question_id, t.concept_key, t.concept_title
  FROM diagnostic_items d JOIN diagnostic_concept_tags t ON t.question_id = d.question_id
 WHERE NOT EXISTS (SELECT 1 FROM diagnostic_item_concepts snap
                    WHERE snap.session_id = d.session_id AND snap.question_id = d.question_id);
