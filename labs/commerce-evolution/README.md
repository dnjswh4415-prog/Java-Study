# Commerce Evolution — 연속 실전 프로젝트 (V1/V2)
별도 Java 21 / Spring Boot 3.5.12 / JPA 학습 모듈. 기존 commerce-api, Spring 채점기, 사용자 H2 DB와 독립적이다. 서버에서 학습자 코드를 실행하지 않으며 IDE/CLI 전용이다. 운영 배포 금지.

## 시작 (Windows PowerShell 또는 터미널)
저장소 루트에서 Java 21, Maven, Python 3.11+, Docker Compose를 준비한다.
1. `python labs/commerce-evolution/training.py init` — workspace/source에 새 학습용 코드를 만든다. 기존 workspace는 덮어쓰지 않는다.
2. IDE로 workspace/source/com/example/evolution을 열어 ProductService의 TODO를 구현한다. 필요하면 다른 Java 파일을 변경하거나 추가할 수 있다. 참고 구현 src/main/java는 답안이므로 첫 시도 전에는 보지 않는 것을 추천한다.
3. `python labs/commerce-evolution/training.py verify --stage 1` — H2 빠른 피드백. 실패 보고서와 Surefire XML도 보존한다.
4. `docker compose -f labs/commerce-evolution/compose.yml up -d --wait` — 전용 로컬 MySQL 8.4.6, 포트 33317. **이 DB는 일회용이고 테스트는 테이블을 생성·삭제한다. 운영/사용자 DB를 연결하지 말 것.** tmpfs는 컨테이너 중단 시 사라진다.
5. `python labs/commerce-evolution/training.py verify --stage 1 --mysql` — 두 DB 통과 시 출력된 UUID를 기록한다.
6. 같은 workspace에서 MemberService TODO를 구현한다. V1 상품 API의 동작을 유지한다.
7. `python labs/commerce-evolution/training.py verify --stage 2 --mysql --baseline <V1 UUID>` — V1 5개 + V2 6개, 각 DB에서 누적 실행.
8. `docker compose -f labs/commerce-evolution/compose.yml down` — 전용 컨테이너 종료.
workspace/history/<UUID>/source, report.json, H2 및 MYSQL Surefire XML에 각 시도와 변경 파일 목록을 보존한다. V1 스냅샷을 복원하려면 현재 source를 별도로 백업하고 원하는 history의 source를 수동 복사한다. 자동 덮어쓰기나 삭제 없음.

## V1: 상품 조회
GET /api/products?page=0&size=20: 활성 상품만 ID 오름차순, 페이지 0~10000, size 1~100. 잘못된 값 400. 빈 페이지 [].
GET /api/products/{id}: id/name/price만 반환, 숨김/존재하지 않는 상품 404. DTO와 Entity를 분리하고 읽기 전용 트랜잭션을 검토한다.
학습 질문: DB 페이징을 메모리에서 처리하면 어떤 문제가 생기는가? 정렬이 없다면 페이지는 왜 불안정한가?

## V2: 회원가입·로그인
POST /api/members (email, password): 정상 201, 중복 409, 잘못된 입력 400. 이메일 trim/lowercase, 간단한 ASCII 형식, 비밀번호 12자 이상·UTF-8 72바이트 이하. BCrypt 해시만 저장. 동시 등록에서 DB unique 제약이 최종 방어선이다.
POST /api/members/login: 정상 204, 잘못된 자격증명 401. JWT/세션 발급은 V3의 요구사항이며 현재 204는 자격증명 검증만 뜻한다. 운영 이메일 검증, 타이밍 균등화, 속도 제한, TLS, 역할/권한 미구현.
학습 질문: findByEmail 선검사만으로 동시 중복 등록을 막을 수 있는가? BCrypt와 SHA-256의 차이는? 기존 상품 회귀가 필요한 이유는?

## 검증 원칙
동일 동결 소스의 SHA-256 매니페스트로 H2/MySQL을 검증한다. V2는 두 DB를 통과한 V1 로컬 보고서 UUID 및 동일 계약 버전, 달라진 소스가 필요하다. 이전 소스 추가/수정/삭제 목록을 출력한다. Maven 결과뿐 아니라 지정된 테스트 XML의 개수 및 실패/오류/스킵 0을 확인한다. 이 보고서는 로컬 파일로 위조 가능하며 코드의 실제 계보, 독립 작성, 모든 입력의 정확성 또는 학습 효과를 증명하지 않는다. JVM은 격리되지 않으므로 본인 코드만 실행하고 외부 코드를 검토 없이 실행하지 않는다. AI 호출 없음.

참고 구현 CI: `python labs/commerce-evolution/training.py verify --stage 1 --mysql --reference` (V2 서비스는 TODO로 교체), 이어 `python labs/commerce-evolution/training.py verify --stage 2 --mysql --reference`. 참고 검증 결과는 학습자 기록과 분리한다.

