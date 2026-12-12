export type State={label:string;value:string};
export type Frame={event:string;wrong:State[];right:State[];explain:string};
export type Scene={id:string;title:string;why:string;when:string;wrongCode:string;rightCode:string;frames:Frame[];question:string;options:string[];correct:number;reason:string;transfer:string;verify:string;href:string};
const s=(label:string,value:string):State=>({label,value});
const f=(event:string,wrong:State[],right:State[],explain:string):Frame=>({event,wrong,right,explain});
export const scenes:Scene[]=[
 {id:"equality",title:"문자열 비교 · ==와 equals",why:"사용자가 입력한 문자열은 내용이 같아도 서로 다른 객체일 수 있습니다.",when:"로그인 ID, 주문 상태 문자열, Map 키 비교. 객체 동일성이 필요한 경우에만 참조 비교를 사용합니다.",wrongCode:'String a = new String("PAID");\nString b = new String("PAID");\nboolean ok = a == b;',rightCode:'String a = new String("PAID");\nString b = new String("PAID");\nboolean ok = a.equals(b);',frames:[
 f("서로 다른 문자열 객체 생성",[s("a → 객체 1","PAID"),s("b → 객체 2","PAID")],[s("a → 객체 1","PAID"),s("b → 객체 2","PAID")],"내용은 같지만 new로 서로 다른 객체를 만들었습니다."),
 f("비교 연산 실행",[s("비교 대상","객체 참조"),s("결과","false")],[s("비교 대상","문자열 내용"),s("결과","true")],"String.equals는 문자 내용을 비교합니다. 문자열 리터럴의 intern 여부에 의존하지 마세요.")],
 question:"서로 다른 new String 객체에 같은 내용이 있다면 equals 결과는?",options:["true","false"],correct:0,reason:"String.equals는 문자열 내용을 비교합니다.",transfer:"상품 상태가 null일 수 있다면 안전한 비교는 어떻게 설계할까요?",verify:"같은 내용의 별도 객체와 다른 내용의 객체를 각각 비교하세요.",href:"#/books/string-value"},
 {id:"numbers",title:"금액 계산 · 정수 오버플로",why:"연산 결과를 long에 담더라도 int끼리 곱셈이 먼저 일어나면 이미 잘못된 값입니다.",when:"주문 합계, 수량×가격, 대용량 카운트. long도 범위를 초과할 수 있으므로 필요하면 Math.multiplyExact 등을 사용합니다.",wrongCode:"int price = 50000, qty = 50000;\nlong total = price * qty;",rightCode:"int price = 50000, qty = 50000;\nlong total = (long) price * qty;",frames:[
 f("가격과 수량 입력",[s("price","50000"),s("qty","50000")],[s("price","50000"),s("qty","50000")],"두 피연산자는 int입니다."),
 f("곱셈 실행",[s("연산 타입","int"),s("중간 결과","-1794967296")],[s("연산 타입","long"),s("중간 결과","2500000000")],"형 변환 시점이 중요합니다."),
 f("long에 저장",[s("total","-1794967296")],[s("total","2500000000")],"저장 타입만 바꿔서는 이미 발생한 오버플로를 복구할 수 없습니다.")],
 question:"long total = price * qty;에서 price와 qty가 int라면 곱셈 타입은?",options:["long","int"],correct:1,reason:"이항 숫자 승격은 대입 전에 결정됩니다.",transfer:"long 범위까지 넘어갈 수 있는 금액 계산을 어떻게 검증할까요?",verify:"50000×50000 및 최대 경계값을 실제 단위 테스트로 비교하세요.",href:"#/books/deep-numbers"},
 {id:"transaction",title:"트랜잭션 · 두 번째 작업 실패와 롤백",why:"하나의 업무에서 여러 DB 변경이 발생할 때 일부만 남으면 데이터 정합성이 깨집니다.",when:"주문+재고, 송금, 취소 복원. 외부 결제 API는 로컬 DB 트랜잭션만으로 롤백되지 않습니다.",wrongCode:"// 예시: 각 차감이 독립적으로 커밋됨\nstockA.deduct(2);\nstockB.deduct(2); // 실패",rightCode:"// 예시: 프록시를 통한 하나의 트랜잭션\n@Transactional\npublic void order() {\n  stockA.deduct(2);\n  stockB.deduct(2); // RuntimeException\n}",frames:[
 f("초기 상태",[s("상품 A","5"),s("상품 B","1"),s("주문","0")],[s("상품 A","5"),s("상품 B","1"),s("주문","0")],"두 상품을 각각 2개 주문합니다."),
 f("A 차감",[s("상품 A","3 (커밋)"),s("상품 B","1")],[s("상품 A","3 (미커밋)"),s("상품 B","1")],"오른쪽은 동일 트랜잭션의 영속 데이터 변경이라고 가정합니다."),
 f("B 재고 부족 → 실패",[s("상품 A","3"),s("상품 B","1"),s("주문","0")],[s("상품 A","5 (롤백)"),s("상품 B","1"),s("주문","0")],"RuntimeException이 트랜잭션 경계를 벗어나 기본 롤백이 적용된 예시입니다.")],
 question:"A 차감 이후 B가 실패하고 전체 롤백하면 A의 최종 재고는?",options:["3","5"],correct:1,reason:"같은 트랜잭션의 미커밋 변경도 취소됩니다.",transfer:"예외를 catch하고 정상 반환하면 기본 롤백 동작이 달라질까요?",verify:"실패 요청 이후 새 트랜잭션에서 두 재고와 주문 행 수를 읽으세요.",href:"#/spring/transaction"},
 {id:"race",title:"동시성 · 읽기와 쓰기 사이 경쟁",why:"검사와 차감이 별개라면 두 요청이 같은 재고를 읽고 모두 성공할 수 있습니다.",when:"재고, 좌석, 쿠폰, 카운터. DB 락 또는 원자적 조건부 UPDATE 등으로 불변식을 지킵니다.",wrongCode:"int stock = readStock();\nif (stock > 0) {\n  writeStock(stock - 1);\n  saveOrder();\n}",rightCode:"// 한 DB 트랜잭션 안에서\nvar stock = lockStockForUpdate(id);\nif (stock.get() > 0) {\n  stock.deduct(1);\n  saveOrder();\n}",frames:[
 f("재고 1개, 요청 A/B",[s("재고","1"),s("주문","0")],[s("재고","1"),s("주문","0")],"두 요청 모두 1개씩 주문합니다."),
 f("A와 B가 읽기",[s("A가 읽은 값","1"),s("B가 읽은 값","1")],[s("A","행 잠금, 1 읽음"),s("B","잠금 대기")],"왼쪽은 별도의 읽기와 쓰기, 오른쪽은 동일 행에 대한 비관적 잠금입니다."),
 f("A 커밋 후 B 처리",[s("재고","0"),s("주문","2 (초과 판매)")],[s("재고","0"),s("주문","1"),s("B","거절")],"잠금 이후 B는 최신 재고를 다시 검사합니다. 왼쪽은 가능한 한 실행 순서입니다.")],
 question:"재고 1개를 두 요청이 모두 1로 읽으면 잠금 없는 read-modify-write에서 가능한 결과는?",options:["항상 1건만 성공","재고 0인데 주문 2건"],correct:1,reason:"두 요청의 읽기와 쓰기가 겹치면 갱신 유실과 초과 판매가 가능합니다.",transfer:"조건부 UPDATE의 영향 행 수로 성공 여부를 판단한다면?",verify:"독립 연결 또는 스레드로 동시에 요청하고 성공 수·DB 재고·주문 행을 확인하세요.",href:"#/mysql/locking"},
 {id:"idempotency",title:"멱등성 · 네트워크 재시도와 중복 주문",why:"성공 응답이 유실되어 같은 요청을 다시 보내더라도 업무 부작용은 한 번만 발생해야 합니다.",when:"주문, 결제 요청, 웹훅, 쿠폰. 키 범위·요청 내용·원자적 저장을 함께 설계합니다.",wrongCode:"// 재요청도 새 주문으로 처리\nreturn service.create(member, items);",rightCode:"// 핵심 개념: 키·요청 비교 후 기존 주문 반환\nreturn service.create(member, items, key);\n// 서비스 내부에서 원자성/고유성 보장 필요",frames:[
 f("첫 주문 요청 K, 수량 1",[s("재고","5"),s("주문","0")],[s("재고","5"),s("주문","0")],"같은 회원이 같은 키와 내용을 다시 보낼 수 있습니다."),
 f("첫 주문 성공, 응답 유실",[s("재고","4"),s("주문","1")],[s("재고","4"),s("주문","1"),s("키 K","기존 주문 ID")],"서버는 커밋했지만 클라이언트가 응답을 받지 못했습니다."),
 f("동일 키 재시도",[s("재고","3"),s("주문","2")],[s("재고","4"),s("주문","1"),s("응답","기존 주문 ID")],"키를 넘기는 것만으로는 충분하지 않습니다. 서버에서 원자적으로 중복 처리 방지와 내용 비교가 필요합니다.")],
 question:"성공한 요청을 같은 키·같은 내용으로 다시 보내면 재고는?",options:["한 번 더 차감","첫 성공 이후 그대로"],correct:1,reason:"동일 업무의 부작용을 반복하지 않고 저장된 결과를 반환합니다.",transfer:"같은 키로 수량만 다르게 보내면 왜 충돌로 처리할까요?",verify:"응답 유실을 가정해 같은 키를 재전송하고 주문 ID·재고·행 수를 비교하세요.",href:"#/spring/transaction"},
 {id:"authorization",title:"인증·인가 · 주문 소유권",why:"로그인 여부만 확인하면 다른 사용자의 주문 ID를 추측해 읽을 수 있습니다.",when:"주문 조회, 게시글 수정, 계정 데이터. 인증 주체와 자원의 소유권 또는 권한을 서버에서 확인합니다.",wrongCode:"// 로그인만 확인했다고 가정\nreturn orders.findById(id);",rightCode:"// 인증된 주체로 조회 범위를 제한\nreturn orders.findByIdAndMember_Email(id, principal);",frames:[
 f("요청 사용자와 DB",[s("사용자","B"),s("주문 10 소유자","A")],[s("사용자","B"),s("주문 10 소유자","A")],"B는 유효한 인증 정보를 가지고 있지만 A의 주문 소유자는 아닙니다."),
 f("GET /orders/10",[s("조회 조건","id = 10")],[s("조회 조건","id = 10 AND owner = B")],"인가 검사가 조회 범위에 반영됩니다."),
 f("응답",[s("결과","A 주문 반환 (노출)")],[s("결과","404 (이 프로젝트 계약)")],"다른 서비스는 정책에 따라 403을 선택할 수도 있습니다.")],
 question:"유효한 JWT를 가진 B가 A의 주문을 읽어도 될까요?",options:["인증됐으므로 허용","소유권 또는 별도 권한 확인 필요"],correct:1,reason:"인증은 누구인지, 인가는 무엇에 접근할 수 있는지 확인합니다.",transfer:"관리자 전용 경로는 사용자 소유권과 어떤 차이가 있나요?",verify:"두 계정을 만든 뒤 서로의 주문 조회를 시험하고 반환 상태와 데이터 노출을 확인하세요.",href:"#/spring/security"},
 {id:"unique",title:"DB 고유성 제약 · 동시에 가입하기",why:"두 요청이 중복 조회를 동시에 통과할 수 있어 애플리케이션 선조회만으로는 고유성을 보장하지 못합니다.",when:"이메일, 업무 키, 외부 이벤트 ID. 정규화 정책과 DB unique 제약을 함께 적용합니다.",wrongCode:"if (!existsByEmail(email)) {\n  save(email);\n}",rightCode:"// 정규화 후 저장 + DB UNIQUE(email)\n// 중복 제약 위반은 충돌로 매핑\ninsert(canonicalEmail);",frames:[
 f("정규화된 이메일 동일",[s("DB","0행")],[s("DB","0행"),s("제약","UNIQUE(email)")],"두 요청의 정규화 결과가 같습니다."),
 f("두 요청이 존재 여부 검사",[s("A","없음"),s("B","없음")],[s("A","삽입 시도"),s("B","삽입 시도")],"선조회는 동시 삽입을 원자적으로 막지 못합니다."),
 f("저장 결과",[s("DB","2행 가능")],[s("DB","1행"),s("나머지 요청","중복 충돌")],"제약 위반 처리와 롤백 경계도 필요합니다.")],
 question:"동시 중복 가입을 막는 최종 방어선은?",options:["existsByEmail만 호출","DB 고유성 제약"],correct:1,reason:"DB가 경쟁하는 쓰기에 대해 고유성을 강제합니다.",transfer:"대소문자와 공백이 다른 이메일에 같은 정규화가 적용되는지 어떻게 검사할까요?",verify:"동시 가입 요청 두 건과 저장된 정규화 이메일 행 수를 확인하세요.",href:"#/mysql/design"},
 {id:"pagination",title:"조회 · 필터와 정렬, 페이징 순서",why:"조회 순서가 불안정하거나 필터보다 페이지를 먼저 적용하면 결과 누락과 짧은 페이지가 생깁니다.",when:"상품 목록, 검색, 관리 화면. 고유한 tie-breaker를 포함한 정렬이 필요하며 동시 변경에는 별도 전략이 필요합니다.",wrongCode:"// 전체 2개를 먼저 조회 후 활성 필터\npageAll(0, 2).filter(Product::isActive);",rightCode:"// 활성 조건을 먼저 적용, 고유 ID 정렬\nfindByActiveTrue(PageRequest.of(0, 2, Sort.by(\"id\")));",frames:[
 f("고정 데이터 ID 순서",[s("1","비활성"),s("2","활성"),s("3","활성")],[s("1","비활성"),s("2","활성"),s("3","활성")],"페이지 크기는 2입니다."),
 f("필터·페이지 실행",[s("먼저 선택","1, 2"),s("필터 결과","2")],[s("먼저 필터","2, 3"),s("페이지","2, 3")],"DB 조회 조건에 활성 필터와 정렬을 함께 적용합니다."),
 f("반환",[s("상품 ID","[2]")],[s("상품 ID","[2, 3]")],"같은 고정 데이터에서 순서의 차이가 결과를 바꿉니다.")],
 question:"활성 상품 2개를 요청했을 때 페이지 전 필터를 적용한 결과는?",options:["[2]","[2, 3]"],correct:1,reason:"필터링된 집합에서 페이지를 잘라야 합니다.",transfer:"동일 가격으로 정렬할 때 ID를 추가 정렬 기준으로 사용하는 이유는?",verify:"비활성 데이터가 중간에 있는 고정 DB에서 연속 페이지 ID와 중복을 확인하세요.",href:"#/spring/performance"},
 {id:"join",title:"LEFT JOIN · WHERE 조건의 위치",why:"외부 조인의 오른쪽 테이블 조건을 WHERE에 두면 매칭되지 않은 행이 제거될 수 있습니다.",when:"구매 없는 회원, 주문 없는 상품도 포함하는 보고서. 매칭 조건과 결과 필터를 구분합니다.",wrongCode:"SELECT p.id, o.id FROM products p\nLEFT JOIN orders o ON p.id=o.product_id\nWHERE o.status='PAID';",rightCode:"SELECT p.id, o.id FROM products p\nLEFT JOIN orders o ON p.id=o.product_id\n AND o.status='PAID';",frames:[
 f("상품과 주문",[s("상품 1","PAID 주문 10"),s("상품 2","주문 없음")],[s("상품 1","PAID 주문 10"),s("상품 2","주문 없음")],"모든 상품과 결제 완료 주문을 보고 싶습니다."),
 f("조인 및 필터",[s("상품 1","10"),s("상품 2","NULL → WHERE 제외")],[s("상품 1","10"),s("상품 2","NULL 유지")],"NULL = 'PAID'는 TRUE가 아닙니다."),
 f("결과 행",[s("행 1","(1, 10)")],[s("행 1","(1, 10)"),s("행 2","(2, NULL)")],"ON 조건으로 결제 완료 주문만 매칭하고 왼쪽 상품을 보존합니다.")],
 question:"주문 없는 상품도 표시하려면 오른쪽 주문 상태 조건을 어디에 둘까요?",options:["WHERE","LEFT JOIN의 ON"],correct:1,reason:"ON은 매칭 조건이고 WHERE는 조인 후 결과 필터입니다.",transfer:"주문이 없는 상품만 찾으려면 어떤 NULL 조건이 필요할까요?",verify:"실제 MySQL에서 주문 없는 상품을 포함하고 두 쿼리의 결과 행을 비교하세요.",href:"#/mysql/join"},
 {id:"isolation",title:"격리 수준 · 같은 트랜잭션의 재조회",why:"트랜잭션의 일관된 조회가 필요한지 최신 커밋 값을 보아야 하는지에 따라 격리 수준을 선택해야 합니다.",when:"보고서, 재고 조회, 다중 요청 처리. 잠금 읽기와 일반 스냅샷 읽기는 다를 수 있습니다.",wrongCode:"-- A: READ COMMITTED\nSELECT amount FROM probe WHERE id=1;\n-- B commits update\nSELECT amount FROM probe WHERE id=1;",rightCode:"-- A: REPEATABLE READ\nSELECT amount FROM probe WHERE id=1;\n-- B commits update\nSELECT amount FROM probe WHERE id=1;",frames:[
 f("A 첫 일반 조회",[s("A 조회","10")],[s("A 조회","10")],"두 방식 모두 동일한 시작 값입니다."),
 f("B가 9로 수정 후 커밋",[s("DB 최신","9")],[s("DB 최신","9")],"A는 아직 같은 트랜잭션입니다."),
 f("A 두 번째 일반 조회",[s("READ COMMITTED","9")],[s("REPEATABLE READ","10")],"InnoDB의 일반 일관된 읽기 예시입니다. 어느 한쪽이 항상 잘못된 방식은 아닙니다.")],
 question:"MySQL InnoDB REPEATABLE READ의 같은 트랜잭션 내 일반 스냅샷 재조회는?",options:["10","9"],correct:0,reason:"첫 일관된 읽기의 스냅샷을 유지합니다.",transfer:"SELECT FOR UPDATE를 사용하면 일반 스냅샷 조회와 어떻게 다를까요?",verify:"두 독립 연결에서 격리 수준을 설정한 후 B 커밋 전후 A 조회를 비교하세요.",href:"#/mysql/transaction"}
];
export const byId=(id:string)=>scenes.find(x=>x.id===id);
export const unitScenes:Record<string,string[]>={
 "JAVA:string-value":["equality"],"JAVA:deep-numbers":["numbers"],"JAVA:deep-invariants":["transaction","idempotency"],"JAVA:advanced-concurrency":["race"],"JAVA:deep-collections":["idempotency"],
 "SPRING:transaction":["transaction","idempotency","race"],"SPRING:security":["authorization"],"SPRING:performance":["pagination","race"],"SPRING:jpa":["transaction","pagination"],"SPRING:validation":["unique"],"SPRING:layers":["authorization"],
 "MYSQL:join":["join"],"MYSQL:transaction":["transaction","isolation"],"MYSQL:locking":["race"],"MYSQL:design":["unique"],"MYSQL:dml":["transaction"]
};
export const caseScenes:Record<string,string>={
 activeProductsAreSortedAndPageIsStable:"pagination",
 canonicalEmailCannotRegisterTwice:"unique",simultaneousRegistrationHasExactlyOneWinner:"unique",
 insufficientSecondItemRollsBackFirstDeduction:"transaction",
 onlyOwnerCanReadOrderAndMissingOrderReturns404:"authorization",
 simultaneousDistinctOrdersNeverOversell:"race",
 sameKeyConcurrentRequestsCreateExactlyOneOrder:"idempotency",sequentialReplayReturnsOriginalOrderEvenWhenSoldOut:"idempotency",
 changedPayloadWithSameKeyIsConflict:"idempotency",failedOrderDoesNotConsumeKeyOrStock:"transaction"
};
export function sceneForCase(id:string){return Object.hasOwn(caseScenes,id)?byId(caseScenes[id]):undefined;}
export function scenesForUnit(domain:string,id:string){return (unitScenes[domain+":"+id]||[]).map(byId).filter((v):v is Scene=>!!v);}
