import {useEffect,useRef,useState} from "react";
import {api,type Task} from "./api";

import {LearnerHeap,type Frame,type Heap} from "./LearnerHeap";
type Trace={status:"END"|"LIMIT"|"STOP"|"UNAVAILABLE";steps:Frame[][];heaps?:Heap[]};
type Props={task:Task;code:string;enabled:boolean;busy:boolean;setBusy:(flag:boolean)=>void};

export function LearnerTrace({task,code,enabled,busy,setBusy}:Props){
 const [sample,setSample]=useState(1),[index,setIndex]=useState(0);
 const [trace,setTrace]=useState<Trace|null>(null),[error,setError]=useState("");
 const active=useRef<HTMLDivElement>(null),source=useRef<HTMLDivElement>(null);
 const stack=trace?.steps[index],next=trace?.steps[index+1]?.[0];
 useEffect(()=>{setTrace(null);setIndex(0);setError("");},[code,sample,task.id]);
 useEffect(()=>{
  if(active.current&&source.current)source.current.scrollTop=active.current.offsetTop-source.current.clientHeight/2;
 },[stack]);
 async function run(){
  if(!enabled||busy||!code.trim())return;
  setBusy(true);setTrace(null);setIndex(0);setError("");
  try{
   const result=await api<Trace>("/tasks/"+task.id+"/trace","POST",{code,sample});
   if(!result.steps?.length)throw Error("관찰 기록이 없습니다. 예제 실행에서 컴파일 오류를 확인하고 Main의 실행문을 여러 줄에 나눠 보세요.");
   setTrace(result);
  }catch(e){setError(e instanceof Error?e.message:"격리 추적 실패");}
  finally{setBusy(false);}
 }
 return <details className="execution-trace">
  <summary>내 코드의 변수와 호출 스택 추적</summary>
  <p>선택한 공개 입력으로 격리 JVM을 한 번 실행합니다. main과 호출한 메서드의 실행문을 한 줄씩 나눠 작성하세요. 점수와 제출 기록에는 반영되지 않습니다.</p>
  <div className="trace-controls">
   <label>추적할 공개 입력 <select value={sample} disabled={busy} onChange={e=>setSample(Number(e.target.value))}>
    {task.samples.map((_,i)=><option key={i} value={i+1}>예제 {i+1}</option>)}
   </select></label>
   <button disabled={busy||!enabled||!code.trim()} onClick={run}>격리 추적 실행</button>
  </div>
  <pre>{task.samples[sample-1].input||"입력 없음"}</pre>
  <p className="muted">Docker 채점 설정과 java-study-judge:trace-1 이미지가 필요합니다. 처음 32단계 또는 기록 크기 제한까지 관찰합니다.</p>
  {error&&<p role="alert">{error}</p>}
  {trace&&stack&&<>
   <h3>Java 21 · 실제 JDI 중단점 기록</h3>
   <div className="trace-controls">
    <button disabled={index===0} onClick={()=>setIndex(index-1)}>이전 중단점</button>
    <span aria-live="polite">{index+1}/{trace.steps.length} · {stack[0].line}줄 실행 직전</span>
    <button disabled={!next} onClick={()=>setIndex(index+1)}>다음 중단점</button>
    <button onClick={()=>setIndex(0)}>처음으로</button>
   </div>
   <div className="trace-source" tabIndex={0} ref={source} aria-label="내 코드 실행 위치">
    {code.split(/\r\n?|\n/).map((line,i)=>{
     const now=stack[0].line===i+1,waiting=stack.slice(1).some(f=>f.line===i+1);
     return <div key={i} className={"trace-line "+(now?"trace-active":waiting?"trace-waiting":"")}
        aria-current={now?"step":undefined} ref={now?active:undefined}>
       <span className="trace-line-no">{now?"▶":waiting?"↳":""}{i+1}</span><code>{line}</code>
       {(now||waiting)&&<span className="trace-marker">{now?"현재":"대기"}</span>}
     </div>;
    })}
   </div>
   <ol className="trace-stack">{stack.map((frame,i)=><li key={i} className={i?"trace-frame-wait":"trace-frame-current"}>
    <strong>{i?"호출 대기":"현재 메서드"} · {frame.method} · {frame.line}줄</strong>
    <code>{frame.locals||"표시할 변수 없음"}</code>
   </li>)}</ol>
   <LearnerHeap stack={stack} previousStack={trace.steps[index-1]}
    heap={trace.heaps?.[index]} previous={trace.heaps?.[index-1]}/>
   {next?<p>다음에 관찰된 위치는 {next.method}의 {next.line}줄입니다. 현재 줄 실행 뒤 어떤 값이 달라질까요?</p>:
    <p role="status">{trace.status==="LIMIT"?"기록 한도에 도달해 실행을 중단했습니다.":trace.status==="STOP"?"실행이 중단됐습니다. 예제 실행에서 오류를 확인하세요.":"프로세스가 정상 종료됐습니다. 정답 여부는 예제 실행으로 확인하세요."}</p>}
   <p className="muted">Main으로 시작하는 클래스의 관찰 가능한 줄만 표시합니다. 프레임은 최대 5개, 지역변수는 각 6개입니다. O 번호는 이번 실행의 객체 식별자입니다. Main.java에 선언된 객체 최대 3개와 각 인스턴스 필드 최대 4개를 표시합니다. 실제 주소와 문자열 내용은 표시하지 않습니다. 여러 스레드의 중단점은 섞일 수 있습니다.</p>
  </>}
 </details>;
}
