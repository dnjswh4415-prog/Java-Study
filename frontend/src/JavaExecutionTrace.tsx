import {TraceControls} from "./TraceControls";
import {useTraceState} from "./TraceSession";
import React,{useEffect,useRef,useState} from "react";
import evidence from "./javaExecutionTrace.json";
type Mode=keyof typeof evidence.scenarios;
const modes:Record<Mode,{title:string;intro:string}>={
 overload:{title:"1. 오버로딩 · 인자의 선언 타입",intro:"arg의 선언 타입은 Object, 실제 값은 String입니다. 컴파일러가 먼저 speak(Object) 시그니처를 선택하고 실행 시 수신 객체의 재정의를 찾습니다."},
 override:{title:"2. 오버라이딩 · 실제 객체 타입",intro:"같은 Parent 타입 변수와 같은 Object 인자를 사용하지만, 실제 Parent 객체와 Child 객체의 메서드는 다르게 실행됩니다."},
 super:{title:"3. super 호출 · 부모에서 돌아오기",intro:"String 리터럴로 선택한 시그니처는 speak(String)입니다. Child의 재정의 안에서 super.speak(value)로 부모 구현을 직접 호출합니다."}
};
const explanations:Record<string,string>={
 create:"이 줄이 실행되기 직전입니다. Parent는 ref의 선언 타입이고, new Child()는 실제 생성할 객체의 타입입니다. 생성자 내부는 이번 중단점 범위에서 생략합니다.",
 arg:"ref에 Child 객체가 저장됐습니다. Object 타입 지역 변수 arg에 String 객체를 대입하려는 위치입니다.",
 overloadCall:"arg의 선언 타입 Object를 기준으로 컴파일 시 speak(Object)가 선택됩니다. 실제 객체가 Child이므로 해당 시그니처의 Child 구현으로 이동합니다.",
 childObject:"Child의 speak(Object)에 진입했습니다. main의 호출식은 아직 끝나지 않았고, 현재 메서드가 반환하면 main 호출식이 완료됩니다.",
 overloadPrint:"Child의 반환값이 result에 들어갔습니다. 호출식이 완료되어 main의 다음 표시 줄로 이동했습니다.",
 parentCreate:"이번에는 실제 Parent 객체도 하나 만듭니다. 두 변수가 같은 선언 타입이라도 실제 객체는 다를 수 있습니다.",
 parentCall:"Object 시그니처가 선택됐고 other는 실제 Parent 객체입니다. Parent의 speak(Object)가 호출됩니다.",
 parentObject:"Parent.speak(Object)가 실행됩니다. 반환 후 호출자가 받은 값으로 first 대입을 완료합니다.",
 parentPrint:"Parent의 메서드가 반환했습니다. 이제 main에서 first를 출력할 차례입니다.",
 overrideCall:"앞선 호출과 선언 타입 및 인자 타입은 같습니다. 이번에는 ref의 실제 객체가 Child여서 Child의 재정의가 선택됩니다.",
 overridePrint:"Child의 메서드가 반환했고 second가 저장됐습니다. 부모 타입으로 선언했다고 부모 구현만 실행되는 것이 아닙니다.",
 stringCall:"String 리터럴의 컴파일 시 타입은 String입니다. Object보다 구체적인 speak(String)이 선택된 뒤 Child의 재정의가 호출됩니다.",
 superCall:"Child.speak(String) 안의 super 호출입니다. 일반적인 가상 호출과 달리 부모 구현을 직접 선택합니다. Child의 대입식은 반환을 기다립니다.",
 parentString:"부모의 speak(String)이 현재 프레임입니다. 아래에 Child 호출 프레임, 그 아래에 main이 남아 있습니다. return은 바로 아래의 호출자 Child로 돌아갑니다.",
 childReturn:"부모의 반환값이 base에 저장됐습니다. Child의 다음 return에서 main으로 반환하므로 부모에서 바로 main으로 건너뛰지 않습니다.",
 stringPrint:"Child의 반환값이 result에 저장됐고 main으로 복귀했습니다. 이제 결과를 출력합니다."
};
type Step={mark:string;line:number;stack:{name:string;line:number}[];locals:{name:string;value:string}[]};
export function parseScenario(mode:Mode){
 const rows=evidence.scenarios[mode];
 const output=rows.filter(row=>row.startsWith("OUT\t")).map(row=>row.slice(4));
 const steps:Step[]=rows.filter(row=>!row.startsWith("OUT\t")).map(row=>{
  const [mark,line,stack,locals]=row.split("\t");
  return {mark,line:Number(line),stack:stack.split("|").map(v=>{const i=v.lastIndexOf("@");return {name:v.slice(0,i).replace("Main.main","DispatchDemo.main"),line:Number(v.slice(i+1))};}),locals:locals?locals.split("|").map(v=>{const i=v.indexOf("=");return {name:v.slice(0,i),value:v.slice(i+1)};}):[]};
 });
 return {steps,output};
}
// Fixed DispatchDemo contains no recursion. A shallower frame ends the current invocation.
function priorFrame(steps:Step[], index:number){
 const depth=steps[index].stack.length;
 for(let i=index-1;i>=0;i--){
  const candidate=steps[i];
  if(candidate.stack.length<depth)return;
  if(candidate.stack.length===depth)
   return candidate.stack[0].name===steps[index].stack[0].name?candidate:undefined;
 }
}

