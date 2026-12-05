import React,{useEffect,useState} from "react";
import {api} from "./api";
type Candidate={a:string;b:string;distinctDays:number;reason:string};
type Target={id:string;domain:string;title:string;status:string;priority:number};
type Card={id:string;title:string;version:string;evidence:string;practice:string;url:string};
type Step={id:string;domain:string;title:string;distance:number;status:string;why:string;application:string;aiEra:string;href:string;next:{label:string;href:string;reason:string};requiredBy:{id:string;title:string;reason:string;reviewWeight:number}[];prerequisites:{id:string;reason:string}[];modes:{mode:string;label:string;events:number;latestOutcome:string|null;due:boolean}[];sources:Card[];sourceUrl:string};
type Catalog={asOf:string;targets:Target[];recommended:Target[];edgeCount:number};
type Plan={asOf:string;target:string;depth:number;discovered:number;steps:Step[];skipped:Step[];beyondDepth:{id:string;title:string}[]};
const labels:Record<string,string>={REVISIT:"다시 확인 필요",DUE:"복습 기한 도래",UNOBSERVED:"아직 평가 기록 없음",ONE_MODE:"한 가지 방식에서 확인",MULTIPLE_MODES:"여러 방식에서 확인"};
const domains:Record<string,string>={JAVA:"Java 21",SPRING:"Spring Boot",MYSQL:"MySQL 8.4",H2:"H2 SQL"};
export function AdaptivePath({initialTarget=""}:{initialTarget?:string}){
 const [catalog,setCatalog]=useState<Catalog|null>(null),[target,setTarget]=useState(initialTarget),[domain,setDomain]=useState("ALL"),[depth,setDepth]=useState(4),[skip,setSkip]=useState(true),[plan,setPlan]=useState<Plan|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 useEffect(()=>{let live=true;api<Catalog>("/adaptive-path").then(v=>{if(live){setCatalog(v);setTarget(t=>v.targets.some(x=>x.id===t)?t:(v.recommended[0]?.id||v.targets[0]?.id||""));}}).catch(()=>{if(live)setError("학습 기록 조회 실패. 미학습으로 판단하지 않습니다.");});return()=>{live=false;};},[]);
 const [candidates,setCandidates]=useState<Candidate[]|null>(null),[candidateError,setCandidateError]=useState(false);
 async function discover(){setCandidateError(false);try{setCandidates(await api<Candidate[]>("/discovered-relations"));}catch{setCandidateError(true);}}
 function clear(){setPlan(null);setError("");}
 async function calculate(){if(!target||busy)return;setBusy(true);clear();try{setPlan(await api<Plan>("/adaptive-path/"+encodeURIComponent(target)+"?depth="+depth+"&skipConfirmed="+skip));}catch(e){setError(e instanceof Error?e.message:"경로 계산 실패");}finally{setBusy(false);}}
 return <div className="spring-course"><h1>나의 선수 개념 학습 경로 · BFS + RAG</h1><p>공부할 목표를 고르면 선수 개념을 너비 우선 탐색하고, 실제 학습 기록에서 확인이 필요한 내용을 골라 선행 학습 순서로 정렬합니다. 읽기나 한 번의 정답을 숙련도라고 판단하지 않습니다.</p>
 {error&&<p role="alert">{error}</p>}{!catalog&&!error&&<p role="status">학습 기록 조회 중…</p>}
 {catalog&&<section className="card"><p>{catalog.targets.length}개 단원 · {catalog.edgeCount}개 선수 관계</p><h2>추천 목표</h2><button onClick={discover}>학습 기록에서 새 복습 연결 탐색</button>{candidateError&&<p role="alert">연결 후보 조회 실패</p>}{candidates&&<section><p>공동 실패 후보 {candidates.length}개 · 선수 방향 미확인 (기본 그래프 변경 없음)</p>{candidates.map(c=><p key={c.a+":"+c.b}><a href={"#/adaptive-path/"+c.a}>{catalog.targets.find(t=>t.id===c.a)?.title||c.a}</a> ↔ <a href={"#/adaptive-path/"+c.b}>{catalog.targets.find(t=>t.id===c.b)?.title||c.b}</a> · {c.distinctDays}일</p>)}</section>}{catalog.recommended.map(t=><button key={t.id} disabled={busy} onClick={()=>{setDomain("ALL");setTarget(t.id);clear();}}>{t.title} · {labels[t.status]}</button>)}
 <label>분야 <select value={domain} disabled={busy} onChange={e=>{setDomain(e.target.value);const v=catalog.targets.find(t=>e.target.value==="ALL"||t.domain===e.target.value);setTarget(v?.id||"");clear();}}><option value="ALL">전체</option>{Object.entries(domains).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></label>
 <label>학습 목표 <select value={target} disabled={busy} onChange={e=>{setTarget(e.target.value);clear();}}>{catalog.targets.filter(t=>domain==="ALL"||t.domain===domain).map(t=><option key={t.id} value={t.id}>{t.title} · {labels[t.status]}</option>)}</select></label>
 <label>선수 개념 탐색 깊이 <select value={depth} disabled={busy} onChange={e=>{setDepth(Number(e.target.value));clear();}}>{[1,2,3,4,5,6].map(n=><option key={n} value={n}>{n}단계</option>)}</select></label>
 <label><input type="checkbox" checked={skip} disabled={busy} onChange={e=>{setSkip(e.target.checked);clear();}}/> 여러 평가 방식에서 문제 신호 없는 선수 단원은 추천 목록에서 생략</label><button disabled={busy||!target} onClick={calculate}>학습 경로 계산</button></section>}
 {busy&&<p role="status">선수 개념 탐색 중…</p>}
 {plan&&<section><h2>나에게 필요한 학습 순서</h2><p>탐색 {plan.discovered}개 · 추천 {plan.steps.length}개 · 생략 {plan.skipped.length}개. 기록 조회 {plan.asOf.slice(0,16)}. 기본 선수 관계와 반복 실패 시 활성화되는 편집된 보조 관계입니다. 숙련도 증명이나 인과 관계 자동 발견은 아닙니다.</p>
 {plan.beyondDepth.length>0&&<p className="notice">현재 깊이 밖의 선수 개념 {plan.beyondDepth.map(b=>b.title).join(", ")}. 깊이를 높여 확인할 수 있습니다.</p>}
 {plan.steps.map((s,i)=><article className="card" key={s.id}><small>{i+1}단계 · {domains[s.domain]} · {s.distance===0?"최종 목표":"BFS 거리 "+s.distance}</small><h3>{s.title}</h3><p><strong>{labels[s.status]}</strong> · {s.next.reason}</p>
 {s.requiredBy.map(x=><p key={x.id}>연결 이유 ({x.title}): {x.reason}{x.reviewWeight>1?" · 반복 실패 기반 복습 가중치 "+x.reviewWeight:""}</p>)}<h4>왜 배우나요?</h4><p>{s.why}</p><h4>실무 활용</h4><p>{s.application}</p><h4>AI 시대의 검증</h4><p>{s.aiEra}</p>
 {s.modes.length>0&&<details><summary>실제 학습 기록</summary>{s.modes.map(m=><p key={m.mode}>{m.label}: {m.events}회 · {m.latestOutcome||"관찰 없음"}{m.due?" · 복습 기한":""}</p>)}</details>}
 <div className="actions"><a className="button" href={s.next.href}>{s.next.label} →</a><a href={s.href}>개념서 보기</a><a href={"#/retention/"+s.id}>자료 없이 인출하기</a></div>
 {s.sources.length>0?<details><summary>관련 공식 근거 {s.sources.length}개 (AI 호출 없음)</summary>{s.sources.map(c=><section key={c.id}><h4>{c.title}</h4><p>{c.version} · {c.evidence}</p><p>실습: {c.practice}</p><a href={c.url} target="_blank" rel="noreferrer">공식 문서 ↗</a>{" "}<a href={"#/grounded/"+s.domain+"/"+encodeURIComponent(c.title)}>RAG 질문 준비 →</a></section>)}</details>:<p>현재 이 단원에 직접 연결한 RAG 카드가 없습니다. <a href={s.sourceUrl} target="_blank" rel="noreferrer">단원 참고 문서</a></p>}</article>)}
 {plan.skipped.length>0&&<details><summary>생략한 선수 단원 {plan.skipped.length}개</summary>{plan.skipped.map(s=><p key={s.id}><a href={s.href}>{s.title}</a> · {labels[s.status]} (숙련도 확정 아님)</p>)}</details>}
 <button disabled={busy} onClick={calculate}>학습 후 최신 기록으로 다시 계산</button></section>}</div>;
}
