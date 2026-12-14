# 주문 서비스의 생성과 종료

Spring Boot 학습실 ioc와 boot에서 다음 콜백을 예측한다.
BeanLifecycleTest는 웹 서버를 열지 않는 최소 Spring Boot 컨텍스트를 실행한다.
주문 서비스 생성자에 전달된 Gateway의 동일성과 서비스 싱글턴을 검사한다.
생성자, PostConstruct, Started, Runner, Ready, Closed, PreDestroy 중 선택한 지점만
beanTrace.json과 비교한다. Boot 전체 자동 설정이나 다른 빈의 상대 순서를 추론하지 않는다.

mvn -f labs/spring-boot-course/pom.xml test에서 12건 통과, MySQL 조건부 1건 생략.
이후 별도 일회용 MySQL 8.4.6에서 MysqlJpaLabTest 1건과 루트 MySQL 회귀 11건 통과.
React 105건 및 빌드 성공. 콜백 관찰 결과는 브라우저에서 재생만 한다.

## Java CI의 Maven Central 요청 제한

#64 재실행에서 parent POM과 maven-jar-plugin을 받을 때 HTTP 429가 발생했다.
기존 ci_retry.py로 루트 테스트와 패키징을 감쌌다. 실제 Central 전송 실패 429에 한해 30초, 60초 대기 후
최대 두 번 더 시도한다. 컴파일·테스트 실패를 성공으로 바꾸거나 검사를 생략하지 않는다.
새 오류 형식을 포함한 Python 4개 테스트 및 로컬 래퍼를 통한 Spring 패키징이 통과했다.
브라우저 입력 실패는 같은 커밋에서 로컬 Chromium 재로드와 입력을 30회 반복했으나 재현되지 않았다.
