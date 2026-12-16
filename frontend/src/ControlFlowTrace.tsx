import {TraceControls} from "./TraceControls";
import {useTraceState} from "./TraceSession";
import React,{useEffect,useRef,useState} from "react";
import evidence from "./flowTrace.json";
type Mode=keyof typeof evidence.scenarios;
const modes:Record<Mode,{title:string;why:string}>={
 loop:{title:"반복문 · 배열과 continue",why:"배열을 순회하며 조건에 맞는 데이터만 수정하고 합산하는 흐름은 검색·필터·금액 계산의 기본입니다."},
 recursion:{title:"재귀 · 호출과 반환",why:"작은 하위 문제를 호출하고 반환값을 조합하는 방식은 트리 탐색과 계층 데이터 처리에 활용됩니다."},
 exception:{title:"예외 · try/catch/finally",why:"실패한 호출의 정상 반환 경로를 중단하고 처리 가능한 경계에서 복구하는 과정은 서비스 오류 처리의 기본입니다."}
};
export function parseFlow(mode:Mode){
 const rows=evidence.scenarios[mode];
 return {output:rows.filter(r=>r.startsWith("OUT\t")).map(r=>r.slice(4)),steps:rows.filter(r=>!r.startsWith("OUT\t")).map(r=>{
  const [mark,line,stack,detail]=r.split("\t");
  return {mark,line:Number(line),detail,frames:stack.split("|").map(f=>{const i=f.indexOf("@"),j=f.indexOf(":",i);return {name:f.slice(0,i),line:Number(f.slice(i+1,j)),vars:Object.fromEntries(f.slice(j+1).split(",").filter(Boolean).map(v=>{const k=v.indexOf("=");return [v.slice(0,k),v.slice(k+1)];})) as Record<string,string>};})};
 })};
}
type Step=ReturnType<typeof parseFlow>["steps"][number];
function explain(s:Step){
 const v=s.frames[0].vars;
 switch(s.mark){
 case "arrayCreate":return "배열을 만들기 직전입니다. 아직 values가 지역 변수로 관찰되지 않습니다.";
 case "sumInit":return "배열이 생성되었습니다. 합계 변수 sum을 0으로 초기화합니다.";
 case "loopHeader":return v.i===undefined?"for의 초기화부터 시작합니다. i는 아직 표시 범위에 없습니다.":"반복문의 갱신·조건 평가 위치입니다. 이 중단점의 i는 갱신 직전 관찰값이며 다음 반복에서 새 값을 확인합니다.";
 case "oddCheck":return "i="+v.i+"의 값을 읽고 홀수인지 검사합니다. 홀수면 continue로 이동하고 짝수면 수정 줄로 이동합니다.";
 case "skip":return "홀수이므로 continue가 실행됩니다. 이번 반복의 배열 수정과 합산을 건너뛰고 for 갱신으로 돌아갑니다.";
 case "doubleValue":return "짝수인 현재 배열 원소를 두 배로 바꿉니다. 아직 이 줄은 실행되기 전입니다.";
 case "add":return "앞선 줄에서 배열 값이 변경됐습니다. 수정된 값을 sum에 더합니다.";
 case "sumPrint":return "조건이 더 이상 참이 아니므로 반복을 끝냈습니다. i는 지역 범위를 벗어났고 sum을 출력합니다.";
 case "factorialCall":return "main이 factorial(3)을 호출합니다. 호출이 끝날 때까지 result의 대입은 완료되지 않습니다.";
 case "baseCheck":return "현재 프레임의 n="+v.n+"으로 종료 조건을 검사합니다. 호출마다 별도의 n이 존재합니다.";
 case "recursiveCall":return "factorial("+(Number(v.n)-1)+")을 다시 호출합니다. 현재 호출은 반환값을 기다립니다.";
 case "baseReturn":return "종료 조건을 만족했습니다. 1을 반환하면 바로 아래 호출자의 대입식이 이어집니다.";
 case "recursiveReturn":return "이전 호출에서 반환한 smaller="+v.smaller+"를 받아 n="+v.n+"과 곱한 결과 "+(Number(v.n)*Number(v.smaller))+"를 반환합니다.";
 case "factorialPrint":return "모든 재귀 호출이 반환되어 main의 result에 6이 저장됐습니다.";
 case "resultInit":return "복구 여부를 비교할 초기값 -1을 저장합니다.";
 case "tryCall":return "divide(0)을 호출합니다. 정상적으로 반환해야 result에 대입할 수 있습니다.";
 case "divide":return "정수 나눗셈을 실행하기 직전입니다. divisor=0이면 ArithmeticException이 발생합니다.";
 case "exceptionThrown":return "JDI가 실제 예외 발생을 관찰했습니다. 정상 반환은 이루어지지 않고 예외를 처리하는 main의 catch로 이동합니다. 파란 호출 대기 위치는 재실행되지 않습니다.";
 case "catchBody":return "divide의 프레임이 제거됐습니다. try 안의 대입과 이후 출력은 완료되지 않았고 result는 아직 -1입니다. catch에서 99로 바꿉니다.";
 case "finallyBody":return "catch가 끝나 finally가 실행됩니다. 현재 result는 99이며 이 줄에서 1을 더합니다.";
 case "exceptionPrint":return "finally가 끝나 result가 100이 됐습니다. main의 정상 실행이 이어집니다.";
 default:return "이 예제의 표시된 실행 위치입니다.";
 }
}
export function ControlFlowTrace(){
 const [mode,setMode]=useTraceState<Mode>("ControlFlow.mode", "loop"),[index,setIndex]=useTraceState("ControlFlow.index", 0),[playing,setPlaying]=useState(false),[delay,setDelay]=useTraceState("ControlFlow.delay", 1500),[prediction,setPrediction]=useTraceState("ControlFlow.prediction", ""),[checked,setChecked]=useTraceState("ControlFlow.checked", false);
 const data=parseFlow(mode),step=data.steps[index],previous=data.steps[index-1],next=data.steps[index+1],done=!step;
 const pane=useRef<HTMLDivElement>(null),current=useRef<HTMLDivElement>(null);
 useEffect(()=>{if(pane.current&&current.current)pane.current.scrollTop=Math.max(0,current.current.offsetTop-pane.current.clientHeight/2);},[index,mode]);
 useEffect(()=>{if(!playing||done)return;const t=window.setTimeout(()=>{setIndex(index+1);setPrediction("");setChecked(false);if(index+1===data.steps.length)setPlaying(false);},delay);return()=>window.clearTimeout(t);},[index,playing,done,delay,data.steps.length]);
 function go(n:number){setPlaying(false);setIndex(n);setPrediction("");setChecked(false);}
 const waiting=new Set(step?.frames.slice(1).map(f=>f.line)||[]),vars=step?.frames[0].vars||{},values=vars.values?.slice(1,-1).split(";")||[],oldValues=previous?.frames[0].vars.values?.slice(1,-1).split(";")||[];
 const predict=!!next&&["oddCheck","skip","recursiveCall","baseReturn","recursiveReturn","exceptionThrown","catchBody"].includes(step?.mark||"");
 const choices=predict?[...new Set([next.line,...(mode==="loop"?[17,19,21,22,24]:mode==="recursion"?[3,4,6,7,27]:[11,32,34,36,38])])].sort((a,b)=>a-b):[];
 const skipped=mode==="exception"&&index>=4?[11,32]:mode==="loop"&&step?.mark==="skip"?[21,22]:[];
 return <section className="card execution-trace frame-trace" aria-label="제어 흐름 실행 시각화"><p className="eyebrow">Java 21 · 실제 JDI 중단점 및 예외 기록</p><h2>반복문·재귀·예외의 실행 흐름</h2>
 <label>제어 흐름 예제 <select aria-label="제어 흐름 예제" value={mode} onChange={e=>{setMode(e.target.value as Mode);go(0);}}>{Object.entries(modes).map(([id,v])=><option key={id} value={id}>{v.title}</option>)}</select></label><p><strong>왜 배우나요?</strong> {modes[mode].why}</p>
 <p>초록: 실행 직전 · 파랑: 호출 대기 · 주황: 실제 예외 발생 · 회색 표시: 해당 경로에서 건너뛴 줄</p>
 <TraceControls><button disabled={index===0} onClick={()=>go(index-1)}>이전 제어 흐름</button><span aria-live="polite">{done?"제어 흐름 종료":`기록 ${index+1}/${data.steps.length} · ${step.line}줄`}</span><button disabled={done} onClick={()=>go(index+1)}>다음 제어 흐름</button><button onClick={()=>go(0)}>제어 흐름 초기화</button><button disabled={done} onClick={()=>setPlaying(v=>!v)}>{playing?"제어 흐름 일시 정지":"제어 흐름 자동 재생"}</button><label>속도 <select aria-label="제어 흐름 재생 속도" value={delay} onChange={e=>setDelay(Number(e.target.value))}><option value={2500}>느리게</option><option value={1500}>보통</option><option value={800}>빠르게</option></select></label></TraceControls>
 <progress aria-label="제어 흐름 진행" value={index} max={data.steps.length}/>
 <div className="trace-grid"><div><h3>실제 소스 코드</h3><div className="trace-source" ref={pane} tabIndex={0} aria-label="제어 흐름 소스 코드">{evidence.source.map((line,i)=>{const n=i+1,active=step?.line===n,wait=waiting.has(n),skip=skipped.includes(n);return <div ref={active?current:undefined} key={n} aria-current={active?"step":undefined} className={`trace-line ${active?(step.mark==="exceptionThrown"?"trace-exception":"trace-active"):wait?"trace-waiting":skip?"trace-skipped":""}`}><span className="trace-line-no">{active?"▶":wait?"↳":" "}{n}</span><code>{line.replace(/\s*\/\/ @.*$/,"")}</code>{active?<span className="trace-marker">{step.mark==="exceptionThrown"?"예외":"현재"}</span>:wait?<span className="trace-marker">호출 대기</span>:skip?<span className="trace-marker">건너뜀</span>:null}</div>;})}</div></div>
 <div><h3>호출 스택과 지역 변수</h3>{done?<p>예제 프레임 종료</p>:<ol className="trace-stack">{step.frames.map((f,i)=><li key={i} className={i===0?"trace-frame-current":"trace-frame-wait"}><strong>{i===0?"현재 실행":"호출 대기"} · {f.line}줄</strong><code>{f.name}({f.vars.n??f.vars.divisor??""})</code>{Object.entries(f.vars).map(([key,value])=><span key={key}>{key} = {value.replaceAll(";",", ")}</span>)}</li>)}</ol>}
 {mode==="loop"&&values.length>0&&<section><h3>배열의 실제 관찰값</h3><div className="flow-array">{values.map((v,i)=><div key={i} className={Number(vars.i)===i?"flow-array-active":""}><small>index {i}{Number(vars.i)===i?" · i":""}</small><strong>{v}</strong>{oldValues[i]!==undefined&&oldValues[i]!==v&&<small>변경 {oldValues[i]} → {v}</small>}</div>)}</div><p>sum = {vars.sum??"아직 초기화 전"}</p></section>}
 {step?.detail&&<div className="trace-exception"><strong>실제 예외 이벤트</strong><p>{step.detail.split(";")[0]}</p><p>JDI 처리 위치: {step.detail.split(";")[1]?.replace("handler=","")}</p></div>}
 </div></div>
 <div className="trace-explanation"><h3>왜 이곳으로 이동할까요?</h3>{predict?<details key={index}><summary>동작 이유 확인</summary><p>{explain(step)}</p></details>:<p>{done?"정상 프로세스 종료를 관찰했습니다.":explain(step)}</p>}</div>
 {predict&&<fieldset className="trace-prediction"><legend>다음 기록 위치 예측</legend><select aria-label="제어 흐름 다음 위치 예측" value={prediction} onChange={e=>{setPlaying(false);setPrediction(e.target.value);setChecked(false);}}><option value="">선택</option>{choices.map(n=><option key={n} value={String(n)}>{n}줄 · {evidence.source[n-1].trim().split("// @")[0]}</option>)}</select><button disabled={!prediction} onClick={()=>setChecked(true)}>제어 흐름 예측 확인</button>{checked&&<p role="status">{Number(prediction)===next.line?"예측 일치":"다시 생각해 보세요"} · 다음 기록 {next.line}줄</p>}</fieldset>}
 {done&&<><h3>제어 흐름 실제 표준 출력</h3><pre>{data.output.join("\n")}</pre></>}
 <p className="muted">고정 예제 기록 재생입니다. 일반 중단점은 실행 직전이며 예외 이벤트는 이미 발생한 예외입니다. 모든 JVM 명령이나 분기 평가를 수집하지 않습니다. 배열 변경 표시는 이전 기록과 비교한 값이며, 호출 스택은 예제 프레임만 표시합니다. 임의 코드 디버깅·AI 호출·점수 저장 없음.</p></section>;
}