## V3 및 웹 학습실 (#47)
- V3: 기존 /api/members/login의 204 계약 유지. 별도 POST /api/auth/token의 이메일·비밀번호 확인 후 HS256 access JWT 발급(15분, 프로세스 임의 키), GET /api/auth/me는 유효한 bearer 토큰만 허용. GET /api/admin/health는 admin scope 필요. 신규 가입자는 USER scope만 받으며 admin 발급은 테스트 픽스처에 한정한다. 운영 관리자 계정 관리, refresh/revocation, rate limit, TLS 및 운영 보안은 미구현. 브라우저/서버 세션 인증을 의미하지 않는다.
- 신규 workspace에는 V1/V2/V3 TODO를 넣는다. #46 workspace를 유지하려면 `python labs/commerce-evolution/training.py upgrade`로 없던 V3 파일만 추가한다. 기존 파일은 덮어쓰지 않는다. POM/계약 버전 변경으로 과거 보고서를 보존하되 현행 계약으로 V1/V2 검증을 새로 실행해야 한다. V3는 `python labs/commerce-evolution/training.py verify --stage 3 --mysql --baseline <V2 UUID>` (누적 18개 계약/DB).
- 로컬 앱의 실무 프로젝트 검증 → 웹 학습실 열기. `docker pull mysql:8.4.6` 및 `docker build -t java-study-commerce-evolution:1.0.0 labs/commerce-evolution`, PowerShell `$env:COMMERCE_EVOLUTION_ENABLED="true"` 후 기존 Spring 학습 서버 실행. 기본 비활성. 수동 제출만 실행하며 최대 30개 Java 파일(같은 package, 16KB/파일·120KB 전체), 별도 로컬 초안과 서버 제출 복원. 이전 단계 MySQL 통과 제출 및 변경된 코드 필요; MySQL은 동일 H2 통과 소스·같은 기준 제출 필요.
- H2는 네트워크 없음, MySQL은 별도 무포트 임시 DB와 네트워크 네임스페이스 공유; 읽기 전용 컨테이너, 비루트, 자원/출력/120초 실행 제한, 테스트 파일 고정. Docker 런타임 권한 및 임의 JVM 코드에 의한 테스트 결과 위조 위험까지 완전히 제거하지 못함. 학습용 로컬 코드만 제출하고 인증 없는 학습 앱을 외부에 공개하지 말 것. 격리 이미지 준비 전 편집만 가능.
- 신규 테이블 commerce_evolution_attempts를 IF NOT EXISTS로 추가한다. 기존 테이블 변경·삭제 없음. 실제 사용자 H2 파일의 마이그레이션/복원은 별도 검증이 필요하다. 학습 성과에는 EVOLUTION_H2 / EVOLUTION_MYSQL을 별도 비교하며 참조 CI나 CLI 가져온 보고서, 컴파일·인프라 오류는 점수에 포함하지 않는다. 독립 시험 점수로 인정하지 않음. 출처/독립 작성/실제 성장의 인증이 아님.
- 전용 CI에서 CLI V1~V3와 격리 채점기 V1~V3 양 DB, 잘못된 구현 및 컴파일 오류를 검증하고 기존 Java CI는 유지한다.

