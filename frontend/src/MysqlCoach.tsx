import React,{useEffect,useState} from "react";
import {api} from "./api";
const labels:Record<string,string>={observation:"확인 범위",reason:"원인과 동작 원리",whyLearn:"왜 배우나요?",whyUse:"왜 사용하나요? · 대안",backend:"실무 백엔드",aiEra:"AI 시대 응용 및 검증",nextStep:"직접 할 다음 단계",transferQuestion:"응용 질문",limits:"검증하지 못한 것"};
export function MysqlCoach({unitId,revision,sql}:{unitId:string;revision:string;sql:string}){
 const [ready,setReady]=useState(false),[consent,setConsent]=useState(false),[explain,setExplain]=useState(false),[mode,setMode]=useState("hint"),[question,setQuestion]=useState(""),[busy,setBusy]=useState(false),[error,setError]=useState(""),[reply,setReply]=useState<{model:string;sourceUrl:string;answer:Record<string,string>;plan?:{dataset:string;version:string;rows:Record<string,string|null>[]}|null}|null>(null);
 useEffect(()=>{let live=true;api<{enabled:boolean}>("/mysql-course/coach/status").then(v=>{if(live)setReady(v.enabled);}).catch(()=>{});return()=>{live=false;};},[]);
 async function ask(){if(!ready||!consent||busy||!sql.trim()||new TextEncoder().encode(sql).length>5000)return;setBusy(true);setError("");setReply(null);try{setReply(await api("/mysql-course/coach/review","POST",{unitId,revision,sql,mode,question,consentToLocalAI:true,includeExplain:explain}));}catch(e){setError(e instanceof Error?e.message:"AI 분석 실패");}finally{setBusy(false);}}
 return <section className="code-coach"><h3>MySQL AI 코드 코치</h3><p>기본은 정적 검토입니다. 선택하면 공개 데이터에서 실제 EXPLAIN 계획을 받아 분석합니다. 실제 실행 시간이나 운영 성능은 추측하지 않습니다. 오류 메시지는 질문에 직접 적을 수 있습니다. SQL 자동 수정 및 외부 API 호출은 하지 않습니다.</p>
 {!ready&&<p>로컬 Ollama 설정을 확인하세요. 기본 학습은 계속 가능합니다.</p>}
 <label>분석 방식 <select value={mode} disabled={busy} onChange={e=>setMode(e.target.value)}><option value="hint">최소 힌트</option><option value="review">리뷰와 대안</option></select></label>
 <label htmlFor="mysql-coach-question">SQL 질문 또는 오류 메시지</label><textarea id="mysql-coach-question" value={question} maxLength={400} disabled={busy} onChange={e=>setQuestion(e.target.value)}/>
 <label><input type="checkbox" checked={explain} disabled={busy||!/^\\s*(SELECT|WITH)\\b/i.test(sql)} onChange={e=>setExplain(e.target.checked)}/> 실제 MySQL EXPLAIN 포함 (공개 데이터 SELECT/WITH만)</label>
 <label><input type="checkbox" checked={consent} disabled={busy} onChange={e=>setConsent(e.target.checked)}/> 현재 SQL과 단원 자료를 내 PC의 로컬 전용 Ollama로 전송하는 데 동의합니다.</label>
 <p className="muted small">민감 정보를 입력하지 마세요. AI 분석은 DB에 저장되지 않습니다. SQL 변경 시 기존 답변과 동의가 초기화됩니다.</p>
 <button disabled={!ready||!consent||busy||!sql.trim()||new TextEncoder().encode(sql).length>5000} onClick={ask}>{busy?"분석 중…":"MySQL 코드 분석 요청"}</button>
 {error&&<p role="alert">{error}</p>}{reply&&<div className="coach-reply"><p>모델 {reply.model} · AI 해석은 검토가 필요합니다.</p>{reply.plan?<><h4>서버에서 받은 실제 EXPLAIN · {reply.plan.version}</h4><p>공개 데이터 {reply.plan.dataset} · 추정 행 수와 계획이며 실행 성능 측정이 아닙니다.</p><pre>{JSON.stringify(reply.plan.rows,null,2)}</pre></>:<p>정적 분석 · 실제 EXPLAIN 없음</p>}{Object.entries(labels).map(([k,label])=><section key={k}><h4>{label}</h4><p>{reply.answer[k]}</p></section>)}<a href={reply.sourceUrl} target="_blank" rel="noreferrer">단원 공식 문서 (답변 자체의 검증 출처는 아님)</a></div>}
 </section>;
}
