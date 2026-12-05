import React,{useEffect,useState} from "react";
import {api} from "./api";
type Task={id:string;title:string;nodeId:string;description:string;sampleInput:string;sampleOutput:string;total:number};
type Catalog={enabled:boolean;tasks:Task[]};
type Result={id:string;passed:number;total:number;feedback:string};
type History={id:string;taskId:string;revision:string;passed:number;total:number;createdAt:string};
export function BlankExam(){
 const [catalog,setCatalog]=useState<Catalog|null>(null),[history,setHistory]=useState<History[]>([]),[taskId,setTaskId]=useState(""),[code,setCode]=useState(""),[busy,setBusy]=useState(false),[result,setResult]=useState<Result|null>(null),[error,setError]=useState("");
 useEffect(()=>{api<Catalog>("/blank-exam").then(x=>{setCatalog(x);setTaskId(x.tasks[0]?.id||"");}).catch(()=>setError("시험 조회 실패"));api<History[]>("/blank-exam/history").then(setHistory).catch(()=>{});},[]);
 const task=catalog?.tasks.find(t=>t.id===taskId);
 async function submit(){if(!task||!catalog?.enabled||busy||!code.trim())return;setBusy(true);setError("");setResult(null);try{setResult(await api<Result>("/blank-exam/"+task.id+"/submit","POST",{code}));setHistory(await api<History[]>("/blank-exam/history"));}catch(e){setError(e instanceof Error?e.message:"채점 실패");}finally{setBusy(false);}}
 return <div className="spring-course"><h1>Java 백지 코딩 시험</h1><p>기존 초안·템플릿·힌트 없이 Main 클래스 전체를 작성하세요. 실제 격리 실행의 입출력 결과를 검증합니다. 구현 방식 전체의 정확성이나 무도움 작성 여부를 인증하지는 않습니다.</p>{error&&<p role="alert">{error}</p>}{catalog&&<><p>격리 채점 {catalog.enabled?"설정 ON":"설정 OFF"}</p><label>시험 문제 <select value={taskId} disabled={busy} onChange={e=>{setTaskId(e.target.value);setCode("");setResult(null);}}>{catalog.tasks.map(t=><option key={t.id} value={t.id}>{t.title}</option>)}</select></label>{task&&<section className="card"><h2>{task.title}</h2><p>{task.description}</p><h3>입력 예시</h3><pre>{task.sampleInput}</pre><h3>출력 예시</h3><pre>{task.sampleOutput}</pre><label htmlFor="blank-code">백지 코드</label><textarea id="blank-code" rows={18} maxLength={5000} value={code} disabled={busy} onChange={e=>{setCode(e.target.value);setResult(null);}} style={{width:"100%",boxSizing:"border-box",fontFamily:"monospace"}}/><button disabled={busy||!catalog.enabled||!code.trim()} onClick={submit}>전체 시험 제출</button>{result&&<><p role="status">{result.passed}/{result.total} 통과 · {result.feedback}</p><a href={"#/adaptive-path/"+task.nodeId}>선수 개념 확인</a></>}</section>}<h2>독립 시험 기록</h2>{history.map(h=><p key={h.id}>{h.taskId} · {h.passed}/{h.total} · {h.createdAt.slice(0,16)}</p>)}</>}</div>;
}