function misconception(mark:string,line:number){
 const chosen=evidence.source[line-1].split("// @")[1];
 if(mark==="parentString"||mark==="childReturn"){
  if(chosen==="stringPrint"&&mark==="parentString")
   return "반환 순서 · main으로 바로 가면 Child가 base를 받아 처리할 기회가 없습니다. 스택에서 현재 메서드 바로 아래를 확인하세요.";
  return "호출과 반환 · return은 새 메서드를 부르지 않습니다. 대기하던 바로 아래 프레임에서 호출식을 마친 뒤의 줄을 찾아보세요.";
 }
 if(mark==="superCall")
  return "super 호출 · 현재 객체가 Child여도 super는 부모 구현을 직접 부릅니다. base 대입은 부모가 반환한 뒤에 끝납니다.";
 if(chosen?.endsWith("Print")||chosen==="childReturn")
  return "실행 순서 · 호출 결과를 사용하기 전에 메서드 본문을 먼저 실행해야 합니다. 호출식에서 어느 메서드로 들어가는지 확인하세요.";
 const literal=mark==="stringCall";
 const stringMethod=chosen==="parentString"||chosen==="superCall";
 if(literal!==stringMethod)
  return literal?"오버로딩 · 문자열 리터럴의 타입은 String입니다. Object보다 구체적인 인자 타입부터 찾으세요."
   :"오버로딩 · 값이 문자열이어도 arg의 선언 타입은 Object입니다. 인자의 실제 값으로 오버로드를 고르지 않습니다.";
 return "오버라이딩 · 인자 타입은 맞았습니다. 이번에는 점 앞의 변수가 new로 만든 어떤 객체를 가리키는지 확인하세요.";
}

