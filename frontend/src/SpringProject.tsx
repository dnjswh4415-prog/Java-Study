import {ReservationChecks} from "./ReservationChecks";
import {SeatSequence} from "./SeatSequence";
import React,{useEffect,useState} from "react";
import {api} from "./api";
type Files=Record<string,string>;
type Challenge={id:string;revision:string;title:string;description:string;requirements:string[];contracts:string[];why:string;aiEra:string;hints:string[];reflection:string[];sourceUrls:string[];files:{name:string;code:string}[];publicTests:number;fullTests:number};
type History={id:string;challengeId:string;revision:string;status:string;passed:number;total:number;createdAt:string;engine:string;trainingContext?:"PROGRESSIVE"|"STANDALONE"};
import {type CaseResult,ContractRetest,useContractRetest} from "./ContractRetest";
type Catalog={enabled:boolean;challenge:Challenge;history:History[];options?:{id:string;title:string;difficulty:string;tests:number}[]};
type Result={id:string|null;status:string;passed:number;total:number;feedback:string;saved:boolean;engine?:string;cases?:CaseResult[];location?:{file:string;line:number;column:number}|null};
type Coach={attemptId:string;engine:string;passed:number;total:number;model:string;answer:Record<string,string>;sourceUrls:string[];notice:string};
const legacyKey=(c:Challenge)=>"java-study:spring-project:"+c.id+":"+c.revision;
function historyLabel(h:History){
 const context=h.trainingContext==="PROGRESSIVE"?"연속 프로젝트":h.trainingContext==="STANDALONE"?"개별 과제":"훈련 유형 미확인";
 return h.createdAt.slice(0,19)+" · "+(h.engine||"H2")+" · "+context;
}
function starter(c:Challenge):Files{return Object.fromEntries(c.files.map(f=>[f.name,f.code]));}
function valid(c:Challenge,files:unknown):files is Files{return !!files&&typeof files==="object"&&Object.keys(files).length===c.files.length&&c.files.every(f=>typeof (files as Files)[f.name]==="string"&&(files as Files)[f.name].length<=8000);}
const draftKey=(c:Challenge,progressive:boolean)=>legacyKey(c)+(progressive?":progressive":":standalone");
function readDraft(c:Challenge,key:string):Files|null{
 try{
  const raw=JSON.parse(localStorage.getItem(key)||"null");
  return valid(c,raw)?raw:null;
 }catch{return null;}
}
export function SpringProject({challengeId,initialEngine,sourceAttemptId}:{challengeId?:string;initialEngine?:string;sourceAttemptId?:string}){
 const retest=useContractRetest();
 const editor=React.useRef<HTMLTextAreaElement>(null);
 const [jump,setJump]=useState<number|null>(null);
 const progressive=!!sourceAttemptId;
 const [legacy,setLegacy]=useState<Files|null>(null);
 const [data,setData]=useState<Catalog|null>(null),[files,setFiles]=useState<Files>({}),[active,setActive]=useState(""),[busy,setBusy]=useState(false),[error,setError]=useState(""),[draftNotice,setDraftNotice]=useState(""),[result,setResult]=useState<Result|null>(null),[hint,setHint]=useState(0),[pending,setPending]=useState<{files:Files;label:string}|null>(null),[reload,setReload]=useState(0);
 const [engine,setEngine]=useState<"H2"|"MYSQL">(initialEngine==="MYSQL"?"MYSQL":"H2"),[coach,setCoach]=useState<Coach|null>(null),[coachReady,setCoachReady]=useState(false),[consent,setConsent]=useState(false),[question,setQuestion]=useState("");
 useEffect(()=>{let mounted=true;api<{enabled:boolean}>("/spring-project/coach/status").then(v=>{if(mounted)setCoachReady(v.enabled===true)}).catch(()=>{});return()=>{mounted=false};},[]);
 useEffect(()=>{let mounted=true;api<Catalog>("/spring-project"+(challengeId?"?challengeId="+encodeURIComponent(challengeId):"")).then(v=>{if(!mounted)return;if(!v?.challenge?.files?.length||!Array.isArray(v.history))throw Error("invalid catalog");setData(v);setFiles(readDraft(v.challenge,draftKey(v.challenge,progressive))??starter(v.challenge));
 setLegacy(readDraft(v.challenge,legacyKey(v.challenge)));setActive(v.challenge.files[0].name);setError("");}).catch(()=>{if(mounted)setError("Spring 구현 실습 자료 조회 실패");});return()=>{mounted=false;};},[reload,challengeId,progressive]);
 const c=data?.challenge;const exam=c?.id==="seat-cancellation"||c?.id==="bundle-reservation";
 async function review(attempt:string){if(busy||!consent||exam||!coachReady)return;setBusy(true);setError("");setCoach(null);try{setCoach(await api<Coach>("/spring-project/coach/"+attempt,"POST",{consent:true,question}));}catch(e){setError(e instanceof Error?e.message:"AI 코칭 실패");}finally{setConsent(false);setBusy(false);}}
 function apply(next:Files){if(!c)return;setFiles(next);setResult(null);setPending(null);setCoach(null);setConsent(false);try{localStorage.setItem(draftKey(c,progressive),JSON.stringify(next));setDraftNotice("이 브라우저에 초안 저장");}catch{setDraftNotice("브라우저 초안 저장 실패. 코드를 별도로 보관하세요.");}}
 const byteLength=(s:string)=>new TextEncoder().encode(s).length;
 const withinLimit=!!c&&c.files.every(f=>!!files[f.name]?.trim()&&byteLength(files[f.name])<=8000)&&Object.values(files).reduce((n,v)=>n+byteLength(v),0)<=20000;
 async function run(mode:"PUBLIC"|"FULL"){if(!c||busy||!data?.enabled||!withinLimit)return;setBusy(true);setResult(null);setCoach(null);setConsent(false);setError("");try{const r=await api<Result>("/spring-project/run","POST",{revision:c.revision,mode,files,challengeId:c.id,engine,...(progressive?{trainingContext:"PROGRESSIVE"}:{})});retest.record(c.id,c.revision,engine,mode,r);setResult(r);if(r.saved){try{const h=await api<History[]>("/spring-project/history?challengeId="+encodeURIComponent(c.id));setData(d=>d?{...d,history:h.filter(row=>row.challengeId===c.id)}:d);}catch{setError("결과 저장 후 목록 재조회 실패. 새로고침으로 확인하세요.");}}}catch(e){setError(e instanceof Error?e.message:"격리 실행 실패");}finally{setBusy(false);}}
 async function importCheckpoint(){if(!c||busy||!sourceAttemptId||sourceAttemptId==="-")return;setBusy(true);setError("");try{const v=await api<{revision:string;challengeId:string;files:Files;status:string;passed:number;total:number}>("/spring-project/history/"+encodeURIComponent(sourceAttemptId));const same=v.challengeId===c.id&&v.revision===c.revision;const evolution=c.id==="seat-cancellation"&&v.challengeId==="reservation-api";if((!same&&!evolution)||v.status!=="PASS"||v.total<=0||v.passed!==v.total||!valid(c,v.files))throw Error("호환 가능한 전체 통과 제출이 아닙니다.");setPending({files:v.files,label:evolution?"V1 예약 코드 (V2 요구사항에 맞게 수정 필요)":"채택한 기준 제출 코드"});}catch(e){setError(e instanceof Error?e.message:"기준 코드 조회 실패");}finally{setBusy(false);}}
 async function preview(h:History){if(!c||busy)return;setBusy(true);setError("");try{const v=await api<{revision:string;files:Files}>("/spring-project/history/"+h.id);if(v.revision!==c.revision||!valid(c,v.files))throw Error("현재 버전과 다른 제출은 편집기로 복원할 수 없습니다.");setPending({files:v.files,label:historyLabel(h)+" 제출 코드"});}catch(e){setError(e instanceof Error?e.message:"기록 조회 실패");}finally{setBusy(false);}}
 const location=result?.status==="BUILD_ERROR"?result.location:null;
 const errorLines=location&&c?.files.some(f=>f.name===location.file)
   ?files[location.file]?.split(/\r\n?|\n/):undefined;
 const hasLocation=location&&errorLines&&location.line>0&&location.line<=errorLines.length;
 React.useLayoutEffect(()=>{
  if(jump===null)return;
  const input=editor.current;
  if(input&&location?.file===active){
   const lines=input.value.split("\n");
   const start=lines.slice(0,jump-1).reduce((n,line)=>n+line.length+1,0);
   input.focus();
   input.setSelectionRange(start,start+lines[jump-1].length);
  }
  setJump(null);
 },[jump,active,location]);
 const confirmation=pending&&<div className="notice warm"><p>현재 초안을 선택한 내용으로 바꾸시겠습니까? <strong>{pending.label}</strong></p><button disabled={busy} onClick={()=>apply(pending.files)}>선택한 코드로 복원</button> <button onClick={()=>setPending(null)}>취소</button></div>;
 return <div className="spring-course spring-project"><div className="page-heading"><p className="eyebrow">실전 구현 · Java 21 / Spring Boot 3.5 / JPA</p><h1>Spring Boot 실전 구현 학습실</h1><p>요구사항을 읽고 여러 파일을 직접 구현한 다음, 실제 Spring과 선택한 H2 또는 MySQL에서 계약을 검증하세요. AI 코치는 선택형입니다.</p></div>{error&&<p role="alert" className="notice error">{error}</p>}{!data&&<button onClick={()=>setReload(n=>n+1)}>다시 조회</button>}
 {data&&c&&<><section className="card"><h2>실전 과제 선택</h2><div className="lesson-grid">{(data.options||[]).map(o=><a key={o.id} className="card lesson-card" aria-current={c.id===o.id?"page":undefined} href={"#/spring-project/"+o.id+"/"+engine}><strong>{o.title}</strong><small>{o.difficulty} · {o.tests}개 계약</small></a>)}</div><label>실행 DB <select aria-label="실행 DB" value={engine} disabled={busy} onChange={e=>{setEngine(e.target.value==="MYSQL"?"MYSQL":"H2");setResult(null);setCoach(null);setConsent(false)}}><option value="H2">H2 · 빠른 검증</option><option value="MYSQL">MySQL 8.4.6 · 독립 DB</option></select></label><p>엔진별 결과와 복습 기록은 구분합니다. MySQL은 매 실행에 새로 준비하고 폐기합니다.</p></section><section className="card"><h2>{c.title}</h2><p>{c.description}</p><h3>왜 배우나요?</h3><p>{c.why}</p><h3>요구사항</h3><ol>{c.requirements.map(x=><li key={x}>{x}</li>)}</ol><details><summary>이미 제공되는 클래스 및 메서드 계약</summary><ul>{c.contracts.map(x=><li key={x}>{x}</li>)}</ul></details>{exam?<p className="notice warm">{progressive?"연속 프로젝트 훈련: 공개 실행·힌트·AI 코칭은 제공하지 않으며, 이전 코드를 참고할 수 있어 독립 시험으로 집계하지 않습니다.":"독립 응용 시험: 공개 실행·힌트·AI 코칭을 제공하지 않습니다. 첫 전체 제출 결과도 보존됩니다. 외부 자료 사용을 기술적으로 막는 시험은 아닙니다."}</p>:<p><a href="#/spring/transaction">트랜잭션 개념 →</a> · <a href="#/spring/jpa">JPA 개념 →</a> · <a href="#/spring/mvc">MVC 개념 →</a></p>}</section>
 <div className="project-workspace"><section className="card project-files"><h2>작성할 파일</h2>{c.files.map(f=><button key={f.name} aria-pressed={active===f.name} disabled={busy} onClick={()=>setActive(f.name)}>{f.name}</button>)}{!exam&&<details><summary>단계별 힌트</summary><p>답을 복사하기 전에 자신의 가설을 먼저 작성하세요.</p>{c.hints.slice(0,hint).map((v,i)=><p key={i}>{i+1}. {v}</p>)}<button disabled={hint>=c.hints.length||busy} onClick={()=>setHint(h=>h+1)}>다음 힌트 보기</button></details>}</section>
 <section className="card project-editor"><h2>{active}</h2>
 <p className="muted">{progressive?"연속 프로젝트":"개별 과제"} 초안 · 같은 과제와 버전에서 H2와 MySQL이 공유합니다.</p>
 {legacy&&<div className="notice">
   <p>이전 공용 초안이 남아 있습니다. 훈련 코드가 포함될 수 있습니다. 독립 시험이라면 직접 작성하세요.</p>
   <button disabled={busy} onClick={()=>setPending({files:legacy,label:"이전 공용 초안"})}>이전 공용 초안 선택</button>
 </div>}
 {pending?.files===legacy&&confirmation}
 <textarea ref={editor} aria-label={active+" 코드"} rows={23} spellCheck={false} maxLength={8000} disabled={busy} value={files[active]||""} onChange={e=>apply({...files,[active]:e.target.value})}/><p className="muted">{draftNotice||"초안은 브라우저에, 완료된 전체 제출은 학습 DB에 저장됩니다."}</p>{!withinLimit&&<p className="notice warm">파일별 8KB, 전체 20KB 이내의 비어 있지 않은 코드를 작성하세요.</p>}
 {!data.enabled&&<div className="notice"><strong>채점 비활성화 · 작성은 가능</strong><pre>docker pull mysql:8.4.6</pre><pre>docker build -t java-study-spring-judge:1.1.0 -t java-study-spring-judge:1.2.0 labs/spring-implementation</pre><pre>{'$env:SPRING_PROJECT_ENABLED="true"\nmvn spring-boot:run'}</pre><p>Docker Desktop이 필요합니다. 학습 서버는 로컬에서만 실행하세요.</p></div>}
 <div className="actions">{!exam&&<button disabled={busy||!data.enabled||!withinLimit} onClick={()=>run("PUBLIC")}>공개 계약 실행 ({c.publicTests})</button>}<button className="primary" disabled={busy||!data.enabled||!withinLimit} onClick={()=>run("FULL")}>전체 계약 제출 ({c.fullTests})</button></div>
 {busy&&<p role="status">요청 처리 중 · 격리 실행 최대 90초, MySQL 준비는 별도</p>}{result&&<div className="notice" aria-live="polite"><strong>{result.total>0?result.passed+"/"+result.total+" 통과":result.status==="BUILD_ERROR"?"컴파일 미완료":"실행 미완료"}</strong><p style={{whiteSpace:"pre-wrap"}}>{result.feedback}</p><p>{result.saved?"전체 제출 코드와 결과 저장됨":"채점 기록 미저장"} · {result.engine||engine}</p>{result.cases?.length? <div className="project-cases">{result.cases.map(k=><div className="task-row" key={k.id}><div><strong>{k.label}</strong><small>{k.status==="PASS"?"통과":k.status==="ERROR"?"실행 예외":"검증 실패"} · {k.hint}</small></div></div>)}</div>:null}</div>}</section></div>
 {!exam&&result?.cases?.length?<ContractRetest previous={retest.previous} rows={result.cases}/>:null}
 {!exam&&result?.saved&&result.id&&<section className="card"><h2>실제 제출 기반 AI 코드 코치</h2><p>저장된 코드와 {result.engine||engine} 계약 결과만 로컬 모델에 전달합니다. 현재 초안의 추측 점수는 보내지 않습니다. 개인 정보·키가 없는지 확인하세요.</p><label>추가 질문 (선택)<textarea aria-label="추가 질문" maxLength={400} value={question} disabled={busy} onChange={e=>setQuestion(e.target.value)}/></label><label><input type="checkbox" checked={consent} disabled={busy} onChange={e=>setConsent(e.target.checked)}/> 저장된 코드와 실행 결과의 로컬 전송에 동의</label><button disabled={busy||!coachReady||!consent} onClick={()=>review(result.id!)}>저장된 제출 AI 검토</button>{!coachReady&&<p>로컬 Ollama를 활성화해야 합니다.</p>}{coach&&<article><h3>{coach.engine} · {coach.passed}/{coach.total} · {coach.model}</h3><p>{coach.notice}</p>{Object.entries(coach.answer).map(([k,v])=><p key={k}><strong>{({observation:"실제 관찰",reason:"원인 가설",whyLearn:"학습 이유",whyUse:"선택 이유",backend:"실무 적용",aiEra:"AI 활용",nextStep:"다음 검증",transferQuestion:"응용 질문",limits:"한계"} as Record<string,string>)[k]||k}: </strong>{v}</p>)}</article>}</section>}
 {hasLocation&&<div className="notice">
   <button disabled={busy} onClick={()=>{setActive(location.file);setJump(location.line);}}>
     {location.file} {location.line}행 {location.column}열로 이동
   </button>
   <pre>{errorLines[location.line-1]}</pre>
   <p>컴파일러가 오류를 발견한 줄입니다. 실제 원인은 앞선 줄에도 있을 수 있습니다.</p>
 </div>}
 {c.id==="reservation-api"&&c.revision==="spring-project-v1"&&result?.saved&&result.id&&<ReservationChecks key={result.id}/>}
 {c.id==="seat-cancellation"&&result?.saved&&<SeatSequence key={result.id}/>}
 {(!exam||result?.saved)&&<section className="card"><h2>AI 시대의 검증과 응용</h2><p>{c.aiEra}</p><ol>{c.reflection.map(x=><li key={x}>{x}</li>)}</ol><a href="#/interview/s-transaction">관련 기술 면접으로 →</a> · <a href="#/retention/s-transaction">인출 복습 →</a><p>{c.sourceUrls.map((u,i)=><React.Fragment key={u}><a href={u} target="_blank" rel="noreferrer">공식 근거 {i+1} ↗</a>{" "}</React.Fragment>)}</p></section>}
 <section className="card"><h2>전체 계약 제출 기록</h2><p>이 과제의 최근 100건입니다. 연속 프로젝트와 개별 과제 기록이 함께 표시됩니다.</p>{progressive&&<div className="notice"><p>이 화면의 제출은 연속 프로젝트 훈련으로 표시합니다. 이전 코드 선택은 현재 초안을 자동으로 덮어쓰지 않습니다.</p>{sourceAttemptId!=="-"&&<button disabled={busy} onClick={importCheckpoint}>이전 기준 제출 코드 선택</button>} · <a href="#/progressive-project">연속 프로젝트로 돌아가기 →</a></div>}<p>공개 실행, 컴파일 실패, 환경 오류는 실력 점수에 포함하지 않습니다. 시험의 비밀성이나 운영 MySQL·분산 서버의 정합성을 보장하지 않습니다.</p>{data.history.length===0&&<p>아직 저장된 전체 계약 결과가 없습니다.</p>}{data.history.map(h=><div key={h.id} className="task-row"><span>{historyLabel(h)} · {h.passed}/{h.total}</span><button disabled={busy||h.revision!==c.revision} onClick={()=>preview(h)}>제출 코드 선택</button></div>)}<button disabled={busy} onClick={()=>setPending({files:starter(c),label:"초기 템플릿"})}>초기 템플릿 선택</button>{pending&&pending.files!==legacy&&confirmation}</section></>}</div>;
}
