# 예약 수량, 변경 감지, 롤백

Spring 실습실의 jpa와 transaction에서 서비스가 끝난 뒤의 수량을 예측한다.
ItemService.reserve가 실제로 관리 엔티티를 바꾼 직후 ReservationAudit 대역에서 같은 ID를 조회한다.
JDBC 조회로 flush 전후 값을 읽고, 정상 반환과 런타임 예외 전파 뒤 다시 읽는다.

| 관찰 시점 | 관리 객체 | JDBC | 트랜잭션 |
|---|---|---|---|
| 호출 전 | 미관찰 | 5 | 없음 |
| 변경 직후 | 3 | 5 | 활성 |
| 명시적 flush 후 | 3 | 3 | 활성 |
| 정상 반환 후 | 미관찰 | 3 | 없음 |
| 예외 전파 후 | 미관찰 | 5 | 없음 |

H2 메모리 DB 실험이다. 실제 감사 저장소 호출, 다른 연결의 가시성, MySQL은 이 실험의 대상에서 제외했다.
TxProbe는 외부 호출과 자기 호출에 대한 별도 실험이다. 프록시 밖에서 시작해 내부에서 활성 여부를 측정한다.
화면의 코드 조각은 관찰 지점을 설명하며 브라우저에서 실행하지 않는다.

저장소 루트에서 mvn -f labs/spring-boot-course/pom.xml test 실행.
RollbackLabTest가 화면 JSON과 측정값을 비교한다. 11건 통과, 별도 MySQL 테스트 1건 생략.
React 104건 통과 및 빌드 성공. Vite의 기존 대형 번들 경고는 남아 있다.

## HTTP 요청의 분기 확인

홈의 Spring 요청 추적 또는 Spring MVC·계층 단원에서 /learn/#/execution-trace/http로 이동한다. 요청 수량을 고르고 응답을 예측한다. 컨트롤러 메서드가 선택되는 순간과 실제로 호출되는 순간을 구분하는 것이 첫 목표다.

| 수량 | 응답 | 관찰한 애플리케이션 호출 | 최종 재고 | 예약 건수 |
|---|---|---|---|---|
| 2 | 201 | create → reserve → lockById → findByProductIdAndRequestKey → saveAndFlush | 3 | 1 |
| 0 | 400 INVALID_INPUT | create가 선택됐지만 입력 검증에서 중단되어 위 다섯 메서드 모두 호출되지 않음 | 5 | 0 |
| 6 | 409 STOCK_CONFLICT | create → reserve → lockById → findByProductIdAndRequestKey | 5 | 0 |

각 요청은 재고 5개와 빈 예약 목록으로 시작한다. 0개와 6개는 결과로 남은 재고가 같다. 왜 한 요청만 DB 조회가 필요한지 설명하고 직접 수량 검증과 재고 검증을 구분해 구현해 본다.

scripts/verification/reservation/HttpJourneyTest.java는 임시 H2와 MockMvc를 사용한다. 실제 Spring 빈을 감싼 스파이로 다섯 메서드의 호출 순서를 비교하고, 선택된 핸들러와 예외 유형, 응답 내용, 요청 종료 후 재고와 예약 건수를 검사한다. 프런트엔드와 검사가 frontend/src/httpJourney.json을 공유한다. 코드 발췌, 프록시와 트랜잭션 설명은 해설이다. 개별 SQL의 시점, 실제 네트워크, MySQL, 학습자의 제출 코드는 이 화면에서 측정하지 않는다. 예측 답은 저장하지 않는다.

python -B scripts/verification/verify_seat_example.py로 예약 6건과 좌석 12건이 통과했다. HttpJourney.test.tsx는 세 경로, 수량 변경과 재선택, 뒤로 가기와 초기화를 검사한다.
