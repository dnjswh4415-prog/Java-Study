# 트랜잭션 안에서 예외를 잡은 뒤 무엇이 남는가

Spring 학습실의 트랜잭션 단원에서 두 상품의 재고를 함께 예약한다. 바깥 Checkout.run은 A의 수량을 하나 줄인다. Writer는 B를 하나 줄인 뒤 AllocationFailure를 던진다. 바깥 메서드는 이 런타임 예외를 잡고 정상 종료를 시도한다. 각 행의 초기 수량은 5다.

## 실행 기록

| 경로 | 같은 JDBC 자원 | 예외 직전 B | catch에서 B | 바깥 rollbackOnly | 프록시 호출 결과 | 최종 A / B |
| --- | --- | --- | --- | --- | --- | --- |
| 별도 빈 REQUIRED | 예 | 4 | 4 | true | UnexpectedRollbackException | 5 / 5 |
| 별도 빈 REQUIRES_NEW | 아니요 | 4 | 5 | false | 정상 반환 | 4 / 5 |
| internal에서 this.independent | 예 | 4 | 4 | false | 정상 반환 | 4 / 4 |

같은 값 4를 읽어도 이후 결과는 다르다. REQUIRED는 안쪽 프록시가 참여한 트랜잭션에 롤백 표시를 남긴다. 바깥 프록시가 커밋하려 할 때 예외가 발생한다. REQUIRES_NEW는 안쪽 변경만 롤백하고 바깥 트랜잭션을 재개한다. 내부 호출은 새 경계를 만들지 않는다. 이 실험은 JDBC 갱신 직후 명시적으로 예외를 던졌다. DB 오류나 JPA 공급자가 직접 rollback-only를 설정한 상황까지 일반화할 수 없다.

두 재고 변경이 원자적이어야 한다면 실패를 전파하고 양쪽 수량을 재조회해 확인한다. 독립 커밋이 허용되는 작업에서는 별도 트랜잭션을 쓸 때 추가 연결 용량과 잠금 대기도 검토한다.

## 재현

```sh
mvn -f labs/spring-boot-course/pom.xml -Dtest=PropagationLabTest test
```

고정 테스트 빈과 독립 인메모리 H2만 사용한다. Spring의 실제 프록시 존재, DataSource에 바인딩된 자원의 동일성, 수량, 롤백 표시, 호출 결과를 확인하고 화면용 propagationEvidence.json과 비교한다. 화면의 코드는 제어 경로를 간추린 설명이다. 라이브 호출, MySQL 관찰, 사용자 제출 점수가 아니다.

[Spring 트랜잭션 전파 문서](https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/declarative/tx-propagation.html) · [프록시와 자기 호출](https://docs.spring.io/spring-framework/reference/6.2/core/aop/proxying.html)

## 검증 결과

고정 실험의 세 경로가 JSON과 일치했다. Spring 실습 모듈 15건 중 14건 통과, MySQL 전용 1건 건너뜀. React 127건, 빌드와 실행 JAR 패키징, 실제 Chromium·Spring·임시 H2의 390px 화면에서 세 경로의 예측·결과 비교까지 통과했다.
