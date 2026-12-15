import React,{useEffect,useRef,useState} from "react";
import {api} from "./api";
type Target={id:string;title:string};
type Observation={nodeId:string;kind:string;seconds:number;days:number};
export function activityKind(view:string){
 if(["books","grounded"].includes(view))return "CONCEPT";
 if(["practice","spring-project","blank-exam","mysql-lab","performance","spring","mysql"].includes(view))return "PRACTICE";
 if(["retention","reviews-all","review","interview"].includes(view))return "REVIEW";
 return "IDLE";
}
export function StudyActivity({view}:{view:string}){
 const [targets,setTargets]=useState<Target[]>([]),[target,setTarget]=useState(""),[session,setSession]=useState<string|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState(""),[report,setReport]=useState<Observation[]|null>(null);
 const route=useRef(view);route.current=view;
 useEffect(()=>{
  if(!session)return;
  let last=Date.now(),interrupted=true,pending=false,closed=false;
  const interact=()=>{last=Date.now();};
  const interrupt=()=>{interrupted=true;last=0;};
  const pulse=async()=>{
   if(closed||pending)return;
   const kind=activityKind(route.current);
   const active=!interrupted&&document.visibilityState==="visible"&&document.hasFocus()&&Date.now()-last<=60_000&&kind!=="IDLE";
   interrupted=false;pending=true;
   try{await api("/study-activity/"+session,"PUT",{kind,active});}
   catch{if(!closed){setError("활동 측정 연결이 끊겼습니다. 다시 시작하세요.");setSession(null);}}
   finally{pending=false;}
  };
  for(const event of ["pointerdown","keydown","wheel","touchstart"])window.addEventListener(event,interact,{passive:true});
  window.addEventListener("blur",interrupt);window.addEventListener("hashchange",interrupt);document.addEventListener("visibilitychange",interrupt);
  const timer=window.setInterval(pulse,15_000);
  return()=>{closed=true;window.clearInterval(timer);for(const event of ["pointerdown","keydown","wheel","touchstart"])window.removeEventListener(event,interact);window.removeEventListener("blur",interrupt);window.removeEventListener("hashchange",interrupt);document.removeEventListener("visibilitychange",interrupt);};
 },[session]);
 async function action(fn:()=>Promise<void>){if(busy)return;setBusy(true);setError("");try{await fn();}catch(e){setError(e instanceof Error?e.message:"측정 요청 실패");}finally{setBusy(false);}}
 return <section className="timer-options"><details open={session?true:undefined}><summary>학습 화면 활동 시간 측정 {session?"· 측정 중":"· 꺼짐"}</summary><p>선택한 학습 목표에 귀속되는 추정 시간입니다. 활성 탭에서 최근 60초 내 입력·스크롤 활동이 있는 구간만 15초마다 확인합니다. 키 입력 내용이나 방문 URL은 기록하지 않습니다. 실제 집중이나 다른 앱에서 학습한 시간은 알 수 없습니다.</p>
 {!session&&<><button disabled={busy} onClick={()=>action(async()=>setTargets((await api<{targets:Target[]}>("/adaptive-path")).targets))}>측정 목표 불러오기</button>{targets.length>0&&<label>시간 측정 목표 <select disabled={busy} value={target} onChange={e=>setTarget(e.target.value)}><option value="">선택</option>{targets.map(t=><option key={t.id} value={t.id}>{t.title}</option>)}</select></label>}<button disabled={busy||!target} onClick={()=>action(async()=>{const s=await api<{id:string}>("/study-activity","POST",{nodeId:target});setSession(s.id);})}>동의하고 활동 시간 측정 시작</button></>}
 {session&&<button disabled={busy} onClick={()=>{const id=session;setSession(null);action(async()=>{await api("/study-activity/"+id,"DELETE");});}}>활동 시간 측정 종료</button>}
 <button disabled={busy} onClick={()=>action(async()=>setReport(await api<Observation[]>("/study-activity")))}>최근 28일 관찰 시간 조회</button>
 {error&&<p role="alert">{error}</p>}{report&&<div>{report.length?report.map(r=><p key={r.nodeId+r.kind}>{targets.find(t=>t.id===r.nodeId)?.title||r.nodeId} · {r.kind} · {Math.floor(r.seconds/60)}분 {r.seconds%60}초 · 관찰일 {r.days}일</p>):<p>아직 관찰 기록 없음</p>}</div>}
 </details></section>;
}
