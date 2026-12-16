import {TraceControls} from "./TraceControls";
import {useTraceState} from "./TraceSession";
import React,{useEffect,useState} from "react";
import evidence from "./constructorTrace.json";

import {MemorySnapshot,memorySteps} from "./MemorySnapshot";
export const constructorSteps=memorySteps(evidence.rows,"ConstructorDemo");
const output=evidence.rows.filter(r=>r.startsWith("OUT\t")).map(r=>r.slice(4));
const reasons:Record<string,string>={
 newObject:"new Child()를 시작하기 전입니다. 생성자가 완료된 후 first에 참조가 대입됩니다.",
 thisCall:"Child()에서 this(10)은 같은 클래스의 다른 생성자를 호출합니다. 새 객체를 또 생성하지 않습니다. this는 O1입니다.",
 superCall:"Child(int)는 super(value)로 부모 생성자를 호출합니다. 아직 자식 필드 초기화 식은 실행되지 않았습니다.",
 parentAssign:"부모 생성자에서 this는 동일한 Child 객체입니다. 별도의 Parent 객체가 만들어진 것이 아닙니다. 부모 필드에 value를 대입합니다.",
 fieldInit:"부모 생성자가 끝난 후 자식의 필드 초기화 식이 실행될 차례입니다. childValue는 아직 기본값 0입니다.",
 childBody:"필드 초기화 식으로 childValue가 7이 됐습니다. 이제 자식 생성자 본문이 value를 더합니다.",
 defaultBody:"Child(int)가 끝나 호출자 Child()로 돌아왔습니다. 동일한 O1의 childValue에 1을 더합니다.",
 alias:"첫 객체 생성이 완료되어 first가 O1을 참조합니다. alias = first는 객체 복제가 아닌 참조값 복사입니다.",
 mutate:"first와 alias가 모두 O1을 참조합니다. alias를 통한 부모 필드 변경은 first에서도 관찰됩니다.",
 secondObject:"O1의 parentValue가 20이 됐습니다. 새 new Child(3)은 별도 객체를 생성합니다. 기존 O1의 값은 그대로 남습니다.",
 printFirst:"두 생성이 완료됐습니다. first와 alias는 O1, second는 O2를 참조합니다. first의 필드를 읽어 출력할 차례입니다.",
 printSecond:"second는 독립된 O2를 가리킵니다. 두 객체의 필드가 서로 다릅니다."
};
const questions:Record<string,{question:string;options:string[];correct:number;reason:string;misconception:string}>={
 thisCall:{misconception:"생성자 호출 횟수를 객체 수로 세면 O2가 하나 더 생긴다고 생각하기 쉽습니다. 다음 프레임의 this가 여전히 O1인지 확인하세요.",question:"this(10)이 실행되면 새로운 객체가 추가로 생성될까요?",options:["같은 O1을 초기화한다","O2를 새로 생성한다"],correct:0,reason:"this(...)는 동일 객체의 다른 생성자로 위임합니다."},
 parentAssign:{misconception:"Parent는 지금 실행하는 생성자의 클래스입니다. 위아래 프레임의 this 식별자를 비교하면 어느 객체의 필드를 쓰는지 알 수 있습니다.",question:"부모 생성자의 this는 어떤 객체를 가리키나요?",options:["별도로 생성된 Parent 객체","현재 생성 중인 Child 객체"],correct:1,reason:"부모와 자식 생성자는 동일 객체의 초기화에 참여합니다."},
 alias:{misconception:"선언 타입 Parent는 alias로 접근할 수 있는 멤버를 정합니다. 오른쪽 식 first를 평가하면 기존 객체의 참조값을 얻습니다.",question:"Parent alias = first 실행 후 alias는 무엇을 가리킬까요?",options:["O1과 같은 객체","새로운 Parent 객체"],correct:0,reason:"참조값을 복사할 뿐 객체 자체를 복사하지 않습니다."},
 mutate:{misconception:"10은 대입 직전의 필드 값입니다. first가 별도로 보관하는 숫자가 아니므로 다음 중단점에서 O1.parentValue를 확인하세요.",question:"alias.parentValue = 20 이후 first.parentValue는?",options:["10","20"],correct:1,reason:"두 변수는 같은 O1을 가리킵니다."}
};
type Step=typeof constructorSteps[number];
function FieldComparison({previous,current}:{previous?:Step;current:Step}){
 const fields=(s?:Step)=>new Map(s?.objects.flatMap(o=>o.fields.map(f=>[o.id+"."+f.name,f.value] as const)));
 const before=fields(previous),after=fields(current);
 const names=[...new Set([...before.keys(),...after.keys()])];
 return <section className="trace-explanation" aria-label="객체 필드 전후 비교">
  <h3>객체 필드 · {previous?`직전 ${previous.line}줄 → 현재 ${current.line}줄`:"첫 중단점"}</h3>
  <p>각 중단점은 표시된 줄을 실행하기 직전입니다. 현재 줄의 결과는 다음 중단점에서 확인하세요.</p>
  {!names.length?<p>아직 비교할 필드가 없습니다.</p>:<ul>
   {names.map(name=>{
    const a=before.get(name),b=after.get(name);
    const both=a!==undefined&&b!==undefined;
    return <li key={name}>
     <code>{name}</code>{" "}
     <span className={both&&a!==b?"trace-field-changed":""}>
      {a??"미관찰"} → {b??"미관찰"} · {!both?"비교 불가":a===b?"같은 값":"값 변경"}
     </span>
    </li>;
   })}
  </ul>}
 </section>;
}
export function ConstructorTrace(){
 const [index,setIndex]=useTraceState("Constructor.index", 0),[playing,setPlaying]=useState(false),[delay,setDelay]=useTraceState("Constructor.delay", 1500),[choice,setChoice]=useTraceState<number|null>("Constructor.choice", null),[checked,setChecked]=useTraceState("Constructor.checked", false);
 const done=index===constructorSteps.length,step=constructorSteps[index],previous=constructorSteps[index-1],question=step?questions[step.mark]:undefined;
 useEffect(()=>{if(!playing||done)return;const t=window.setTimeout(()=>{setIndex(index+1);setChoice(null);setChecked(false);if(index+1===constructorSteps.length)setPlaying(false);},delay);return()=>window.clearTimeout(t);},[index,playing,done,delay]);
 function go(n:number){setPlaying(false);setIndex(n);setChoice(null);setChecked(false);}
 return <section className="card execution-trace frame-trace" aria-label="생성자와 객체 참조 시각화">
 <p className="eyebrow">Java 21 · 실제 중단점 및 객체 식별 기록</p><h2>생성자와 객체 참조가 움직이는 과정</h2>
 <p><strong>왜 배우나요?</strong> 상속과 생성자 위임, 참조값 복사를 혼동하면 같은 객체를 수정하고도 새 객체를 만든 것으로 착각할 수 있습니다.</p>
 <p>초록: 실행 직전 줄 · 파랑: 호출 대기 줄 · O1/O2: JDI가 관찰한 객체를 이 예제에서 붙인 이름입니다.</p>
 <TraceControls><button disabled={index===0} onClick={()=>go(index-1)}>이전 생성자 동작</button><span aria-live="polite">{done?"생성자 예제 종료":`중단점 ${index+1}/${constructorSteps.length} · ${step.line}줄`}</span><button disabled={done} onClick={()=>go(index+1)}>다음 생성자 동작</button><button onClick={()=>go(0)}>생성자 처음부터</button><button disabled={done} onClick={()=>setPlaying(v=>!v)}>{playing?"생성자 일시 정지":"생성자 자동 재생"}</button><label>속도 <select aria-label="생성자 재생 속도" value={delay} onChange={e=>setDelay(Number(e.target.value))}><option value={2500}>느리게</option><option value={1500}>보통</option><option value={800}>빠르게</option></select></label></TraceControls>
 <progress aria-label="생성자 실행 진행" value={index} max={constructorSteps.length}/>
 <MemorySnapshot step={step} previous={previous} lines={evidence.source} label="생성자"/>
 {step&&<FieldComparison previous={previous} current={step}/>}
 <div className="trace-explanation"><h3>왜 이렇게 움직일까요?</h3>{question?<details key={index}><summary>동작 이유와 해설 보기</summary><p>{reasons[step.mark]}</p></details>:<p>{done?"실제 JVM에서 정상 종료했습니다.":reasons[step.mark]}</p>}</div>
 {question&&<fieldset className="trace-prediction"><legend>실행 결과 먼저 예측하기</legend><p>{question.question}</p>{question.options.map((o,i)=><button type="button" key={o} aria-pressed={choice===i} onClick={()=>{setPlaying(false);setChoice(i);setChecked(false);}}>{o}</button>)}<button disabled={choice===null} onClick={()=>setChecked(true)}>생성자 예측 확인</button>{checked&&<p role="status">{choice===question.correct?"예측 일치":<>다시 생각해 보세요 · {question.misconception}</>} · {question.reason}</p>}</fieldset>}
 {done&&<><h3>생성자 예제 실제 표준 출력</h3><pre>{output.join("\n")}</pre></>}
 <p className="muted">중단점에서 실행 직전 상태를 관찰한 기록입니다. Stack/Heap은 개념도이며 실제 메모리 주소·물리 배치·GC 상태가 아닙니다. 보이지 않는 객체가 없다는 뜻도 아닙니다. 부모 생성자의 Object 호출 내부는 생략됩니다. 임의 코드 실행, AI 호출, 점수 저장 없음.</p>
 </section>;
}
