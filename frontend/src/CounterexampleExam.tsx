import {CounterexampleTimeline} from "./CounterexampleTimeline";
import React,{useState} from "react";
import {api} from "./api";
type Task={id:string;title:string;requirements:string;candidate:string};
type Catalog={enabled:boolean;tasks:Task[]};
type Result={status:string;predictionCorrect:boolean|null;counterexampleFound:boolean|null;referenceOutput:string|null;candidateOutput:string|null;notice:string};
export function CounterexampleExam(){
 const [catalog,setCatalog]=useState<Catalog|null>(null),[id,setId]=useState(""),[input,setInput]=useState(""),[expected,setExpected]=useState(""),[result,setResult]=useState<Result|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const task=catalog?.tasks.find(t=>t.id===id);
 async function load(){if(busy)return;setBusy(true);setError("");try{const c=await api<Catalog>("/counterexample-exam");setCatalog(c);setId(c.tasks[0]?.id||"");setInput("");setExpected("");setResult(null);}catch{setError("결함 탐색 시험 조회 실패");}finally{setBusy(false);}}
 async function run(){if(!catalog?.enabled||!task||busy||!input.trim()||!expected.trim())return;setBusy(true);setResult(null);setError("");try{setResult(await api<Result>("/counterexample-exam/"+task.id,"POST",{input,expectedOutput:expected}));}catch{setError("입력 범위 또는 격리 실행 환경을 확인하세요.");}finally{setBusy(false);}}
 return <section className="card"><h2>코드 결함 탐색 · 반례 설계 시험</h2><p>의도적으로 결함을 넣은 코드입니다. AI가 실제 생성한 코드는 아닙니다. 요구사항을 읽고 직접 반례 입력과 올바른 출력 예측을 작성하세요. 두 프로그램을 실제 격리 실행하여 비교합니다. AI 호출과 시험 기록 저장은 하지 않습니다.</p>
 {!catalog&&<button disabled={busy} onClick={load}>결함 탐색 문제 열기</button>}
 {catalog&&<><p>격리 실행 {catalog.enabled?"설정 ON":"설정 OFF"}</p><label>결함 탐색 문제 <select aria-label="결함 탐색 문제" disabled={busy} value={id} onChange={e=>{setId(e.target.value);setInput("");setExpected("");setResult(null);setError("");}}>{catalog.tasks.map(t=><option key={t.id} value={t.id}>{t.title}</option>)}</select></label></>}
 {task&&<><h3>요구사항</h3><p>{task.requirements}</p><h3>검토할 코드</h3><pre style={{whiteSpace:"pre-wrap",overflowWrap:"anywhere"}}>{task.candidate}</pre>
 <p>입력 ID는 영문·숫자·밑줄·하이픈 1~40자, 전체 입력/예측 출력 각각 최대 UTF-8 3000바이트입니다.</p>
 <label>직접 설계한 반례 입력<textarea aria-label="반례 입력" rows={6} maxLength={3000} value={input} disabled={busy} onChange={e=>{setInput(e.target.value);setResult(null);}}/></label>
 <label>요구사항 기준 예상 출력<textarea aria-label="반례 예상 출력" rows={6} maxLength={3000} value={expected} disabled={busy} onChange={e=>{setExpected(e.target.value);setResult(null);}}/></label>
 <button disabled={busy||!catalog?.enabled||!input.trim()||!expected.trim()} onClick={run}>반례 실제 실행</button></>}
 {error&&<p role="alert">{error}</p>}
 {result&&<div aria-live="polite"><h3>{result.status==="PASS"?"반례 검증 성공":result.status==="UNSCORED"?"미채점":"다시 검토"}</h3>{result.predictionCorrect!==null&&<><p>정상 출력 예측: {result.predictionCorrect?"일치":"불일치"}</p><p>결함 반례: {result.counterexampleFound?"발견":"차이 없음"}</p>{result.status!=="UNSCORED"&&<CounterexampleTimeline id={id} input={input} expected={expected}
   reference={result.referenceOutput} candidate={result.candidateOutput}
   predictionCorrect={result.predictionCorrect} counterexampleFound={result.counterexampleFound}/>}
 <h4>참고 프로그램 실제 출력</h4><pre>{result.referenceOutput}</pre><h4>결함 프로그램 실제 출력</h4><pre>{result.candidateOutput}</pre></>}<p>{result.notice}</p></div>}
 </section>;
}
