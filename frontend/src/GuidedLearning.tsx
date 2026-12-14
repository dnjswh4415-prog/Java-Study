import React,{useState} from "react";
import {api} from "./api";
type Step={id:string;title:string;kind:string;href:string;instruction:string;remediation:string};
type Evidence={outcome:string;eligible:boolean;mode:string;recordId:string|null;passed:number|null;total:number|null;observedAt:string|null;detail:string};
type Session={id:string;revision:string;status:string;stepIndex:number;enteredAt:string;steps:Step[];current:Step|null;questions:{id:string;prompt:string;choices:string[]}[];observation:Evidence|null;events:{stepIndex:number;evidence:Evidence;at:string}[];sourceComparison?:string|null;notice:string};
type Summary={id:string;revision:string;status:string;stepIndex:number;createdAt:string};
const labels:Record<string,string>={ACTIVE:"진행 중",COMPLETE:"완료",ABANDONED:"중단",QUIZ_PASS:"고정 문항 통과",SELF_RECORDED:"자기 설명 기록",PREDICTION_PASS:"예측 정답",CONTRACT_PASS:"전체 계약 통과",SELF_ASSESSED:"면접 자기평가",REVISIT:"재학습 필요",UNOBSERVED:"평가 기록 없음",EXECUTION_UNCONFIRMED:"실행 미확인"};
function Proof({proof}:{proof:Evidence}){return <div className="notice"><strong>{labels[proof.outcome]||proof.outcome}</strong><p>{proof.mode}{proof.total!==null&&" · "+proof.passed+"/"+proof.total}{proof.recordId&&" · 기록 "+proof.recordId}{proof.observedAt&&" · "+proof.observedAt.slice(0,19).replace("T"," ")}</p><p>{proof.detail}</p></div>}
export function GuidedLearning(){
 const [session,setSession]=useState<Session|null>(null),[history,setHistory]=useState<Summary[]|null>(null),[answers,setAnswers]=useState<Record<string,number>>({}),[note,setNote]=useState(""),[busy,setBusy]=useState(false),[error,setError]=useState(""),[confirmAbandon,setConfirmAbandon]=useState(false);
 async function run(fn:()=>Promise<void>){if(busy)return;setBusy(true);setError("");try{await fn();}catch(e){setError(e instanceof Error?e.message:"학습 세션 요청 실패");}finally{setBusy(false);}}
 function show(s:Session){if(!s||!Array.isArray(s.steps)||!Array.isArray(s.events))throw Error("세션 응답 형식 오류");
  const sameReflection=session?.id===s.id&&session.stepIndex===s.stepIndex&&session.status==="ACTIVE"
    &&s.status==="ACTIVE"&&session.current?.kind==="REFLECTION"&&s.current?.kind==="REFLECTION"
    &&session.revision===s.revision&&session.current.id===s.current.id;
  setSession(s);setAnswers({});
  if(!sameReflection)setNote("");
  setConfirmAbandon(false);
 }
 async function refreshHistory(){setHistory(await api<Summary[]>("/guided-learning"));}
 const step=session?.current;
 const canSubmit=!!step&&(step.kind==="QUIZ"?session!.questions.every(q=>answers[q.id]!==undefined):step.kind==="REFLECTION"?note.trim().length>=20:!!session!.observation&&session!.observation.outcome!=="UNOBSERVED");
 return <section className="card">
 <h1>통합 학습 세션 · Spring 트랜잭션</h1><p>선수 개념부터 구현, 실제 DB 검증, 코드 판별, 응용 시험, 면접까지 8단계로 진행합니다. 기존 채점 기록을 서버에서 확인하며, AI는 자동으로 호출하지 않습니다.</p>
 <div className="actions"><button disabled={busy} onClick={()=>run(async()=>{show(await api<Session>("/guided-learning","POST"));await refreshHistory();})}>통합 세션 시작 / 이어가기</button><button disabled={busy} onClick={()=>run(refreshHistory)}>저장된 세션 조회</button><a href="#/home">오늘 학습으로 돌아가기</a></div>
 {error&&<p role="alert">{error}</p>}
 {history&&<label>저장된 세션 <select disabled={busy} value={session?.id||""} onChange={e=>{const id=e.target.value;if(id)run(async()=>show(await api<Session>("/guided-learning/"+id)));}}><option value="">선택</option>{history.map(s=><option key={s.id} value={s.id}>{s.createdAt.slice(0,16)} · {labels[s.status]} · {s.stepIndex}/8</option>)}</select></label>}
 {session&&<><h2>{labels[session.status]} · {session.stepIndex}/8 단계</h2><progress aria-label="통합 학습 단계 진행률" max={8} value={session.stepIndex}/>
 <ol>{session.steps.map((s,i)=><li key={s.id} aria-current={session.status==="ACTIVE"&&session.stepIndex===i?"step":undefined}>{s.title} · {i<session.stepIndex?"조건 충족":i===session.stepIndex&&session.status==="ACTIVE"?"현재":"미진행"}</li>)}</ol>
 {session.sourceComparison&&<aside className="notice" aria-label="DB별 제출 코드 비교">
  <strong>H2와 MySQL 코드 비교</strong><p>{session.sourceComparison}</p>
  <a href="#/progressive-project">같은 코드로 두 환경에서 구현 검증하기</a>
 </aside>}
 {step&&<article className="card"><h3>{session.stepIndex+1}. {step.title}</h3><p>{step.instruction}</p><p><a href={step.href}>기존 학습·평가 화면 열기 →</a> · <a href={step.remediation}>취약 개념 다시 학습</a></p>
 {step.kind==="QUIZ"&&session.questions.map(q=><fieldset key={q.id}><legend>{q.prompt}</legend>{q.choices.map((v,i)=><label key={i}><input type="radio" name={q.id} checked={answers[q.id]===i} disabled={busy} onChange={()=>setAnswers(x=>({...x,[q.id]:i}))}/>{v}</label>)}</fieldset>)}
 {step.kind==="REFLECTION"&&<label>직접 정리한 개념 설명 (20~2000자)<textarea rows={5} maxLength={2000} disabled={busy} value={note} onChange={e=>setNote(e.target.value)}/></label>}
 {session.observation&&<><Proof proof={session.observation}/><button disabled={busy} onClick={()=>run(async()=>show(await api<Session>("/guided-learning/"+session.id)))}>현재 단계 평가 기록 다시 조회</button></>}
 <button disabled={busy||!canSubmit} onClick={()=>run(async()=>{show(await api<Session>("/guided-learning/"+session.id+"/submit","POST",{stepIndex:session.stepIndex,answers:step.kind==="QUIZ"?session.questions.map(q=>answers[q.id]):null,note:step.kind==="REFLECTION"?note:null}));await refreshHistory();})}>{step.kind==="QUIZ"?"답안 제출":step.kind==="REFLECTION"?"자기 설명 저장":"평가 기록 확인 및 단계 반영"}</button>
 {session.events.at(-1)?.stepIndex===session.stepIndex&&<Proof proof={session.events.at(-1)!.evidence}/>}
 <p><a href="#/home">지금 중단하고 나중에 이어가기</a></p>
 <label><input type="checkbox" checked={confirmAbandon} disabled={busy} onChange={e=>setConfirmAbandon(e.target.checked)}/> 이 세션을 중단 상태로 보존하고 새 세션을 시작할 수 있게 합니다.</label><button disabled={busy||!confirmAbandon} onClick={()=>run(async()=>{show(await api<Session>("/guided-learning/"+session.id+"/abandon","POST",{stepIndex:session.stepIndex}));await refreshHistory();})}>세션 중단 확정</button>
 </article>}
 {session.status==="COMPLETE"&&<p role="status">8단계의 지정 조건을 충족했습니다. 실제 숙련도나 무도움 구현을 인증하지 않습니다.</p>}
 <details><summary>단계별 저장된 평가 근거 ({session.events.length}건)</summary>{session.events.map((e,i)=><article key={i}><h4>{e.stepIndex+1}단계 · {e.at.slice(0,16)}</h4><Proof proof={e.evidence}/></article>)}</details><p className="muted">{session.notice}</p></>}
 </section>;
}
