# 상품명 변경 오류 진단

Spring Boot 학습실의 JPA 단원에서 이름 변경 응답과 DB 재조회가 다른 이유를 찾는다.
수정 후보를 고르고 새로 읽힐 이름을 예측한 뒤 관찰 결과를 비교한다.
정확한 실패 예측과 실제 결함 수정 성공을 구분한다.

RenameDiagnosisTest는 Open EntityManager in View를 끄고 메모리 H2와 실제 Spring 빈을 사용한다.
원본, 별도 flush, 내부 호출은 Book을 반환하지만 저장값은 Pen이다.
외부 호출자가 트랜잭션 메서드를 직접 부르면 관리 상태가 유지되어 저장값도 Book이다.
각 경우 다른 상품을 만들고 메서드가 반환된 뒤 JDBC로 읽었다. 이 실습은 사용자 코드를 실행하지 않는다.

Spring 실습 Maven 13건 통과, MySQL 조건부 1건 생략. React 111건 통과, 프로덕션 빌드 성공.
