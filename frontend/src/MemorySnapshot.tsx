import React,{useEffect,useRef} from "react";
type Variable={name:string;value:string};
const variables=(s:string):Variable[]=>s?s.split(",").map(x=>{const i=x.indexOf("=");return {name:x.slice(0,i),value:x.slice(i+1)};}):[];
export const memorySteps=(rows:string[],demo:string)=>rows.filter(r=>!r.startsWith("OUT\t")).map(r=>{
 const [mark,line,stack,objects]=r.split("\t");
 return {mark,line:Number(line),frames:stack.split("|").map(f=>{const i=f.lastIndexOf("@"),j=f.indexOf(":",i);return {name:f.slice(0,i).replace("Main.",demo+".").replace(".<init>"," 생성자").replace("java.lang.",""),line:Number(f.slice(i+1,j)),vars:variables(f.slice(j+1))};}),objects:objects?objects.split("|").map(o=>{const [id,type,fields]=o.split(":");return {id,type,fields:variables(fields)};}):[]};
});

type Step=ReturnType<typeof memorySteps>[number];
export function MemorySnapshot({step,previous,lines,label}:{step?:Step;previous?:Step;lines:string[];label:string}){
 const done=!step;
 const source=useRef<HTMLDivElement>(null),active=useRef<HTMLDivElement>(null);
 useEffect(()=>{if(source.current&&active.current)source.current.scrollTop=Math.max(0,active.current.offsetTop-source.current.clientHeight/2);},[step]);
 const suspended=new Set(step?.frames.slice(1).map(f=>f.line)||[]);
 return <>
 <div className="trace-source" ref={source} tabIndex={0} aria-label={label+" 소스 코드"}>
 {lines.map((line,i)=>{const n=i+1,now=step?.line===n,wait=suspended.has(n);return <div key={n} ref={now?active:undefined} aria-current={now?"step":undefined} className={`trace-line ${now?"trace-active":wait?"trace-waiting":""}`}><span className="trace-line-no">{now?"▶":wait?"↳":" "}{n}</span><code>{line.replace(/\s*\/\/ @.*$/,"")}</code>{now&&<span className="trace-marker">현재</span>}{wait&&<span className="trace-marker">호출 대기</span>}</div>;})}</div>
 <div className="constructor-memory"><div><h3>Stack · 호출 프레임</h3>{done?<p>예제 프레임 종료</p>:<ol className="trace-stack">{step.frames.map((f,i)=><li key={i} className={i===0?"trace-frame-current":"trace-frame-wait"}><strong>{i===0?"현재 실행":"호출 대기"} · {f.line}줄</strong><code>{f.name}</code>{f.vars.map(v=><span className={/^O\d+$/.test(v.value)?"object-ref "+v.value:""} key={v.name}>{v.name} {/^O\d+$/.test(v.value)?"→":"="} {v.value}</span>)}{!f.vars.length&&<small>표시할 지역 변수 없음</small>}</li>)}</ol>}</div>
 <div><h3>Heap · 관찰한 객체</h3>{!step?.objects.length?<p>현재 표시된 프레임에서 관찰한 예제 객체 없음</p>:step.objects.map(o=><article className={"memory-object "+o.id} key={o.id}><h4>{o.id} · 실제 타입 {o.type}</h4><p className="small">참조: {step.frames.flatMap(f=>f.vars.filter(v=>v.value===o.id).map(v=>f.name+"."+v.name)).join(" · ")}</p><dl className="trace-vars">{o.fields.map(v=>{const before=previous?.objects.find(p=>p.id===o.id)?.fields.find(f=>f.name===v.name)?.value;return <div key={v.name} className={before!==undefined&&before!==v.value?"trace-field-changed":""}><dt>{v.name}</dt><dd>{before!==undefined&&before!==v.value?<>{before} → <strong>{v.value}</strong></>:v.value}</dd></div>;})}</dl></article>)}</div></div>
 </>;
}
