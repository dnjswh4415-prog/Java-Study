import React,{useState} from "react";
type Case={name:string;className:string;status:string;seconds:number};
type Report={schema:string;engine:string;tests:number;passed:number;failed:number;skipped:number;cases:Case[];notice:string};
const stages=[
 {title:"회원·JWT 인증과 인가",why:"비밀번호는 저장용 해시가 필요하고 로그인 여부와 권한은 별개입니다.",task:"회원 등록 후 로그인, USER의 관리자 상품 요청과 타인의 주문 조회를 검증합니다. 토큰을 변조했을 때 거절되는 이유를 설명하세요.",test:"authValidationAndOwnership",concepts:["s-security","s-validation","s-ioc"]},
 {title:"상품 관리와 페이징",why:"데이터 무결성과 결정적 정렬을 보장하면서 이력을 유지합니다.",task:"관리자 등록·수정·비활성화와 정렬된 페이지 조회를 검증합니다. AI가 물리 삭제를 제안하면 과거 주문 참조를 확인하세요.",test:"productLifecycleAndPage",concepts:["m-design","m-index","s-layers"]},
 {title:"주문 멱등성과 동시 재고",why:"네트워크 재전송과 동시 요청이 재고를 중복 차감하면 안 됩니다.",task:"같은 키·다른 내용, 서로 다른 사용자, 품절 조건을 확인하세요. 실제 MySQL에서 발견한 교착은 READ COMMITTED 및 회원→상품 잠금 순서로 보완했습니다. 격리 수준과 잠금 범위를 구분하고 503 재시도 처리를 확인하세요.",test:"concurrentOrdersCannotOversell",concepts:["advanced-concurrency","m-locking","s-transaction"]},
 {title:"모의 결제와 트랜잭션 실패",why:"결제 금액과 주문 상태가 어긋나면 데이터 정합성이 깨집니다.",task:"다른 결제 금액, 재전송, 저장 중간 예외, 재시도 뒤 실제 DB 상태를 비교하세요. 이 실험은 외부 PG 결제의 원자성을 보장하지 않습니다. 별도 Toss 테스트 API에서는 승인 전 intent 저장, 실패 후 조회로 정합성을 검증합니다.",test:"orderAndPaymentIdempotencyAndRollback",concepts:["s-transaction","m-transaction","deep-exception-boundaries"]},
 {title:"DB 제약과 AI 생성 코드 검증",why:"애플리케이션 검증만으로 모든 DB 쓰기 경로의 불변식을 보장하기 어렵습니다.",task:"음수 재고와 존재하지 않는 외래키를 실제 DB에 입력해 실패하는지 확인합니다. 테스트를 고치지 않고 구현을 한 부분씩 바꾸고 다시 검증하세요.",test:"databaseConstraintsAreReal",concepts:["advanced-testing","m-design","m-dml"]}
];
export function ProjectLab(){
 const [report,setReport]=useState<Report|null>(null),[error,setError]=useState("");
 async function load(f?:File){setReport(null);setError("");if(!f)return;try{
  if(f.size>100000)throw Error();const x=JSON.parse(await f.text());const integer=(v:unknown)=>typeof v==="number"&&Number.isInteger(v)&&v>=0;
  if(x.schema!=="commerce-contract-report-v1"||!["H2","MYSQL"].includes(x.engine)||!["tests","passed","failed","skipped"].every(k=>integer(x[k]))||x.tests!==x.passed+x.failed+x.skipped||!Array.isArray(x.cases)||x.cases.length!==x.tests||x.cases.length>100||!x.cases.every((c:any)=>typeof c.name==="string"&&typeof c.className==="string"&&["PASS","FAIL","SKIP"].includes(c.status)&&typeof c.seconds==="number"&&Number.isFinite(c.seconds)&&c.seconds>=0)||typeof x.notice!=="string")throw Error();
  for(const [k,s] of [["passed","PASS"],["failed","FAIL"],["skipped","SKIP"]])if(x[k]!==x.cases.filter((c:Case)=>c.status===s).length)throw Error();setReport(x);
 }catch{setError("실무 프로젝트 보고서 형식을 확인하세요.");}}
 return <div className="spring-course"><h1>실무 프로젝트 검증 · Commerce API</h1><p>별도 Spring Boot 프로젝트에서 회원, JWT, 상품, 주문, 모의 결제를 직접 수정하고 실제 테스트를 실행합니다. 학습 서버가 임의 프로젝트 코드를 실행하지 않습니다.</p>
 <section className="card"><h2>실행 및 결과 확인</h2><p>Java 21, Maven. 저장소 루트에서 실행하세요. MySQL은 전용 실습 DB course_commerce만 사용하며 테스트가 해당 실습 데이터를 초기화합니다.</p><h3>H2 빠른 검증</h3><pre>{'python scripts/verification/check_commerce_project.py --engine H2 --out target/commerce-h2.json'}</pre><h3>실제 MySQL 검증</h3><pre>{'docker compose -f labs/mysql-course/compose.yml up -d --wait\npython scripts/verification/check_commerce_project.py --engine MYSQL --ack-disposable-db --out target/commerce-mysql.json'}</pre><p>기존 DB 초기화 파일이 변경되어 course_commerce가 없으면 실습 데이터 백업 후 전용 컨테이너를 재생성하세요. 운영 DB에 연결하지 마세요.</p><p>직접 작성한 코드와 참고 프로젝트를 같은 계약 테스트로 비교하세요. 참고 구현은 labs/commerce-api, 테스트는 src/test/java의 CommerceContractTest입니다.</p></section>
 {stages.map((s,i)=><article key={s.test} className="card"><small>실무 단계 {i+1}</small><h2>{s.title}</h2><h4>왜 배우나요?</h4><p>{s.why}</p><h4>직접 수정 및 AI 검증</h4><p>{s.task}</p><p>테스트: <code>{s.test}</code></p><div className="actions">{s.concepts.map(c=><a key={c} href={"#/adaptive-path/"+c}>{c} 학습 경로 →</a>)}</div></article>)}
 <section className="card"><h2>내 프로젝트 테스트 보고서</h2><p>직접 생성한 로컬 JSON을 읽기만 합니다. 파일을 서버로 보내거나 출처를 인증하지 않습니다.</p><input aria-label="프로젝트 검증 JSON" type="file" accept=".json,application/json" onChange={e=>load(e.target.files?.[0])}/>{error&&<p role="alert">{error}</p>}{report&&<><h3>{report.engine} · 통과 {report.passed}/{report.tests}</h3><p>실패 {report.failed} · 건너뜀 {report.skipped} · {report.notice}</p>{report.cases.map((c,i)=><p key={i}>{c.status} · {c.name} · {c.seconds.toFixed(2)}s</p>)}</>}</section></div>;
}
