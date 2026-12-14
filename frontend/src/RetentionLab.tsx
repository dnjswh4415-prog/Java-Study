import {PredictionCode} from "./PredictionCode";
import React,{useEffect,useState} from "react";
import {api} from "./api";
type Catalog={total:number;due:number;fresh:number;attempts:number;cards:{id:string;nodeId:string;domain:string;title:string;kind:string;eligibleModes?:string[];schedule:{stage:number;due:string;attempts:number;lapses:number}|null}[]};
type Item={position:number;cardId:string;nodeId:string;domain:string;title:string;kind:string;prompt:string;example?:string|null;answer:string|null;reference:string|null;rubric:string|null;rating:string|null;ratingOrigin?:string|null;currentDue?:string|null};
type Session={id:string;status:string;items:Item[]};
type Semantic={model:string;assessment:{verdict:string;correct:string;missing:string;next:string};notice:string};
type History={id:string;status:string;createdAt:string};
const ratings:Record<string,string>={AGAIN:"다시 학습",HARD:"어려웠음",GOOD:"자료 없이 설명 가능"};
function origin(item:Item){
 if(item.ratingOrigin==="SELF")return "자기평가";
 if(item.ratingOrigin==="AI_CONSERVATIVE")return "로컬 AI 자동 등록";
 return "평가 출처 미확인";
}

