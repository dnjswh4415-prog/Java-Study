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
