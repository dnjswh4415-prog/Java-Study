import React,{useState} from "react";
import {api} from "./api";
type Summary={id:string;goalId:string;version:number;targetId:string;createdAt:string};
type Saved={id:string;goalId:string;version:number;latest:boolean;skipObserved:boolean;plan:{targetTitle:string;asOf:string;days:number;dailyMinutes:number;calendar:{date:string;nodeId:string|null;activities:{kind:string;title:string;href:string|null;minutes:number}[]}[]};markedDays:string[];elapsedDays:number;unmarkedPastDays:number;notice:string};
export function CurriculumHistory({today,disabled}:{today:string;disabled:boolean}){
 const [list,setList]=useState<Summary[]>([]),[saved,setSaved]=useState<Saved|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const [days,setDays]=useState(14),[minutes,setMinutes]=useState(60);
 async function run(fn:()=>Promise<void>){if(busy||disabled)return;setBusy(true);setError("");try{await fn();}catch(e){setError(e instanceof Error?e.message:"기록 처리 실패");}finally{setBusy(false);}}
 async function refresh(){setList(await api<Summary[]>("/curriculum-history"));}
 function show(v:Saved){setSaved(v);setDays(v.plan.days);setMinutes(v.plan.dailyMinutes);}
 return <section className="card"><h3>저장된 장기 목표와 진행 기록</h3><p>최신 30개 계획 버전을 조회합니다. 이전 버전은 보존되며 수정할 수 없습니다.</p>
 <button disabled={busy||disabled} onClick={()=>run(refresh)}>저장된 계획 조회</button>{error&&<p role="alert">{error}</p>}
 {list.length>0&&<label>계획 버전 선택 <select value={saved?.id||""} disabled={busy||disabled} onChange={e=>{const id=e.target.value;if(id)run(async()=>show(await api<Saved>("/curriculum-history/"+id)));else setSaved(null);}}><option value="">선택하세요</option>{list.map(v=><option key={v.id} value={v.id}>{v.targetId} · v{v.version} · {v.createdAt.slice(0,16)}</option>)}</select></label>}
 {saved&&<><h4>{saved.plan.targetTitle} · v{saved.version} {saved.latest?"(최신)":"(이전)"}</h4><p>활동 표시 {saved.markedDays.length}/{saved.plan.days}일 · 지난 날짜 미표시 {saved.unmarkedPastDays}/{saved.elapsedDays}일</p><p className="muted">{saved.notice}</p>
 {saved.latest&&<><label>재계획 기간 <select value={days} disabled={busy||disabled} onChange={e=>setDays(Number(e.target.value))}>{[7,14,28].map(d=><option key={d} value={d}>{d}일</option>)}</select></label><label>재계획 하루 시간 <select value={minutes} disabled={busy||disabled} onChange={e=>setMinutes(Number(e.target.value))}>{[30,45,60,75,90,105,120].map(n=><option key={n} value={n}>{n}분</option>)}</select></label><button disabled={busy||disabled} onClick={()=>run(async()=>{show(await api<Saved>("/curriculum-history/"+saved.id+"/replan","POST",{days,minutes,skipObserved:saved.skipObserved}));await refresh();})}>현재 기록으로 새 버전 저장</button></>}
 {saved.plan.calendar.map(d=><details key={d.date}><summary>{d.date} · {saved.markedDays.includes(d.date)?"활동 표시":"미표시"}</summary>{d.activities.map((a,i)=><p key={i}>{a.title} · {a.minutes}분 {a.href&&<a href={a.href}>열기</a>}</p>)}<label><input type="checkbox" checked={saved.markedDays.includes(d.date)} disabled={busy||disabled||!saved.latest||d.date>today} onChange={e=>{const done=e.target.checked;run(async()=>show(await api<Saved>("/curriculum-history/"+saved.id+"/days/"+d.date,"PUT",{done})));}}/> 이 날짜의 계획 활동을 수행했다고 직접 표시</label></details>)}</>}
 </section>;
}