function ReviewSummary({items}:{items:Item[]}){
 return <>
   <h2>시험 완료</h2>
   <p>문항별 평가와 현재 복습 일정입니다. 과거 시험에도 조회 시점의 일정을 표시합니다.
     이 평가는 코드 실행이나 자동 채점 결과가 아닙니다.</p>
   {Object.entries(ratings).map(([k,v])=><p key={k}>{v}: {items.filter(i=>i.rating===k).length}개</p>)}
   {items.map(i=><details key={i.cardId}>
     <summary>{i.title} · {i.kind==="TRANSFER"?"응용":"개념"} · {ratings[i.rating||""]} · {origin(i)}
       {" · "}{i.currentDue?"다음 복습 "+i.currentDue:"일정 미확인"}</summary>
     <h3>질문</h3><p>{i.prompt}</p><PredictionCode example={i.example}/>
     <h3>내 답안</h3><p style={{whiteSpace:"pre-wrap"}}>{i.answer}</p>
     <h3>참고 답안</h3><p>{i.reference}</p>
     <p>{i.rubric}</p>
     <a href={"#/adaptive-path/"+i.nodeId}>선수 개념 확인 →</a>
   </details>)}
 </>;
}
export function RetentionLab({initialNode=""}:{initialNode?:string}){
 const [catalog,setCatalog]=useState<Catalog|null>(null),[history,setHistory]=useState<History[]>([]),[session,setSession]=useState<Session|null>(null),[domain,setDomain]=useState("ALL"),[mode,setMode]=useState("MIXED"),[count,setCount]=useState(10),[answer,setAnswer]=useState(""),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const [autoApply,setAutoApply]=useState(false),[autoNotice,setAutoNotice]=useState("");
 const [aiEnabled,setAiEnabled]=useState(false),[aiConsent,setAiConsent]=useState(false),[aiResult,setAiResult]=useState<Semantic|null>(null);
 useEffect(()=>{api<{enabled:boolean}>("/retention/semantic/status").then(x=>setAiEnabled(x.enabled===true)).catch(()=>{});},[]);
 async function evaluate(){if(!session||!item||!aiEnabled||!aiConsent||busy)return;setBusy(true);setError("");setAiResult(null);try{const request={sessionId:session.id,position:item.position,consentToLocalAI:true};if(autoApply){const x=await api<{reply:Semantic;session:Session|null;notice:string}>("/retention/semantic/evaluate-and-review","POST",request);setAiResult(x.reply);if(x.session){setSession(x.session);setAutoNotice(x.notice+" · "+x.reply.assessment.missing);setAiResult(null);setAiConsent(false);setAutoApply(false);await refresh();} }else setAiResult(await api<Semantic>("/retention/semantic/evaluate","POST",request));}catch(e){setError(e instanceof Error?e.message:"AI 평가 실패");}finally{setBusy(false);}}
 async function refresh(){const [c,h]=await Promise.all([api<Catalog>("/retention"),api<History[]>("/retention/history")]);setCatalog(c);setHistory(h);}
 useEffect(()=>{refresh().catch(()=>setError("학습 기록 조회 실패"));},[]);
 async function performRefresh(){
  if(busy)return;
  setBusy(true);setError("");
  try{await refresh();}catch{setError("학습 기록 조회 실패");}finally{setBusy(false);}
 }
 async function perform(action:()=>Promise<Session>){if(busy)return;setBusy(true);setError("");try{const s=await action();setSession(s);setAutoNotice("");setAnswer("");setAiResult(null);setAiConsent(false);setAutoApply(false);if(s.status==="DONE")await refresh();}catch(e){setError(e instanceof Error?e.message:"요청 실패");}finally{setBusy(false);}}
 const scoped=catalog?.cards.filter(card=>card.nodeId===initialNode)??[];
 const pool=initialNode?scoped:catalog?.cards.filter(c=>domain==="ALL"||c.domain===domain)??[];
 const hasPreview=!!catalog?.cards.length&&pool.every(c=>Array.isArray(c.eligibleModes));
 const available=pool.filter(c=>c.eligibleModes?.includes(mode)).length;
 const unavailable=(!!initialNode&&!scoped.length)||(hasPreview&&available===0);
 const alternative=mode!=="MIXED"&&pool.some(c=>c.eligibleModes?.includes("MIXED"))?"MIXED":
   mode!=="RETRY"&&pool.some(c=>c.eligibleModes?.includes("RETRY"))?"RETRY":null;
 const nextDue=pool.flatMap(c=>c.schedule&&!c.eligibleModes?.includes("DUE")?[c.schedule.due]:[]).sort()[0];
 const item=session?.items.find(i=>i.rating===null);
 return <div className="spring-course"><h1>누적 인출 · 장기 복습</h1><p>선택지나 해설 없이 먼저 답합니다. 제출 이후 참고 답안을 비교하여 자기평가합니다. 로컬 AI 비교는 선택 사항입니다. 자동 등록을 따로 선택하면 다시 학습·어려웠음 평가가 일정에 반영됩니다.</p>
 {error&&<p role="alert">{error}</p>}{autoNotice&&<p role="status">{autoNotice}</p>}
 {!session&&catalog&&<section className="card"><h2>오늘의 학습</h2>{initialNode?<div>
   <h3>{scoped[0]?.title??"연결된 인출 문항이 없습니다"}</h3>
   <p>선택한 단원 {scoped.length}문항 · 신규 {scoped.filter(c=>!c.schedule).length}</p>
   <ul>{scoped.map(c=><li key={c.id}>{c.kind==="TRANSFER"?"응용":"개념"} · {c.schedule?"다음 복습 "+c.schedule.due:"신규"}</li>)}</ul>
   <a href="#/retention">전체 단원으로 돌아가기</a>
 </div>:<><p>전체 {catalog.total}문항 · 기한 도래 {catalog.due} · 신규 {catalog.fresh} · 평가 {catalog.attempts}회</p>
 <label>분야 <select value={domain} disabled={busy} onChange={e=>setDomain(e.target.value)}>{["ALL","JAVA","SPRING","MYSQL","H2"].map(x=><option key={x}>{x}</option>)}</select></label></>}
 <label>시험 유형 <select value={mode} disabled={busy} onChange={e=>setMode(e.target.value)}><option value="MIXED">기한 도래 + 신규</option><option value="DUE">기한 도래만</option><option value="NEW">신규만</option><option value="RETRY">최근 어려움·실패 즉시 재시험</option></select></label>
 <label>최대 문항 수 <select value={count} disabled={busy} onChange={e=>setCount(Number(e.target.value))}>{[2,5,10,20,30].map(n=><option key={n}>{n}</option>)}</select></label>
 {hasPreview&&<div aria-live="polite">
   <p>선택 조건에 맞는 문항 {available}개 · 이번 시험 {Math.min(available,count)}개</p>
   {!available&&<div className="notice">
     <p>현재 조건으로 시작할 문항이 없습니다.{nextDue?" 다음 복습일은 "+nextDue+"입니다.":""}</p>
     {alternative&&<button disabled={busy} onClick={()=>setMode(alternative)}>
       {alternative==="RETRY"?"어려웠던 문항으로 전환":"기한 도래 + 신규로 전환"}
     </button>}
     <button disabled={busy} onClick={()=>performRefresh()}>일정 다시 확인</button>
   </div>}
 </div>}
 <button disabled={busy||unavailable} onClick={()=>perform(()=>api<Session>("/retention/sessions","POST",{domain:scoped[0]?.domain??domain,mode,count,nodeId:initialNode||null}))}>인출 시험 시작</button><h3>이전 시험 · 전체 단원</h3>{history.map(h=><button key={h.id} disabled={busy} onClick={()=>perform(()=>api<Session>("/retention/sessions/"+h.id))}>{h.createdAt.slice(0,16)} · {h.status==="DONE"?"완료":"이어하기"}</button>)}</section>}
 {session&&<section className="card"><p>{session.items.filter(i=>i.rating!==null).length}/{session.items.length} 평가 완료</p>
 {item?<><small>{item.domain} · {item.kind==="TRANSFER"?"응용 인출":"개념 인출"}</small><h2>{item.title}</h2><p>{item.prompt}</p><PredictionCode example={item.example}/>
 {item.answer===null?<><label htmlFor="retention-answer">자료 없이 답안 작성</label><textarea id="retention-answer" rows={7} maxLength={3000} value={answer} disabled={busy} onChange={e=>setAnswer(e.target.value)} style={{width:"100%",boxSizing:"border-box"}}/><button disabled={busy||!answer.trim()} onClick={()=>perform(()=>api<Session>("/retention/sessions/"+session.id+"/answer","POST",{position:item.position,answer}))}>답안 제출 후 해설 보기</button></>:<><h3>내 답안</h3><p style={{whiteSpace:"pre-wrap"}}>{item.answer}</p><h3>참고 답안</h3><p>{item.reference}</p><p>{item.rubric}</p><section className="card"><h4>AI 서술형 의미 비교 (선택)</h4><p>로컬 모델 {aiEnabled?"설정 ON":"설정 OFF"} · 기본은 추천 평가이며, 선택 시 실패·어려움만 복습 일정에 자동 반영합니다.</p><label><input type="checkbox" checked={aiConsent} disabled={busy} onChange={e=>setAiConsent(e.target.checked)}/> 내 답안과 참고 답안을 로컬 AI에 보내는 데 동의</label><label><input type="checkbox" checked={autoApply} disabled={busy||!aiConsent} onChange={e=>setAutoApply(e.target.checked)}/> AGAIN/HARD이면 다음 날 복습 자동 등록 (GOOD/UNCERTAIN은 직접 평가)</label><button disabled={busy||!aiConsent||!aiEnabled} onClick={evaluate}>{autoApply?"평가 및 실패 복습 등록":"서술형 답안 평가"}</button>{aiResult&&<><p>{aiResult.notice}</p><p>추천: {ratings[aiResult.assessment.verdict]||"판정 보류"}</p><p>맞은 부분: {aiResult.assessment.correct}</p><p>부족한 부분: {aiResult.assessment.missing}</p><p>다음 인출: {aiResult.assessment.next}</p></>}</section><div className="actions">{Object.entries(ratings).map(([k,v])=><button key={k} disabled={busy} onClick={()=>perform(()=>api<Session>("/retention/sessions/"+session.id+"/rate","POST",{position:item.position,rating:k}))}>{v}</button>)}</div></>}</>:<ReviewSummary items={session.items}/>}
 <button disabled={busy} onClick={()=>{setSession(null);setAnswer("");setAutoNotice("");setAutoApply(false);setAiResult(null);setAiConsent(false);refresh().catch(()=>setError("기록 조회 실패"));}}>시험 목록으로</button></section>}
 <p>복습 간격: 1 → 3 → 7 → 14 → 30일. 기한 전 성공은 간격을 늘리지 않습니다. 어려움/실패는 다음 날 다시 확인합니다. 서버 날짜 기준.</p></div>;
}
