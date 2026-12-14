import React,{useState} from "react";
import {api} from "./api";
type Target={id:string;title:string;domain:string;status:string};
type Activity={kind:string;nodeId:string|null;title:string;href:string|null;minutes:number;reason:string};
type Roadmap={asOf:string;targetId:string;targetTitle:string;days:number;dailyMinutes:number;totalNodes:number;scheduledNodes:number;scheduledReviewRecords:number;remainingReviewRecords:number;deferredNodes:{id:string;title:string;status:string}[];remainingNodes:{id:string;title:string;status:string}[];calendar:{date:string;nodeId:string|null;plannedMinutes:number;activities:Activity[]}[];notice:string};
const kinds:Record<string,string>={REVIEW:"복습",CONCEPT:"개념",PRACTICE:"실습",TRANSFER:"응용",BUFFER:"보충",CHECKPOINT:"주간 인출"};
export function LongTermCurriculum({targets,disabled,onTodayTarget}:{targets:Target[];disabled:boolean;onTodayTarget?:(id:string)=>void}){
 const [target,setTarget]=useState(""),[days,setDays]=useState(14),[minutes,setMinutes]=useState(60),[skipObserved,setSkipObserved]=useState(false),[plan,setPlan]=useState<Roadmap|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState(""),[savedId,setSavedId]=useState("");
 function reset(){setPlan(null);setError("");setSavedId("");}
 async function preview(){if(busy||disabled)return;setBusy(true);reset();try{const result=await api<Roadmap>("/long-term-curriculum?"+new URLSearchParams({target,days:String(days),minutes:String(minutes),skipObserved:String(skipObserved)}));if(!result||!Array.isArray(result.calendar)||!Array.isArray(result.remainingNodes))throw Error("장기 계획 응답 형식 오류");setPlan(result);}catch(e){setError(e instanceof Error?e.message:"장기 계획 조회 실패");}finally{setBusy(false);}}
 async function save(){if(!plan||busy||disabled||savedId)return;setBusy(true);setError("");try{const result=await api<{id:string}>("/curriculum-history","POST",{target:plan.targetId,days,minutes,skipObserved});if(!result?.id)throw Error("저장 결과를 확인하지 못했습니다.");setSavedId(result.id);}catch(e){setError(e instanceof Error?e.message:"계획 저장 실패");}finally{setBusy(false);}}
 return <section className="card"><h3>장기 맞춤 커리큘럼</h3><p>현재 코딩·예측·인출 기록과 선수 개념을 바탕으로 앞으로의 학습 일정을 예상합니다. 계획은 기록을 변경하지 않으며 AI를 호출하지 않습니다.</p>
 <label>장기 학습 목표 <select disabled={busy||disabled} value={target} onChange={e=>{setTarget(e.target.value);reset();}}><option value="">취약 개념 자동 선택</option>{targets.map(t=><option key={t.id} value={t.id}>{t.domain} · {t.title}</option>)}</select></label>
 <label>장기 학습 기간 <select disabled={busy||disabled} value={days} onChange={e=>{setDays(Number(e.target.value));reset();}}>{[7,14,28].map(d=><option key={d} value={d}>{d}일</option>)}</select></label>
 <label>하루 학습 예산 <select disabled={busy||disabled} value={minutes} onChange={e=>{setMinutes(Number(e.target.value));reset();}}>{[30,45,60,75,90,105,120].map(n=><option key={n} value={n}>{n}분</option>)}</select></label>
 <label><input type="checkbox" checked={skipObserved} disabled={busy||disabled} onChange={e=>{setSkipObserved(e.target.checked);reset();}}/> 여러 방식으로 관찰된 선수 개념은 이번 계획에서 생략 (숙련 인증 아님)</label>
 <button disabled={busy||disabled} onClick={preview}>{busy?"계획 계산 중":"장기 계획 계산 / 갱신"}</button>
 {error&&<p role="alert">{error}</p>}
 {plan&&<><button disabled={busy||disabled||!!savedId} onClick={save}>현재 기록으로 장기 목표 저장</button>{savedId&&<p role="status">장기 계획 저장 완료. 아래 저장된 계획 조회에서 확인하세요.</p>}<h4>{plan.targetTitle} · {plan.days}일 / 하루 {plan.dailyMinutes}분</h4><p>단원 배치 {plan.scheduledNodes}/{plan.totalNodes} · 기존 복습 기록 {plan.scheduledReviewRecords}건 배치 · 기간 내 미배치 복습 {plan.remainingReviewRecords}건</p><p className="notice">{plan.notice}</p>
 {(plan.deferredNodes||[]).length>0&&<details><summary>선택에 따른 생략 단원 {plan.deferredNodes.length}개</summary>{plan.deferredNodes.map(n=><p key={n.id}>{n.title} · {n.status}</p>)}</details>}
 {plan.remainingNodes.length>0&&<details><summary>기간 내 미배치 단원 {plan.remainingNodes.length}개</summary>{plan.remainingNodes.map(n=><p key={n.id}>{n.title} · {n.status}</p>)}</details>}
 {onTodayTarget&&plan.calendar[0]?.nodeId&&<button disabled={busy||disabled} onClick={()=>onTodayTarget(plan.calendar[0].nodeId!)}>첫 단원을 오늘의 목표로 선택</button>}
 <p>별도 독립 응용 점검: <a href="#/blank-exam">백지 코딩 시험</a> · <a href="#/spring-project/seat-cancellation/MYSQL">Spring·MySQL 좌석 취소 독립 시험</a> · <a href="#/spring-project/bundle-reservation/MYSQL">두 상품 묶음 예약 독립 시험</a>. 시험 소요 시간은 일정 예산에 포함되지 않으므로 별도 시간을 확보하세요.</p><div className="daily-steps">{plan.calendar.map((d,i)=><details className="card" key={d.date} open={i===0?true:undefined}><summary>{i+1}일차 · {d.date} · {d.plannedMinutes}분</summary>{d.activities.map((a,j)=><article key={j}><h4>{kinds[a.kind]||a.kind} · {a.minutes}분</h4><p>{a.title}</p><p>{a.reason}</p>{a.href&&<a href={a.href}>학습 열기 →</a>}</article>)}</details>)}</div></>}
 </section>;
}
