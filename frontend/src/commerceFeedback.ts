export type Files=Record<string,string>;
export type Change={name:string;kind:"added"|"deleted"|"modified"|"unchanged"};
export function compareFiles(before:Files,after:Files):Change[]{
 return [...new Set([...Object.keys(before),...Object.keys(after)])].sort().map(name=>({
  name,kind:!Object.hasOwn(before,name)?"added":!Object.hasOwn(after,name)?"deleted":before[name]===after[name]?"unchanged":"modified"
 }));
}
export function sourceSize(files:Files){
 const sizes=Object.fromEntries(Object.entries(files).map(([name,source])=>[name,new TextEncoder().encode(source).length]));
 const total=Object.values(sizes).reduce((n,v)=>n+v,0);
 return {sizes,total,valid:Object.keys(files).length>=1&&Object.keys(files).length<=30&&total<=120000&&Object.entries(files).every(([name,source])=>/^[A-Za-z][A-Za-z0-9]{0,63}\.java$/.test(name)&&!!source.trim()&&sizes[name]<=16000)};
}
type Hint={stage:number;label:string;question:string;check:string;concept:string;href:string};
const product=(label:string,question:string,check:string,unit="jpa"):Hint=>({stage:1,label,question,check,concept:"Spring · "+unit,href:"#/spring/"+unit});
const member=(label:string,question:string,check:string,unit="security"):Hint=>({stage:2,label,question,check,concept:"Spring · "+unit,href:"#/spring/"+unit});
const auth=(label:string,question:string,check:string):Hint=>({stage:3,label,question,check,concept:"Spring Security 인증·인가",href:"#/spring/security"});
const order=(label:string,question:string,check:string,unit="transaction"):Hint=>({stage:4,label,question,check,concept:"Spring · "+unit,href:"#/spring/"+unit});
const concurrency=(label:string,question:string,check:string):Hint=>({stage:5,label,question,check,concept:"Spring · transaction",href:"#/spring/transaction"});
export const caseHints:Record<string,Hint>={
 activeProductsAreSortedAndPageIsStable:product("활성 상품·정렬·페이징","조회 순서와 필터 조건이 DB 쿼리에 반영됐나요?","활성/비활성 데이터를 섞고 연속 두 페이지의 ID 순서·중복을 비교하세요.","performance"),
 detailHasExactPublicValues:product("상품 상세 DTO","엔티티 전체를 노출하지 않고 공개 필드를 반환하나요?","응답 JSON의 id/name/price와 불필요한 필드를 비교하세요.","layers"),
 inactiveAndUnknownAreNotFound:product("상품 조회 404","없는 상품과 비활성 상품이 동일한 조회 계약을 만족하나요?","존재 여부와 활성 조건을 각각 재현하고 응답 상태를 확인하세요.","mvc"),
 invalidPaginationIsBadRequest:product("페이지 입력 검증","페이지 경계와 잘못된 타입을 검증하나요?","음수, 0 크기, 최대 경계, 숫자가 아닌 값을 각각 실행하세요.","validation"),
 emptyPageReturnsEmptyArray:product("빈 페이지","조회 결과 없음과 오류를 구별했나요?","마지막 페이지 이후 응답 상태와 배열 형태를 확인하세요.","performance"),
 registrationStoresBcryptNotPlaintext:member("비밀번호 저장","저장된 값이 평문과 어떻게 다른가요?","BCrypt 검증 결과 및 DB 저장값을 확인하고 비밀번호를 응답하지 않는지 점검하세요."),
 canonicalEmailCannotRegisterTwice:member("이메일 정규화·중복","입력 변환과 DB 고유성 제약은 어디에 있나요?","대소문자/공백이 다른 동일 이메일 요청의 저장 행 수와 상태를 비교하세요.","validation"),
 correctPasswordAndNormalizedEmailAuthenticate:member("정상 로그인","가입과 로그인에 같은 정규화 정책을 쓰나요?","정규화된 조회 키와 BCrypt 비교 결과를 확인하세요."),
 incorrectAndMissingUserAreRejected:member("인증 실패","존재하지 않는 사용자와 틀린 암호를 어떻게 처리하나요?","두 요청의 HTTP 상태와 예외 노출 여부를 비교하세요."),
 invalidRegistrationDoesNotPersist:member("잘못된 회원 입력","유효성 검사 실패가 저장 전에 차단되나요?","누락, 짧은 암호, UTF-8 바이트 초과, 이메일 형식 오류 뒤 DB를 조회하세요.","validation"),
 simultaneousRegistrationHasExactlyOneWinner:member("동시 중복 가입","선조회 후 저장 사이에 어떤 경쟁 조건이 있나요?","동시 두 요청의 상태와 DB unique 제약을 함께 확인하세요.","transaction"),
 issuedTokenIdentifiesAuthenticatedMember:auth("JWT 발급·사용자 식별","발급 주체와 인증 주체가 일치하나요?","JWT의 subject, issuer, scope, expiry와 /api/auth/me의 결과를 대조하세요."),
 anonymousAndMalformedTokenAreRejected:auth("미인증·잘못된 토큰","인증 필터가 없거나 잘못된 토큰을 거부하나요?","Authorization 헤더 없는 요청과 형식 오류 요청의 401을 확인하세요."),
 badCredentialsCannotIssueToken:auth("인증 실패 시 발급 금지","비밀번호 검증보다 먼저 토큰이 생성될 수 있나요?","틀린 비밀번호에서 발급 경로와 응답 내용을 추적하세요."),
 registeredUserCannotEscalateToAdmin:auth("일반 회원 권한 제한","가입 요청의 역할 값이 토큰 권한에 영향을 주나요?","일반 토큰의 scope와 관리자 경로에서 반환되는 403을 확인하세요."),
 signedAdminFixtureCanAccessAdmin:auth("관리자 접근 계약","서명 검증과 인가 검증의 역할은 어떻게 다른가요?","테스트용 admin scope의 유효 토큰과 일반 토큰의 결과를 비교하세요."),
 expiredWrongIssuerAndMissingExpiryAreRejected:auth("JWT 만료·발급자","서명 외에 어떤 클레임 검증이 필요한가요?","만료, issuer 불일치, exp 누락 각각의 401을 확인하세요."),
 modifiedSignatureIsRejected:auth("JWT 서명 변조","payload를 읽는 것과 서명을 검증하는 것은 어떻게 다른가요?","변경 전후의 토큰이 같은 키로 검증되는지 확인하세요."),
 multiItemOrderPersistsAndDeductsStock:order("복수 상품 주문","주문과 주문 항목, 재고는 어떻게 연결되나요?","두 상품의 DB 재고와 주문 항목 수, 합계를 비교하세요.","jpa"),
 serverPriceOverridesClientAndSnapshotSurvivesPriceChange:order("서버 가격과 주문 스냅샷","가격은 신뢰할 수 있는 서버 데이터에서 가져오나요?","클라이언트 가격 변조와 주문 뒤 상품 가격 변경 전후를 비교하세요.","layers"),
 insufficientSecondItemRollsBackFirstDeduction:order("재고 차감 롤백","두 번째 차감 실패 시 첫 번째 변경도 같은 트랜잭션에 포함되나요?","요청 실패 뒤 두 재고와 주문 행 수를 DB에서 직접 확인하세요."),
 invalidItemsNeverChangeStock:order("주문 입력 검증","수량 범위, 중복 상품, 누락 값이 저장 전에 차단되나요?","잘못된 여러 입력을 실행하고 재고와 주문 수가 불변인지 확인하세요.","validation"),
 inactiveOrUnknownProductsCannotBeOrdered:order("주문 가능 상품","조회 대상이 실제 판매 가능한 상품인가요?","비활성 및 없는 상품의 상태와 재고 변화를 확인하세요.","jpa"),
 anonymousOrderRequestsAreRejected:order("주문 인증","토큰 없이 주문을 생성하거나 읽을 수 있나요?","인증 헤더 없는 요청이 401인지 확인하세요.","security"),
 onlyOwnerCanReadOrderAndMissingOrderReturns404:order("주문 소유권","토큰 사용자와 주문 소유자가 일치하는지 확인하나요?","다른 회원 및 없는 주문에 404를 반환하는지 확인하세요.","security"),
 exactStockThenSoldOutIsConsistent:order("품절 경계","재고와 수량이 정확히 같을 때와 이후 요청을 구분하나요?","재고가 0일 때 추가 주문이 실패하고 DB가 유지되는지 확인하세요."),
 simultaneousDistinctOrdersNeverOversell:concurrency("동시 재고 차감","재고를 읽는 시점과 차감 시점 사이에 다른 요청이 들어올 수 있나요?","동시 요청의 성공 수, 재고, 주문 행 수를 비교하세요."),
 sameKeyConcurrentRequestsCreateExactlyOneOrder:concurrency("동일 키 동시 재시도","두 요청이 동시에 기존 주문 없음으로 판단할 수 있나요?","같은 키로 동시에 실행하고 반환 ID와 재고를 비교하세요."),
 sequentialReplayReturnsOriginalOrderEvenWhenSoldOut:concurrency("품절 이후 재시도","기존 주문 확인과 재고 검증 중 무엇을 먼저 해야 하나요?","품절된 상태에서 같은 키로 기존 주문 ID가 반환되는지 확인하세요."),
 changedPayloadWithSameKeyIsConflict:concurrency("키와 요청 충돌","동일 키가 다른 품목 또는 수량에 재사용되면 어떻게 처리해야 하나요?","같은 키로 수량을 바꾸고 409 및 DB 불변 여부를 확인하세요."),
 keysAreScopedToMemberAndCaseSensitive:concurrency("키의 범위 및 대소문자","DB collation과 사용자 범위는 키 유일성에 어떤 영향을 주나요?","두 회원과 대소문자 변형 키로 주문 ID를 비교하세요."),
 failedOrderDoesNotConsumeKeyOrStock:concurrency("실패 이후 재시도","멱등성 기록과 재고 차감이 동일 트랜잭션에 있나요?","실패 후 재고를 보충하고 같은 키로 다시 요청하세요."),
 oppositeItemOrderUsesConsistentLockOrderAndCanonicalReplay:concurrency("잠금 순서 및 요청 정규화","요청 배열 순서에 따라 잠금 순서가 달라지나요?","반대 순서의 다품목 주문을 동시에 실행하고 순서 변경 재시도를 확인하세요."),
 invalidKeyAndLegacyUnkeyedContractStayDistinct:concurrency("키 검증 및 기존 API","선택 헤더의 유무와 형식 오류를 구분하나요?","잘못된 키는 400, 헤더 없는 두 정상 주문은 별도 주문인지 확인하세요.")
};
export function failureHint(id:string):Hint|undefined{return Object.hasOwn(caseHints,id)?caseHints[id]:undefined;}
