import React,{useEffect,useRef,useState} from "react";
import evidence from "./constructorTrace.json";

type Variable={name:string;value:string};
const variables=(s:string):Variable[]=>s?s.split(",").map(x=>{const i=x.indexOf("=");return {name:x.slice(0,i),value:x.slice(i+1)};}):[];
export const constructorSteps=evidence.rows.filter(r=>!r.startsWith("OUT\t")).map(r=>{
 const [mark,line,stack,objects]=r.split("\t");
 return {mark,line:Number(line),frames:stack.split("|").map(f=>{const i=f.lastIndexOf("@"),j=f.indexOf(":",i);return {name:f.slice(0,i).replace("Main.main","ConstructorDemo.main").replace(".<init>"," 생성자").replace("java.lang.",""),line:Number(f.slice(i+1,j)),vars:variables(f.slice(j+1))};}),objects:objects?objects.split("|").map(o=>{const [id,type,fields]=o.split(":");return {id,type,fields:variables(fields)};}):[]};
});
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
const questions:Record<string,{question:string;options:string[];correct:number;reason:string}>={
 thisCall:{question:"this(10)이 실행되면 새로운 객체가 추가로 생성될까요?",options:["같은 O1을 초기화한다","O2를 새로 생성한다"],correct:0,reason:"this(...)는 동일 객체의 다른 생성자로 위임합니다."},
 parentAssign:{question:"부모 생성자의 this는 어떤 객체를 가리키나요?",options:["별도로 생성된 Parent 객체","현재 생성 중인 Child 객체"],correct:1,reason:"부모와 자식 생성자는 동일 객체의 초기화에 참여합니다."},
 alias:{question:"Parent alias = first 실행 후 alias는 무엇을 가리킬까요?",options:["O1과 같은 객체","새로운 Parent 객체"],correct:0,reason:"참조값을 복사할 뿐 객체 자체를 복사하지 않습니다."},
 mutate:{question:"alias.parentValue = 20 이후 first.parentValue는?",options:["10","20"],correct:1,reason:"두 변수는 같은 O1을 가리킵니다."}
};
export function ConstructorTrace(){
 const [index,setIndex]=useState(0),[playing,setPlaying]=useState(false),[delay,setDelay]=useState(1500),[choice,setChoice]=useState<number|null>(null),[checked,setChecked]=useState(false);
 const done=index===constructorSteps.length,step=constructorSteps[index],previous=constructorSteps[index-1],question=step?questions[step.mark]:undefined;
 const source=useRef<HTMLDivElement>(null),active=useRef<HTMLDivElement>(null);
 useEffect(()=>{if(source.current&&active.current)source.current.scrollTop=Math.max(0,active.current.offsetTop-source.current.clientHeight/2);},[index]);
 useEffect(()=>{if(!playing||done)return;const t=window.setTimeout(()=>{setIndex(index+1);setChoice(null);setChecked(false);if(index+1===constructorSteps.length)setPlaying(false);},delay);return()=>window.clearTimeout(t);},[index,playing,done,delay]);
 function go(n:number){setPlaying(false);setIndex(n);setChoice(null);setChecked(false);}
 const suspended=new Set(step?.frames.slice(1).map(f=>f.line)||[]);
 return <section className="card execution-trace" aria-label="생성자와 객체 참조 시각화">
 <p className="eyebrow">Java 21 · 실제 중단점 및 객체 식별 기록</p><h2>생성자와 객체 참조가 움직이는 과정</h2>
 <p><strong>왜 배우나요?</strong> 상속과 생성자 위임, 참조값 복사를 혼동하면 같은 객체를 수정하고도 새 객체를 만든 것으로 착각할 수 있습니다.</p>
 <p>초록: 실행 직전 줄 · 파랑: 호출 대기 줄 · O1/O2: JDI가 관찰한 객체를 이 예제에서 붙인 이름입니다.</p>
 <div className="trace-controls"><button disabled={index===0} onClick={()=>go(index-1)}>이전 생성자 동작</button><span aria-live="polite">{done?"생성자 예제 종료":`중단점 ${index+1}/${constructorSteps.length} · ${step.line}줄`}</span><button disabled={done} onClick={()=>go(index+1)}>다음 생성자 동작</button><button onClick={()=>go(0)}>생성자 처음부터</button><button disabled={done} onClick={()=>setPlaying(v=>!v)}>{playing?"생성자 일시 정지":"생성자 자동 재생"}</button><label>속도 <select aria-label="생성자 재생 속도" value={delay} onChange={e=>setDelay(Number(e.target.value))}><option value={2500}>느리게</option><option value={1500}>보통</option><option value={800}>빠르게</option></select></label></div>
 <progress aria-label="생성자 실행 진행" value={index} max={constructorSteps.length}/>
 <div className="trace-source" ref={source} tabIndex={0} aria-label="생성자 소스 코드">
 {evidence.source.map((line,i)=>{const n=i+1,now=step?.line===n,wait=suspended.has(n);return <div key={n} ref={now?active:undefined} aria-current={now?"step":undefined} className={`trace-line ${now?"trace-active":wait?"trace-waiting":""}`}><span className="trace-line-no">{now?"▶":wait?"↳":" "}{n}</span><code>{line.replace(/\s*\/\/ @.*$/,"")}</code>{now&&<span className="trace-marker">현재</span>}{wait&&<span className="trace-marker">호출 대기</span>}</div>;})}</div>
 <div className="constructor-memory"><div><h3>Stack · 호출 프레임</h3>{done?<p>예제 프레임 종료</p>:<ol className="trace-stack">{step.frames.map((f,i)=><li key={i} className={i===0?"trace-frame-current":"trace-frame-wait"}><strong>{i===0?"현재 실행":"호출 대기"} · {f.line}줄</strong><code>{f.name}</code>{f.vars.map(v=><span className={/^O\d+$/.test(v.value)?"object-ref "+v.value:""} key={v.name}>{v.name} {/^O\d+$/.test(v.value)?"→":"="} {v.value}</span>)}{!f.vars.length&&<small>표시할 지역 변수 없음</small>}</li>)}</ol>}</div>
 <div><h3>Heap · 관찰한 객체</h3>{!step?.objects.length?<p>현재 표시된 프레임에서 관찰한 예제 객체 없음</p>:step.objects.map(o=><article className={"memory-object "+o.id} key={o.id}><h4>{o.id} · 실제 타입 {o.type}</h4><p className="small">참조: {step.frames.flatMap(f=>f.vars.filter(v=>v.value===o.id).map(v=>f.name+"."+v.name)).join(" · ")}</p><dl className="trace-vars">{o.fields.map(v=>{const before=previous?.objects.find(p=>p.id===o.id)?.fields.find(f=>f.name===v.name)?.value;return <div key={v.name} className={before!==undefined&&before!==v.value?"trace-field-changed":""}><dt>{v.name}</dt><dd>{before!==undefined&&before!==v.value?<>{before} → <strong>{v.value}</strong></>:v.value}</dd></div>;})}</dl></article>)}</div></div>
 <div className="trace-explanation"><h3>왜 이렇게 움직일까요?</h3>{question?<details key={index}><summary>동작 이유와 해설 보기</summary><p>{reasons[step.mark]}</p></details>:<p>{done?"실제 JVM에서 정상 종료했습니다.":reasons[step.mark]}</p>}</div>
 {question&&<fieldset className="trace-prediction"><legend>실행 결과 먼저 예측하기</legend><p>{question.question}</p>{question.options.map((o,i)=><button type="button" key={o} aria-pressed={choice===i} onClick={()=>{setPlaying(false);setChoice(i);setChecked(false);}}>{o}</button>)}<button disabled={choice===null} onClick={()=>setChecked(true)}>생성자 예측 확인</button>{checked&&<p role="status">{choice===question.correct?"예측 일치":"다시 생각해 보세요"} · {question.reason}</p>}</fieldset>}
 {done&&<><h3>생성자 예제 실제 표준 출력</h3><pre>{output.join("\n")}</pre></>}
 <p className="muted">중단점에서 실행 직전 상태를 관찰한 기록입니다. Stack/Heap은 개념도이며 실제 메모리 주소·물리 배치·GC 상태가 아닙니다. 보이지 않는 객체가 없다는 뜻도 아닙니다. 부모 생성자의 Object 호출 내부는 생략됩니다. 임의 코드 실행, AI 호출, 점수 저장 없음.</p>
 </section>;
}