export function JavaExecutionTrace(){
 const [mode,setMode]=useTraceState<Mode>("JavaExecution.mode", "overload"),[index,setIndex]=useTraceState("JavaExecution.index", 0),[prediction,setPrediction]=useTraceState("JavaExecution.prediction", ""),[checked,setChecked]=useTraceState("JavaExecution.checked", false),[playing,setPlaying]=useState(false),[delay,setDelay]=useTraceState("JavaExecution.delay", 1500);
 const data=parseScenario(mode),step=data.steps[index],previous=data.steps[index-1],done=index===data.steps.length;
 const prior=step&&priorFrame(data.steps,index);
 const sourceRef=useRef<HTMLDivElement>(null),activeRef=useRef<HTMLDivElement>(null);
 useEffect(()=>{const pane=sourceRef.current,row=activeRef.current;if(pane&&row&&row.offsetTop!==undefined)pane.scrollTop=Math.max(0,row.offsetTop+(row.offsetHeight-pane.clientHeight)/2);},[mode,index]);
 useEffect(()=>{if(!playing||done)return;const timer=window.setTimeout(()=>{setIndex(index+1);setPrediction("");setChecked(false);if(index+1===data.steps.length)setPlaying(false);},delay);return()=>window.clearTimeout(timer);},[playing,done,index,delay,data.steps.length]);
 function go(n:number){setPlaying(false);setIndex(n);setPrediction("");setChecked(false);}
 const next=data.steps[index+1];
 const predict=["overloadCall","parentCall","overrideCall","stringCall","superCall","parentString","childReturn"].includes(step?.mark||"")&&!!next;
 const outputLine=data.steps.slice(index).find(s=>s.mark.endsWith("Print"))?.line;
 const choices=predict?[...new Set([next.line,4,7,13,17,18,outputLine??next.line])].sort((a,b)=>a-b):[];
 const suspended=new Set(step?.stack.slice(1).map(f=>f.line)||[]);
 const transition=!previous||!step?"":step.stack.length>previous.stack.length?"호출 · 새 프레임이 스택 위에 쌓였습니다.":step.stack.length<previous.stack.length?"반환 · 끝난 프레임이 제거되고 바로 아래 호출자의 실행 흐름이 이어집니다.":"같은 프레임의 다음 표시 중단점입니다.";
 return <section className="card execution-trace dispatch-trace" aria-label="Java 실행 흐름 시각화">
 <p className="eyebrow">Java 21 · 실제 JDI 중단점 기록 재생</p><h2>코드가 어디로 움직이는지 읽기</h2>
 <p>컴파일 시 메서드 시그니처 선택과 실행 시 구현 선택, 호출과 반환을 구분해 보세요. 이 화면은 고정 예제를 실제 JVM에서 실행해 수집한 기록의 재생입니다. 임의 코드 디버거는 아닙니다.</p>
 <label>실행 예제 <select aria-label="실행 예제" value={mode} onChange={e=>{setMode(e.target.value as Mode);go(0);}}>{Object.entries(modes).map(([key,v])=><option key={key} value={key}>{v.title}</option>)}</select></label>
 <p className="trace-intro">{modes[mode].intro}</p>
 <TraceControls><button disabled={index===0} onClick={()=>go(index-1)}>이전 실행 위치</button><span aria-live="polite">{done?"실행 종료":`중단점 ${index+1}/${data.steps.length} · ${step.line}줄`}</span><button disabled={done} onClick={()=>go(index+1)}>다음 실행 위치</button><button onClick={()=>go(0)}>처음부터</button><button disabled={done} onClick={()=>setPlaying(v=>!v)}>{playing?"일시 정지":"자동 재생"}</button><label>재생 속도 <select aria-label="재생 속도" value={delay} onChange={e=>setDelay(Number(e.target.value))}><option value={2500}>느리게 (2.5초)</option><option value={1500}>보통 (1.5초)</option><option value={800}>빠르게 (0.8초)</option></select></label></TraceControls>
 <progress aria-label="실행 흐름 진행" value={index} max={data.steps.length}/>
 <div className="trace-grid">
 <div><h3>실제 소스 코드</h3><p className="trace-legend"><span className="trace-active-key">▶ 초록: 현재 실행 직전</span> · <span className="trace-wait-key">↳ 파랑: 반환 대기 호출 위치</span></p>
 <div className="trace-source" ref={sourceRef} tabIndex={0} aria-label="줄 번호와 현재 실행 위치">
 {evidence.source.map((line,i)=>{const n=i+1,active=step?.line===n,waiting=suspended.has(n);return <div ref={active?activeRef:undefined} key={n} aria-current={active?"step":undefined} className={`trace-line ${active?"trace-active":waiting?"trace-waiting":""}`}><span className="trace-line-no">{active?"▶":waiting?"↳":" "}{n}</span><code>{line.replace(/\s*\/\/ @.*$/,"")||" "}</code>{active&&<span className="trace-marker">현재</span>}{waiting&&<span className="trace-marker">호출 대기</span>}</div>;})}
 </div></div>
 <div className="trace-details"><h3>호출 스택 · 위에서 실행</h3>
 {done?<p>프로그램 종료 · 예제 호출 프레임 없음</p>:<ol className="trace-stack">{step.stack.map((frame,i)=><li key={i} className={i===0?"trace-frame-current":"trace-frame-wait"}><strong>{i===0?"현재 실행":"반환 대기"}</strong><code>{frame.name}</code><small>{frame.line}줄<span className="frame-detail"> {i===0?"실행 직전":"호출식 진행 중"}</span></small></li>)}</ol>}
 <h3>현재 프레임의 지역 변수</h3>
 {step?.locals.length?<div>
  <p className="small">{prior?`같은 메서드의 이전 관찰(${prior.line}줄) → 현재(${step.line}줄)`:"새 호출 · 이 프레임에서 처음 관찰한 값"}</p>
  <dl className="trace-vars">{step.locals.map(v=>{
   const old=prior?.locals.find(x=>x.name===v.name);
   return <div key={v.name}><dt>{v.name}</dt>
    {prior&&<dd className="prior-local">{old?old.value:"미관찰"} →</dd>}
    <dd>{v.value}</dd>
   </div>;
  })}</dl>
 </div>:<p>표시할 지역 변수 없음</p>}
 <p className="muted small">객체 참조는 관찰된 실제 클래스명, String은 내용으로 표시합니다. 선언 타입은 소스에서 확인하세요. args 및 예제 외 프레임은 생략합니다.</p>
 </div></div>
 <div className="trace-explanation" aria-live="polite"><h3>왜 여기로 이동했나요?</h3>{transition&&<p><strong>{transition}</strong></p>}{predict?<details key={step.mark}><summary>현재 동작과 다음 이동 이유 보기</summary><p>{explanations[step.mark]}</p></details>:<p>{done?"마지막 표시 중단점 이후 실행을 완료했고 JVM 프로세스가 정상 종료했습니다.":explanations[step.mark]}</p>}</div>
 {predict&&<fieldset className="trace-prediction"><legend>다음 표시 실행 위치를 먼저 예측하기</legend><label>다음 위치 <select aria-label="다음 실행 위치 예측" value={prediction} onChange={e=>{setPrediction(e.target.value);setChecked(false);}}><option value="">선택</option>{choices.map(n=><option key={n} value={String(n)}>{n}줄 · {evidence.source[n-1].trim().split("// @")[0]}</option>)}</select></label><button disabled={!prediction} onClick={()=>setChecked(true)}>이동 예측 확인</button>{checked&&<div role="status"><p>{Number(prediction)===next.line?"예측 일치":"다시 생각해 보세요"} · 실제 다음 표시 중단점: {next.line}줄</p>
 {Number(prediction)!==next.line&&<p>선택한 {prediction}줄과 비교해 보세요. {misconception(step.mark,Number(prediction))}</p>}
 <p>{explanations[step.mark]}</p>
 </div>}</fieldset>}
 {done&&<section><h3>실제 JVM 최종 표준 출력</h3><pre>{data.output.join("\n")}</pre></section>}
 <p className="muted">초록은 해당 줄의 실행 완료가 아니라 중단점에서 멈춘 실행 직전입니다. 표시된 줄만 수집하며 분기 조건·생성자·라이브러리 등 모든 내부 명령을 추적하지 않습니다. 반환 대기는 호출식 위치이지 반드시 같은 줄을 다시 실행한다는 뜻이 아닙니다. 최종 출력은 종료 후 수집했습니다. AI 호출·점수 저장 없음.</p>
 </section>;
}
