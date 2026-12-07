import React,{useState} from "react";
import {api} from "./api";
type History={passed:number;total:number;assistance:string;createdAt:string};
type Followup={id:string;baselineId:string;delayDays:number;dueAt:string|null;state:string;baseline:History|null;firstAttempt:History|null;question:{title:string;description:string;sampleInput:string;sampleOutput:string;total:number}|null};
const states:Record<string,string>={BASELINE_REQUIRED:"기초 시험 먼저 제출",WAITING:"기한 대기",AVAILABLE:"응시 가능",SUBMITTED:"첫 결과 저장됨"};
export function DelayedExam({enabled}:{enabled:boolean}){
 const [rows,setRows]=useState<Followup[]|null>(null),[chosen,setChosen]=useState(""),[code,setCode]=useState(""),[assistance,setAssistance]=useState("UNKNOWN"),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const selected=rows?.find(r=>r.id===chosen&&r.question);
 async function refresh(){setRows(await api<Followup[]>("/blank-exam/followups"));}
 async function act(fn:()=>Promise<void>){if(busy)return;setBusy(true);setError("");try{await fn();}catch(e){setError(e instanceof Error?e.message:"후속 시험 요청 실패");}finally{setBusy(false);}}
 return <section className="card"><h2>7일·30일 지연 응용 시험</h2><p>기초 시험 현행 버전의 첫 제출부터 7일 또는 30일 이후 별도 문제를 공개합니다. 각 후속 시험의 첫 저장 결과만 남깁니다. 문항 난이도는 동등화되지 않았으며 외부 도움 여부를 인증하지 않습니다.</p><button disabled={busy} onClick={()=>act(refresh)}>후속 시험 일정 조회</button>{error&&<p role="alert">{error}</p>}
 {rows?.map(r=><article key={r.id}><p>{r.baselineId} · {r.delayDays}일 · {states[r.state]} {r.dueAt&&"· "+r.dueAt.slice(0,16).replace("T"," ")}</p>{r.baseline&&<p>기초 첫 제출 {r.baseline.passed}/{r.baseline.total} · {r.baseline.assistance}</p>}{r.firstAttempt&&<p>후속 첫 제출 {r.firstAttempt.passed}/{r.firstAttempt.total} · {r.firstAttempt.assistance} · {r.firstAttempt.createdAt.slice(0,10)}</p>}{r.question&&<button disabled={busy} onClick={()=>{setChosen(r.id);setCode("");setAssistance("UNKNOWN");}}>후속 시험 열기 · {r.question.title}</button>}</article>)}
 {selected?.question&&<div><h3>{selected.question.title}</h3><p>{selected.question.description}</p><pre>{selected.question.sampleInput}</pre><pre>{selected.question.sampleOutput}</pre><label>후속 시험 백지 코드<textarea rows={14} maxLength={5000} value={code} disabled={busy} onChange={e=>setCode(e.target.value)}/></label><label>후속 시험 AI 도움 자기 기록<select disabled={busy} value={assistance} onChange={e=>setAssistance(e.target.value)}><option value="UNKNOWN">미기록</option><option value="NO_AI_REPORTED">무도움 자기 기록</option><option value="AI_REPORTED">도움 자기 기록</option></select></label><button disabled={busy||!enabled||!code.trim()} onClick={()=>act(async()=>{await api("/blank-exam/"+selected.id+"/followup-submit","POST",{code,assistance});setChosen("");setCode("");await refresh();})}>후속 시험 첫 제출 저장</button></div>}
 </section>;
}
