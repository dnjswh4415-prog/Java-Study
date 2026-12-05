import React,{useEffect,useState} from "react";
import {api} from "./api";
type Catalog={total:number;due:number;fresh:number;attempts:number;cards:{id:string;nodeId:string;domain:string;title:string;kind:string;schedule:{stage:number;due:string;attempts:number;lapses:number}|null}[]};
type Item={position:number;cardId:string;nodeId:string;domain:string;title:string;kind:string;prompt:string;answer:string|null;reference:string|null;rubric:string|null;rating:string|null};
type Session={id:string;status:string;items:Item[]};
type History={id:string;status:string;createdAt:string};
const ratings:Record<string,string>={AGAIN:"다시 학습",HARD:"어려웠음",GOOD:"자료 없이 설명 가능"};
export function RetentionLab({initialNode=""}:{initialNode?:string}){
 const [catalog,setCatalog]=useState<Catalog|null>(null),[history,setHistory]=useState<History[]>([]),[session,setSession]=useState<Session|null>(null),[domain,setDomain]=useState("ALL"),[mode,setMode]=useState("MIXED"),[count,setCount]=useState(10),[answer,setAnswer]=useState(""),[busy,setBusy]=useState(false),[error,setError]=useState("");
 async function refresh(){const [c,h]=await Promise.all([api<Catalog>("/retention"),api<History[]>("/retention/history")]);setCatalog(c);setHistory(h);}
 useEffect(()=>{refresh().catch(()=>setError("학습 기록 조회 실패"));},[]);
 async function perform(action:()=>Promise<Session>){if(busy)return;setBusy(true);setError("");try{const s=await action();setSession(s);setAnswer("");if(s.status==="DONE")await refresh();}catch(e){setError(e instanceof Error?e.message:"요청 실패");}finally{setBusy(false);}}
 const item=session?.items.find(i=>i.rating===null);
 return <div className="spring-course"><h1>누적 인출 · 장기 복습</h1><p>선택지나 해설 없이 먼저 답합니다. 제출 이후 참고 답안을 비교하여 자기평가합니다. AI 자동 채점이나 숙련도 인증이 아닙니다.</p>
 {error&&<p role="alert">{error}</p>}
 {!session&&catalog&&<section className="card"><h2>오늘의 학습</h2><p>전체 {catalog.total}문항 · 기한 도래 {catalog.due} · 신규 {catalog.fresh} · 평가 {catalog.attempts}회</p>{initialNode&&<p>선택한 선수 단원만 출제합니다.</p>}
 <label>분야 <select value={domain} disabled={busy} onChange={e=>setDomain(e.target.value)}>{["ALL","JAVA","SPRING","MYSQL","H2"].map(x=><option key={x}>{x}</option>)}</select></label>
 <label>시험 유형 <select value={mode} disabled={busy} onChange={e=>setMode(e.target.value)}><option value="MIXED">기한 도래 + 신규</option><option value="DUE">기한 도래만</option><option value="NEW">신규만</option><option value="RETRY">최근 어려움·실패 즉시 재시험</option></select></label>
 <label>최대 문항 수 <select value={count} disabled={busy} onChange={e=>setCount(Number(e.target.value))}>{[2,5,10,20,30].map(n=><option key={n}>{n}</option>)}</select></label>
 <button disabled={busy} onClick={()=>perform(()=>api<Session>("/retention/sessions","POST",{domain,mode,count,nodeId:initialNode||null}))}>인출 시험 시작</button><h3>이전 시험</h3>{history.map(h=><button key={h.id} disabled={busy} onClick={()=>perform(()=>api<Session>("/retention/sessions/"+h.id))}>{h.createdAt.slice(0,16)} · {h.status==="DONE"?"완료":"이어하기"}</button>)}</section>}
 {session&&<section className="card"><p>{session.items.filter(i=>i.rating!==null).length}/{session.items.length} 평가 완료</p>
 {item?<><small>{item.domain} · {item.kind==="TRANSFER"?"응용 인출":"개념 인출"}</small><h2>{item.title}</h2><p>{item.prompt}</p>
 {item.answer===null?<><label htmlFor="retention-answer">자료 없이 답안 작성</label><textarea id="retention-answer" rows={7} maxLength={3000} value={answer} disabled={busy} onChange={e=>setAnswer(e.target.value)} style={{width:"100%",boxSizing:"border-box"}}/><button disabled={busy||!answer.trim()} onClick={()=>perform(()=>api<Session>("/retention/sessions/"+session.id+"/answer","POST",{position:item.position,answer}))}>답안 제출 후 해설 보기</button></>:<><h3>내 답안</h3><p style={{whiteSpace:"pre-wrap"}}>{item.answer}</p><h3>참고 답안</h3><p>{item.reference}</p><p>{item.rubric}</p><div className="actions">{Object.entries(ratings).map(([k,v])=><button key={k} disabled={busy} onClick={()=>perform(()=>api<Session>("/retention/sessions/"+session.id+"/rate","POST",{position:item.position,rating:k}))}>{v}</button>)}</div></>}</>:<><h2>시험 완료</h2><p>자기평가 결과입니다. 자동 채점과 구분합니다.</p>{Object.entries(ratings).map(([k,v])=><p key={k}>{v}: {session.items.filter(i=>i.rating===k).length}개</p>)}{session.items.map(i=><details key={i.cardId}><summary>{i.title} · {ratings[i.rating||""]}</summary><p>{i.prompt}</p><p>{i.answer}</p><p>{i.reference}</p><a href={"#/adaptive-path/"+i.nodeId}>선수 개념 확인 →</a></details>)}</>}
 <button disabled={busy} onClick={()=>{setSession(null);setAnswer("");refresh().catch(()=>setError("기록 조회 실패"));}}>시험 목록으로</button></section>}
 <p>복습 간격: 1 → 3 → 7 → 14 → 30일. 기한 전 성공은 간격을 늘리지 않습니다. 어려움/실패는 다음 날 다시 확인합니다. 서버 날짜 기준.</p></div>;
}
