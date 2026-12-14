# 주문 서비스의 생성과 종료

Spring Boot 학습실 ioc와 boot에서 다음 콜백을 예측한다.
BeanLifecycleTest는 웹 서버를 열지 않는 최소 Spring Boot 컨텍스트를 실행한다.
주문 서비스 생성자에 전달된 Gateway의 동일성과 서비스 싱글턴을 검사한다.
생성자, PostConstruct, Started, Runner, Ready, Closed, PreDestroy 중 선택한 지점만
beanTrace.json과 비교한다. Boot 전체 자동 설정이나 다른 빈의 상대 순서를 추론하지 않는다.

mvn -f labs/spring-boot-course/pom.xml test에서 12건 통과, MySQL 조건부 1건 생략.
이후 별도 일회용 MySQL 8.4.6에서 MysqlJpaLabTest 1건과 루트 MySQL 회귀 11건 통과.
React 105건 및 빌드 성공. 콜백 관찰 결과는 브라우저에서 재생만 한다.
