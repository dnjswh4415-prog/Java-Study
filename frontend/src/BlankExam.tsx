import {ExamPractice} from "./ExamPractice";
import React,{useEffect,useState} from "react";
import {api} from "./api";
import {DelayedExam} from "./DelayedExam";
import {CounterexampleExam} from "./CounterexampleExam";
type Task={id:string;title:string;nodeId:string;description:string;sampleInput:string;sampleOutput:string;total:number};
type Catalog={enabled:boolean;tasks:Task[]};
type Result={id:string;passed:number;total:number;feedback:string};
type History={id:string;taskId:string;revision:string;passed:number;total:number;createdAt:string;assistance?:string;reportedMinutes?:number|null};
export function BlankExam(){
 const [catalog,setCatalog]=useState<Catalog|null>(null),[history,setHistory]=useState<History[]>([]),[taskId,setTaskId]=useState(""),[code,setCode]=useState(""),[busy,setBusy]=useState(false),[result,setResult]=useState<Result|null>(null),[error,setError]=useState("");
 useEffect(()=>{api<Catalog>("/blank-exam").then(x=>{setCatalog(x);setTaskId(x.tasks[0]?.id||"");}).catch(()=>setError("시험 조회 실패"));api<History[]>("/blank-exam/history").then(setHistory).catch(()=>{});},[]);
 const [assistance,setAssistance]=useState("UNKNOWN"),[reportedMinutes,setReportedMinutes]=useState("");
 const task=catalog?.tasks.find(t=>t.id===taskId);
 async function submit(){if(!task||!catalog?.enabled||busy||!code.trim()||(reportedMinutes!==""&&(!Number.isInteger(Number(reportedMinutes))||Number(reportedMinutes)<1||Number(reportedMinutes)>600)))return;setBusy(true);setError("");setResult(null);try{setResult(await api<Result>("/blank-exam/"+task.id+"/submit","POST",{code,assistance,reportedMinutes:reportedMinutes===""?null:Number(reportedMinutes)}));setHistory(await api<History[]>("/blank-exam/history"));}catch(e){setError(e instanceof Error?e.message:"채점 실패");}finally{setBusy(false);}}
 return <div className="spring-course"><h1>Java 백지 코딩 시험</h1><p>기존 초안·템플릿·힌트 없이 Main 클래스 전체를 작성하세요. 실제 격리 실행의 입출력 결과를 검증합니다. 구현 방식 전체의 정확성이나 무도움 작성 여부를 인증하지는 않습니다.</p>{error&&<p role="alert">{error}</p>}{catalog&&<><p>격리 채점 {catalog.enabled?"설정 ON":"설정 OFF"}</p><label>시험 문제 <select value={taskId} disabled={busy} onChange={e=>{setTaskId(e.target.value);setCode("");setResult(null);setAssistance("UNKNOWN");setReportedMinutes("");}}>{catalog.tasks.map(t=><option key={t.id} value={t.id}>{t.title}</option>)}</select></label>{task&&<section className="card"><h2>{task.title}</h2><p>{task.description}</p><h3>입력 예시</h3><pre>{task.sampleInput}</pre><h3>출력 예시</h3><pre>{task.sampleOutput}</pre><label htmlFor="blank-code">백지 코드</label><textarea id="blank-code" rows={18} maxLength={5000} value={code} disabled={busy} onChange={e=>{setCode(e.target.value);setResult(null);}} style={{width:"100%",boxSizing:"border-box",fontFamily:"monospace"}}/><ExamPractice key={task.id} taskId={task.id} code={code} busy={busy} enabled={catalog.enabled} setBusy={setBusy}/><label>AI 도움 여부 (자기 기록)<select value={assistance} disabled={busy} onChange={e=>setAssistance(e.target.value)}><option value="UNKNOWN">기록하지 않음</option><option value="NO_AI_REPORTED">AI 도움 없이 작성했다고 기록</option><option value="AI_REPORTED">AI 도움을 받았다고 기록</option></select></label><label>직접 기록한 소요 시간 (분, 선택)<input type="number" min={1} max={600} step={1} value={reportedMinutes} disabled={busy} onChange={e=>setReportedMinutes(e.target.value)}/></label><p>자기 보고이며 실제 무도움 작성이나 집중 시간을 인증하지 않습니다.</p><button disabled={busy||!catalog.enabled||!code.trim()||(reportedMinutes!==""&&(!Number.isInteger(Number(reportedMinutes))||Number(reportedMinutes)<1||Number(reportedMinutes)>600))} onClick={submit}>전체 시험 제출</button>{result&&<><p role="status">{result.passed}/{result.total} 통과 · {result.passed<result.total?"첫 실패에서 중단했습니다. 이후 입력은 검사하지 않았습니다. ":""} {result.feedback}</p>{task.id==="api-rate-limit"&&<details>
 <summary>제출 후 설계 점검 · 서버가 두 대라면?</summary>
 <p>한도가 1건일 때 같은 고객이 같은 초에 서로 다른 서버로 요청을 보냅니다. 각 서버가 독립적으로 승인 기록을 보관하면 두 요청의 결과는 어떻게 될까요?</p>
 <details><summary>내 설명과 비교하기</summary>
 <p>두 서버 모두 기록이 비어 있다고 보고 승인할 수 있습니다. 한 서버 안에서는 고객별로 승인 시각을 순서대로 보관하면 오래된 기록부터 제거할 수 있습니다. 여러 서버라면 같은 고객의 기록을 공유하고 만료 처리, 한도 검사, 승인 기록을 한 번에 처리해야 합니다. 공유만 하면 두 요청이 동시에 남은 한도를 읽을 수 있습니다.</p>
 <p>이 시험은 순차 요청만 검사합니다. 실제 서버 두 대의 동시 요청은 검증하지 않습니다.</p>
 </details>
</details>}<a href={"#/adaptive-path/"+task.nodeId}>선수 개념 확인</a></>}</section>}<DelayedExam enabled={catalog.enabled}/><CounterexampleExam/><h2>독립 시험 기록</h2>{history.map(h=><p key={h.id}>{h.taskId} · {h.passed}/{h.total} · {h.createdAt.slice(0,16)} · {h.assistance==="NO_AI_REPORTED"?"무도움 자기 기록":h.assistance==="AI_REPORTED"?"AI 도움 자기 기록":"도움 미기록"} · {h.reportedMinutes??"미기록"}분</p>)}</>}</div>;
}
