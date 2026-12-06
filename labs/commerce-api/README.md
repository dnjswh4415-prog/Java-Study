# Commerce API — 12차 실무 검증 프로젝트
Java 21 / Spring Boot 3.5.12 / Spring Security / JDBC / H2 또는 MySQL 8.4. 운영 결제/실제 PG 없음. 로컬 단일 사용자 실습용이며 운영 서비스 배포 금지.
## 실행 및 검증
- H2: 저장소 루트에서 `mvn -f labs/commerce-api/pom.xml test`.
- 실제 MySQL: 기존 course compose를 신규 DB가 포함된 init.sql로 준비한 뒤 PowerShell `$env:MYSQL_SMOKE="true"`, `mvn -f labs/commerce-api/pom.xml -Dtest=MysqlCommerceContractTest test`. 테스트는 전용 course_commerce의 실습 데이터를 삭제한다. 운영 DB를 연결하지 말 것.
- API 실행은 `mvn -f labs/commerce-api/pom.xml spring-boot:run` (8082 loopback). MySQL 프로필 `-Dspring-boot.run.profiles=mysql` 사용 가능. 선택적으로 환경변수 LAB_ADMIN_PASSWORD(12자 이상/72 UTF-8바이트 이하)를 설정하면 최초 실행에 lab_admin 계정 생성; 기존 관리자 암호를 변경하지 않음. 임의 사용자는 관리자 권한 등록 불가. JWT 키는 프로세스별 무작위, 재시작하면 토큰 만료, 15분 TTL. 토큰 취소/refresh, 분산 세션, 로그인 속도 제한, TLS/운영 보안은 미구현.
## 학습과 변경 실험
1. 회원 등록·BCrypt·JWT: 인증/인가와 소유권 검증을 제거하면 어떤 테스트가 실패하는지 예상하고 실제 테스트.
2. 상품 등록·수정·비활성화·페이지 조회: 유효성 검증, 고유 SKU, 결정적 정렬. 삭제는 참조 이력 보존을 위한 비활성화.
3. 주문: 멱등 키와 요청 내용 비교, 회원 잠금 및 상품 잠금/조건부 재고 갱신, 가격 스냅샷. 다른 사용자 주문 조회 금지.
4. 모의 결제: 서버 금액 확인, 결제 고유키, 주문 상태, 중간 예외 주입 후 롤백. 외부 PG 원자성은 증명하지 않는다.
5. 실제 동시 재고: 8개 사용자, 재고 4개, 성공 4/실패 4, 최종 재고 0. 데이터 제약 및 FK도 확인.
6. AI 생성 코드 리뷰: 실무 요구를 먼저 문장으로 정의하고 한 번에 한 변경만 적용. 테스트를 수정하지 않고 실패를 재현한 뒤 수정. 테스트 자체도 검토. 실제 운영 처리량이나 모든 결함의 부재를 입증하지 않음.
테스트 결과는 Surefire XML, 브라우저 실무 프로젝트 화면에서 안내/보고서 확인. 사용자 소스를 코치 서버가 실행하지 않는다. 직접 IDE/CLI에서 검증. JPA 심화는 기존 spring-boot-course 실습에 유지하고 이 프로젝트는 SQL/JDBC 트랜잭션을 직접 관찰한다.

## Browser report
Use `python scripts/verification/check_commerce_project.py --engine H2 --out target/commerce-h2.json` or `--engine MYSQL --ack-disposable-db --out target/commerce-mysql.json`. Report is generated from fresh Surefire observations; failed builds without results produce no score. View via /learn/#/project-lab. The JSON is not a trusted attestation. Test data resets are guarded by dedicated JDBC URL/catalog. Request keys are canonical lowercase ASCII (digits, hyphen and underscore allowed), avoiding differing MySQL/H2 collation behavior. Project contracts also test concurrent duplicate requests.