## V4 주문·재고 및 반복 실패 복습 (#49)
- V3의 기존 회원/상품/JWT 계약을 유지하며, 사용자 scope를 가진 토큰으로만 POST /api/orders 및 GET /api/orders/{id}를 호출한다.
- 요청은 {"items":[{"productId":10,"quantity":2}]} 형식. 최대 10종, 수량 1~100, 같은 상품 중복 금지. 서버 상품 가격으로 합계를 계산하며 주문의 단가는 스냅샷으로 저장한다. 없는/비활성 상품 404, 재고 부족 409, 잘못된 입력 400, 비소유자 주문 조회 404.
- 학습자는 OrderService의 TODO와 SecurityConfig의 주문 권한을 구현한다. Inventory/InventoryRepository/PurchaseOrder/PurchaseLine/PurchaseOrderRepository/OrderController는 실습용 제공 구조. 재고는 임시 실습 DB의 테스트 픽스처에서 준비한다. 운영 재고 관리 화면이나 실제 판매 DB 연결은 아님.
- 여러 품목을 동일 트랜잭션에서 차감하며 한 품목이라도 실패하면 모두 롤백한다. 재고 행에 비관적 잠금을 사용하고 상품 ID 정렬 순서로 접근하지만 V5의 실제 동시 주문, 교착 복구, 멱등성은 별도 검증 대상이다.
- 기존 workspace의 파일을 덮어쓰지 않고 누락된 V4 파일만 추가하려면 `python labs/commerce-evolution/training.py upgrade`. 기존 V3 통과 보고서가 현재 이전 계약 해시와 일치하면 그대로 사용한다. V4: `python labs/commerce-evolution/training.py verify --stage 4 --mysql --baseline <V3 UUID>`. 각 엔진 26개(기존 18 + 신규 8).
- 웹 학습실에서 V4를 선택하고 V3 MySQL 통과 코드 복원 후 "누락된 V4 템플릿 추가"를 누른다. 기존 파일 및 초안 보존. H2 전체 통과 후 같은 코드/같은 기준으로 MySQL 제출. 새 전용 이미지 `docker build -t java-study-commerce-evolution:1.1.0 labs/commerce-evolution`로 재빌드해야 한다(기본 비활성 유지).
- V4 기록은 별도 commerce_evolution_v4_attempts 테이블에 저장하며 기존 V1~V3 테이블/행을 변경하지 않는다. 읽기용 통합 뷰 commerce_evolution_all_attempts와 신규 단계 revision을 사용한다. 실제 사용자 DB를 적용하거나 백업/복원한 것은 아니며 업데이트 전 백업 필요.
- "복습 추천 조회"는 H2/MySQL 각각 최근 최대 100건의 현재 계약 기록에서 마지막 PASS 이후 동일 계약의 서로 다른 소스 해시 FAIL이 2개 이상인 경우만 추천(최대 12개). 중복 소스와 ERROR/컴파일/인프라 문제는 실패 횟수에서 제외. 이후 실제 PASS는 해당 엔진의 추천을 해제한다. 학습 개념과 재현 질문만 제공하며 AI 호출, 자동 답안, 지연 복습 예약 또는 숙련도 인증은 하지 않는다.
- 실제 사용자 Windows/Docker, 운영 보안, 독립 구현 능력과 학습 효과는 별도 검증 필요.

## V5 동시 주문·멱등성 (#50)
- V4의 API 계약을 유지한다. POST /api/orders에 선택적인 Idempotency-Key 헤더를 추가한다. 1~64자의 ASCII 영문·숫자·밑줄·하이픈, 대소문자 구분. 헤더 없는 정상 요청은 각각 독립 주문이다.
- 같은 회원과 키, 정규화한 상품 ID/수량 목록이 같으면 원래 주문 ID와 가격 스냅샷을 201로 다시 반환한다. 같은 키로 다른 품목/수량은 409. 다른 회원의 키는 독립적이다. 실패 주문은 키를 소비하지 않으며 재고와 함께 롤백한다. 상품 배열 순서만 바뀌어도 동일 요청이다.
- 참고 구현은 회원 행을 먼저 비관적으로 잠그고 상품 ID 오름차순으로 재고 행을 잠근다. 회원별 키의 SHA-256을 저장하고 DB 복합 unique 제약을 사용한다. 모든 주문이 동일 잠금 순서를 사용하여 키 없는 요청과도 충돌 순서를 줄인다. 회원별 직렬화는 처리량을 제한할 수 있으며, 모든 교착 상태가 방지됨을 증명하지 않는다. 낙관적 락, 교착 재시도, 격리 수준 비교, 성능 측정은 후속이다.
- V4 통과 소스를 복원한 뒤 OrderController, OrderService, PurchaseOrder, PurchaseOrderRepository, MemberRepository를 직접 확장한다. 신규 코드 자동 덮어쓰기 없음. 신입 학습자용 초기 파일의 주문 서비스에는 TODO를 유지한다.
- CLI: `python labs/commerce-evolution/training.py verify --stage 5 --mysql --baseline <V4 UUID>`. V1~V4 계약 해시는 이전과 동일하게 유지하며 V5는 8개 새 계약을 추가한다. 각 DB 총 34개. 웹은 V4 MySQL 통과 기록을 선택하고 같은 코드 H2/MySQL 검증 후 저장한다.
- 새 Docker 이미지: `docker build -t java-study-commerce-evolution:1.2.0 labs/commerce-evolution`. 기존 opt-in 설정 및 격리 한도 유지. CI는 V1~V5 양 DB, 키 무시 오답(기존 26개 통과 및 V5 실패), 기존 컴파일 오류·오답을 검증한다.
- 학습 기록용 DB에는 별도 commerce_evolution_v5_attempts와 읽기 뷰 commerce_evolution_v5_all_attempts만 추가하고 기존 테이블과 뷰를 변경하지 않는다. 실제 사용자 DB 백업/복원/적용은 미수행. V5 계약 결과는 기존 DB별 성과 및 반복 실패 추천에 포함한다.
- 코드와 실제 계약 결과를 근거로 하는 선택형 AI 리뷰는 다음 단계이며 이번 변경에 모델 호출은 없다.
