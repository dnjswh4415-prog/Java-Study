import React,{useEffect,useState} from "react";
import {api} from "./api";
type Step={id:string;kind:string;title:string;href:string;minutes:number;reason:string};
type Daily={day:string;plan:{day:string;targetTitle:string;steps:Step[]}|null;marks:string[]};
export function nextDailyStep(steps:Step[],marks:string[]){return steps.find(s=>!marks.includes(s.id));}
export function DailyCompanion({route}:{route:string}){
 const [data,setData]=useState<Daily|null>(null),[open,setOpen]=useState(false),[busy,setBusy]=useState(false),[error,setError]=useState("");
 async function refresh(){const v=await api<Daily>("/daily-learning");if(!v||typeof v.day!=="string"||!Array.isArray(v.marks)||v.plan&&(!Array.isArray(v.plan.steps)||v.plan.day!==v.day))throw Error("오늘 계획 응답 오류");setData(v);}
 async function act(fn:()=>Promise<void>){if(busy)return;setBusy(true);setError("");try{await fn();}catch(e){setData(null);setError(e instanceof Error?e.message:"오늘 계획 확인 실패");}finally{setBusy(false);}}
 useEffect(()=>{if(route==="home"){setOpen(false);setData(null);setError("");}},[route]);
 if(route==="home")return null;
 const next=data?.plan?nextDailyStep(data.plan.steps,data.marks):undefined;
 const current=data?.plan?.steps.find(s=>!data.marks.includes(s.id)&&s.href==="#/"+route);
 return <section className="card" aria-label="오늘의 학습 안내">
 <button disabled={busy} onClick={()=>{setOpen(true);act(refresh);}}>오늘의 학습 이어가기</button> <a href="#/home">오늘 계획으로 돌아가기</a>
 {open&&<><button disabled={busy} onClick={()=>setOpen(false)}>학습 안내 접기</button>{error&&<p role="alert">{error} · 다시 조회하세요.</p>}
 {data&&!data.plan&&<p>오늘 저장한 계획이 없습니다. <a href="#/home">계획 만들기</a></p>}
 {data?.plan&&<><p>{data.plan.targetTitle} · 활동 표시 {data.marks.length}/{data.plan.steps.length} · {data.day}</p>
 {current&&<><p>현재 계획 단계: {current.kind} · {current.title}</p><button disabled={busy} onClick={()=>act(async()=>{await api("/daily-learning/steps/"+current.id,"PUT",{done:true,day:data.day});await refresh();})}>현재 계획 활동 완료 표시</button></>}
 {next?<p>다음 미표시 단계: <a href={next.href}>{next.kind} · {next.title} ({next.minutes}분)</a></p>:<p>오늘 계획의 모든 활동을 표시했습니다. 숙련 인증은 아닙니다. <a href="#/home">결과 확인</a></p>}
 <p className="muted">직접 수행한 활동만 표시하세요. 코드 통과나 학습 완료를 자동 추정하지 않습니다.</p></>}
 </>}
 </section>;
}
