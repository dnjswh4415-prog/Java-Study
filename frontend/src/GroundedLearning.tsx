import React,{useEffect,useState} from "react";
import {api} from "./api";
type Card={id:string;domain:string;version:string;title:string;url:string;evidence:string;practice:string;checkedOn:string};
type Search={corpusVersion:string;status:string;sources:Card[];notice:string};
type Reply={model:string;answer:{status:string;claims:{text:string;sourceId:string;support:string}[];whyLearn:string;practice:string;limits:string};sources:Card[];verificationNotice:string};
export function GroundedLearning(){
 const [domain,setDomain]=useState("JAVA"),[q,setQ]=useState(""),[found,setFound]=useState<Search|null>(null),[reply,setReply]=useState<Reply|null>(null),[enabled,setEnabled]=useState(false),[consent,setConsent]=useState(false),[busy,setBusy]=useState(false),[error,setError]=useState("");
 useEffect(()=>{let active=true;api<{enabled:boolean}>("/grounded/status").then(v=>{if(active)setEnabled(v.enabled);}).catch(()=>{});return()=>{active=false;};},[]);
 function reset(){setFound(null);setReply(null);setConsent(false);setError("");}
 async function find(){if(busy||!q.trim())return;reset();setBusy(true);try{setFound(await api<Search>("/grounded/search?domain="+encodeURIComponent(domain)+"&q="+encodeURIComponent(q)));}catch(e){setError(e instanceof Error?e.message:"검색 실패");}finally{setBusy(false);}}
 async function explain(){if(!enabled||!consent||busy||found?.status!=="MATCH")return;setBusy(true);setError("");setReply(null);try{setReply(await api<Reply>("/grounded/explain","POST",{domain,question:q,corpusVersion:found.corpusVersion,consentToLocalAI:true}));}catch(e){setError(e instanceof Error?e.message:"설명 실패");}finally{setBusy(false);}}
 return <div className="spring-course"><h1>공식 근거 학습실 · RAG</h1><p>Java 21, Spring Framework 6.2, MySQL 8.4를 분리해 검색합니다. AI를 호출하지 않아도 공식 문서 요약과 검증 실습을 읽을 수 있습니다. 검색은 편집 키워드 기반이며 임베딩·의미 판정은 아닙니다.</p>
 <label>기술 범위 <select value={domain} disabled={busy} onChange={e=>{setDomain(e.target.value);reset();}}><option value="JAVA">Java 21</option><option value="SPRING">Spring 6.2</option><option value="MYSQL">MySQL 8.4</option></select></label>
 <label htmlFor="grounded-question">공부하고 싶은 질문</label><textarea id="grounded-question" value={q} disabled={busy} maxLength={500} onChange={e=>{setQ(e.target.value);reset();}} placeholder="예: 가상 스레드를 사용하면 DB 연결 제한도 사라지나요?" style={{width:"100%",boxSizing:"border-box"}}/><button disabled={busy||!q.trim()} onClick={find}>공식 근거 검색</button>
 {busy&&<p role="status">요청 처리 중…</p>}{error&&<p role="alert">{error}</p>}
 {found&&<section><p>{found.notice}</p>{found.sources.map(c=><section className="card" key={c.id}><h3>{c.title}</h3><small>{c.version} · {c.checkedOn} · {c.id}</small><p>{c.evidence}</p><p>직접 검증: {c.practice}</p><a href={c.url} target="_blank" rel="noreferrer">공식 문서 원문 ↗</a></section>)}
 {found.status==="MATCH"&&<section className="card"><h3>근거와 함께 AI에게 질문하기</h3><p>로컬 AI {enabled?"사용 가능":"설정 OFF"} · 모델이 작성한 설명은 별도 검토가 필요합니다.</p><label><input type="checkbox" checked={consent} disabled={busy} onChange={e=>setConsent(e.target.checked)}/> 질문과 검색된 요약을 로컬 전용 Ollama에 보내는 데 동의합니다.</label><button disabled={!enabled||!consent||busy} onClick={explain}>근거 기반 설명 요청</button></section>}</section>}
 {reply&&<section className="card"><h2>AI 설명</h2><p>{reply.model} · {reply.answer.status==="INSUFFICIENT"?"근거 부족":"근거 연결 확인"}</p><p>{reply.verificationNotice}</p>{reply.answer.claims.map((c,i)=><section key={i}><h4>{c.text}</h4><p>연결된 요약: {c.support}</p><a href={reply.sources.find(s=>s.id===c.sourceId)?.url} target="_blank" rel="noreferrer">{c.sourceId} 공식 문서</a></section>)}<h4>왜 배우나요?</h4><p>{reply.answer.whyLearn}</p><h4>직접 검증하는 방법 (AI 제안)</h4><p>{reply.answer.practice}</p><h4>한계</h4><p>{reply.answer.limits}</p></section>}
 </div>;
}