## Actual MySQL finding and fix
The first MySQL contract run exposed a deadlock in concurrent orders (H2 had passed). Under REPEATABLE READ a locking lookup of a missing unique request key can acquire a gap lock before the product row, conflicting with concurrent inserts. Order/payment now explicitly use READ COMMITTED, lock the member first, read existing request keys without a gap-locking read, and acquire the product/order row before changes. Same-member operations are serialized by the member row; database unique constraints and conditional stock updates remain. Other deadlocks are still possible; API maps pessimistic-lock failures to retryable 503, not false success. The test still demands exactly four successful orders and four insufficient-stock conflicts, without accepting deadlocks as success. MySQL CHECK violation 3819 may translate to UncategorizedSQLException rather than DataIntegrityViolationException; tests check SQLSTATE/vendor code for the specific CHECK/FK violation and verify no rows were inserted.

13차 인증: access JWT 15분, opaque refresh 7일 절대 만료, SHA-256 해시만 저장, 갱신 회전 및 소비된 토큰 재사용 시 해당 세션 가족 폐기. JWT의 sid/generation/role을 DB에서 검증하여 갱신 전 access와 로그아웃 토큰을 즉시 거부. 키는 프로세스 재시작 시 변경. TLS/분산 운영·토큰 청소·속도 제한은 별도 과제. 인증 응답 no-store. 이 실습은 bearer JSON 토큰 방식이며 쿠키/브라우저 저장 정책은 별도 설계 필요.

13차 Toss Payments 테스트 전용 연동: LAB_TOSS_TEST_ENABLED=true 및 TOSS_TEST_SECRET_KEY=test_sk_... 또는 test_gsk_... 환경변수. 라이브 키 거부, 기본 OFF. /api/orders/{id}/pg/prepare가 서버 주문번호·금액 반환, 공식 테스트 결제창에서 인증한 paymentKey/orderId/amount를 /pg/confirm으로 제출. 승인 실패/타임아웃 이후 /pg/reconcile로 조회. 외부 호출 전 intent 저장, DB 트랜잭션 밖에서 고정 HTTPS API, 동일 멱등 키. 응답 식별자·금액·DONE 검증 후 로컬 주문/결제 원자 반영. PG 주문은 모의 결제로 우회 불가. 공식 문서 https://docs.tosspayments.com/reference 및 https://docs.tosspayments.com/guides/v2/get-started/payment-flow. CI는 PG 게이트웨이 모의 응답 및 실제 H2/MySQL 저장 검증이며 실제 외부 테스트 승인 미실행. 테스트 키 및 결제창 필요, 취소/환불·웹훅·자동 재조정·장기 미결제 재고 해제는 미구현. 운영 환경 배포 금지.

Local boundary filter rejects non-loopback peer addresses (does not trust X-Forwarded-For), declared bodies >16 KiB, and excessive login/register/refresh POST requests in fixed one-minute windows (60/30/60). Limits are process-local and not a production DDoS solution; chunked bodies need reverse-proxy limits. Never expose port 8082 through a public reverse proxy. For real deployment require TLS, credential/secret rotation, distributed rate limits, session cleanup, CORS/CSRF threat review, audit/log redaction, actual PG webhook validation and reconciliation, dependency scans, backups and independent security testing.

15차: 승인된 테스트 PG 전액 취소(/pg/refund), 취소 조회(/pg/refund/reconcile), 취소 기록(/pg/refund GET). 외부 호출 전 취소 의도 저장, 고정 멱등 키, CANCELED와 금액/식별자 검증, 부분 취소는 PENDING 유지. 승인 PAID는 과거 승인 이력이며 별도 환불 상태를 확인해야 한다. 출고 여부를 모르므로 자동 재고 복원 없음. 관리자 인증을 요구하는 로컬 웹훅 재현 /api/admin/pg-webhook-rehearsal은 알려진 식별자로 PG를 재조회하며 이벤트 본문에 따라 상태를 직접 변경하지 않는다. 실제 공개 웹훅 수신·서명 검증·비동기 재시도·부분 환불·출고 보상은 운영 과제. 테스트 키 전용. 공식 문서 https://docs.tosspayments.com/reference , https://docs.tosspayments.com/reference/using-api/security-checklist .
