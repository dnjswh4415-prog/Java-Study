import {useTraceState} from "./TraceSession";
import React,{useEffect,useState} from "react";
import evidence from "./collectionTrace.json";
type Mode=keyof typeof evidence.scenarios;
export function parseCollections(mode:Mode){
 const rows=evidence.scenarios[mode];
 return {output:rows.filter(r=>r.startsWith("OUT\t")).map(r=>r.slice(4)),steps:rows.filter(r=>!r.startsWith("OUT\t")).map(r=>{
  const [mark,size,capacity,layout,detail]=r.split("\t");
  const line=evidence.source.findIndex(s=>s.endsWith("// @"+mark))+1;
  return {mark,line,size:Number(size),capacity:capacity==="-"?null:Number(capacity),items:layout?layout.split(","):[],detail};
 })};
}
type Step=ReturnType<typeof parseCollections>["steps"][number];
const array=parseCollections("array"),linked=parseCollections("linked"),hash=parseCollections("hash");
const listReasons:Record<string,string>={
 empty:"ArrayList는 초기 용량 3칸을 할당했습니다. LinkedList에는 아직 노드가 없습니다.",
 add10:"배열의 첫 슬롯에 참조를 저장하거나 첫 노드를 연결합니다.",
 add20:"배열 끝의 빈 슬롯을 사용하거나 마지막 노드 뒤에 연결합니다.",
 add30:"ArrayList의 size와 capacity가 모두 3이 됐습니다. LinkedList는 세 노드가 연결됩니다.",
 add40:"ArrayList의 내부 배열 용량이 3에서 4로 늘어났습니다. LinkedList는 기존 노드의 ID를 유지하고 마지막 노드를 연결합니다.",
 insert:"인덱스 1에 99를 삽입했습니다. 배열에서는 기존 인덱스 1~3의 요소가 오른쪽으로 이동하고 용량도 증가했습니다. 연결 리스트는 삽입 위치를 찾고 N5의 앞뒤 링크를 연결했습니다.",
 remove:"인덱스 2의 값 20을 삭제했습니다. 배열은 뒤의 요소가 왼쪽으로 이동하고 마지막 사용 슬롯이 null로 정리됩니다. 연결 리스트는 N2를 연결에서 제외했습니다. 객체가 즉시 GC됐다는 뜻은 아닙니다.",
 get:"두 자료구조 모두 30을 반환했습니다. 배열은 인덱스로 접근하고 연결 리스트는 노드를 따라 위치를 찾습니다."
};
const hashReasons:Record<string,string>={
 mapEmpty:"초기 용량 인수는 4이지만 내부 테이블은 아직 할당되지 않았습니다.",
 putA:"첫 put에서 테이블이 할당되고 해시 1인 A가 버킷 1에 저장됩니다.",
 putB:"B와 A의 해시가 같지만 equals가 false여서 같은 버킷에 별도 키로 연결됩니다.",
 replaceA:"새 Key 객체라도 기존 A와 equals가 true이므로 값만 교체합니다. size는 2로 유지됩니다.",
 getB:"hashCode로 버킷을 찾고 충돌한 키들을 equals로 비교해 B의 값 20을 찾았습니다.",
 removeA:"같은 키로 A를 찾아 제거했습니다. 같은 버킷의 B는 남습니다.",
 putC:"해시 2인 C는 버킷 2에 들어갑니다.",
 putD:"크기가 3으로 증가했습니다. 이 예제의 초기 테이블과 기본 load factor 0.75에서 확장 기준은 3입니다.",
 putE:"크기가 4가 되어 용량이 8로 확장됐습니다. E의 버킷은 5입니다. 실제 노드 상태에서 확인한 결과이며 모든 JDK에서 동일한 배치가 보장되는 것은 아닙니다."
};
const questions:Record<string,{q:string;options:string[];correct:number}>={
 add30:{q:"40을 추가하면 ArrayList에 무슨 일이 일어날까요?",options:["용량이 증가한다","기존 용량 3을 유지한다"],correct:0},
 add40:{q:"인덱스 1에 99를 삽입하면 기존 값 20의 인덱스는?",options:["1","2"],correct:1},
 insert:{q:"인덱스 2를 삭제한 뒤 어떤 값이 인덱스 2에 올까요?",options:["20","30"],correct:1},
 putA:{q:"같은 해시의 서로 다른 키 B를 추가하면 size는?",options:["1","2"],correct:1},
 putB:{q:"동일한 A 키로 값 99를 put하면 size는?",options:["2","3"],correct:0},
 putD:{q:"이 예제에서 E를 추가하면 테이블 용량은?",options:["4","8"],correct:1}
};
function ArrayView({step,prev}:{step:Step;prev?:Step}){
 return <section><h3>ArrayList · 내부 배열</h3><p>size {step.size} / capacity {step.capacity}</p><div className="collection-slots">{step.items.map((v,i)=><div key={i} className={prev&&prev.items[i]!==v?"collection-changed":""}><small>index {i}</small><strong>{v==="null"?"빈 슬롯":v}</strong>{prev&&prev.items[i]!==v&&<small>{prev.items[i]??"없음"} → {v}</small>}</div>)}</div></section>;
}
function LinkedView({step,prev}:{step:Step;prev?:Step}){
 return <section><h3>LinkedList · 이중 연결 노드</h3><p>size {step.size} · 배열 용량 없음</p>{step.items.length?<div className="collection-nodes">{step.items.map((item,i)=>{const [id,value,back,next]=item.split(":");const old=prev?.items.find(v=>v.startsWith(id+":"));return <React.Fragment key={id}>{i>0&&<span aria-label="양방향 연결">⇄</span>}<div className={prev&&old!==item?"collection-changed":""}><small>index {i} · {id}</small><strong>{value}</strong><small>prev: {back}</small><small>next: {next}</small></div></React.Fragment>;})}</div>:<p>관찰한 노드 없음</p>}</section>;
}
function MapView({step,prev}:{step:Step;prev?:Step}){
 const [result,...events]=step.detail.split(";");
 return <section><h3>HashMap · 실제 버킷</h3><p>size {step.size} / table capacity {step.capacity}</p>{step.items.length?<div className="collection-buckets">{step.items.map(item=>{const [id,chain]=item.split(":");return <div key={id} className={prev&&prev.items[Number(id)]!==item?"collection-changed":""}><strong>bucket {id}</strong><div>{chain?chain.split(">").map((v,i)=><React.Fragment key={i}>{i>0&&<span> → </span>}<code>{v}</code></React.Fragment>):"비어 있음"}</div></div>;})}</div>:<p>테이블 미할당</p>}<h4>실제 키 메서드 호출 순서</h4>{events.filter(Boolean).length?<ol>{events.filter(Boolean).map((e,i)=><li key={i}><code>{e}</code></li>)}</ol>:<p>관찰한 키 호출 없음</p>}{result!=="-"&&<p>메서드 반환값: <code>{result}</code></p>}</section>;
}
export function CollectionTrace(){
 const [mode,setMode]=useTraceState<"lists"|"hash">("Collection.mode", "lists"),[index,setIndex]=useTraceState("Collection.index", 0),[choice,setChoice]=useTraceState<number|null>("Collection.choice", null),[checked,setChecked]=useTraceState("Collection.checked", false),[playing,setPlaying]=useState(false),[delay,setDelay]=useTraceState("Collection.delay", 1500);
 const data=mode==="lists"?array:hash,step=data.steps[index],done=index===data.steps.length,question=step?questions[step.mark]:undefined;
 const marks=new Set(data.steps.map(s=>s.mark));
 function go(n:number){setPlaying(false);setIndex(n);setChoice(null);setChecked(false);}
 useEffect(()=>{if(!playing||done)return;const timer=window.setTimeout(()=>{setIndex(index+1);setChoice(null);setChecked(false);if(index+1===data.steps.length)setPlaying(false);},delay);return()=>window.clearTimeout(timer);},[index,playing,done,delay,data.steps.length]);
 return <section className="card execution-trace" aria-label="자료구조 내부 동작 시각화"><p className="eyebrow">OpenJDK 21 · 실제 연산 직후 관찰 기록</p><h2>자료구조는 왜 다르게 동작할까?</h2><label>자료구조 예제 <select aria-label="자료구조 예제" value={mode} onChange={e=>{setMode(e.target.value as "lists"|"hash");go(0);}}><option value="lists">ArrayList vs LinkedList</option><option value="hash">HashMap · hashCode와 equals</option></select></label>
 <p>{mode==="lists"?"같은 List 연산을 두 구현에 적용하여 내부 배열과 노드 연결을 비교합니다.":"키의 해시가 같은 경우와 동등한 키를 구별하고 버킷 확장을 관찰합니다."}</p>
 <div className="trace-controls"><button disabled={index===0} onClick={()=>go(index-1)}>이전 자료구조 동작</button><span aria-live="polite">{done?"자료구조 예제 종료":`기록 ${index+1}/${data.steps.length}`}</span><button disabled={done} onClick={()=>go(index+1)}>다음 자료구조 동작</button><button onClick={()=>go(0)}>자료구조 초기화</button><button disabled={done} onClick={()=>setPlaying(v=>!v)}>{playing?"자료구조 일시 정지":"자료구조 자동 재생"}</button><label>속도 <select aria-label="자료구조 재생 속도" value={delay} onChange={e=>setDelay(Number(e.target.value))}><option value={2500}>느리게</option><option value={1500}>보통</option><option value={800}>빠르게</option></select></label></div>
 <progress aria-label="자료구조 진행" value={index} max={data.steps.length}/>
 <h3>실제 예제의 연산 부분 · 초록은 완료한 연산</h3><div className="trace-source">{evidence.source.map((line,i)=>{const mark=line.split("// @")[1];if(!mark||!marks.has(mark))return null;const active=step?.mark===mark;return <div key={i} className={`trace-line ${active?"trace-active":""}`} aria-current={active?"step":undefined}><span className="trace-line-no">{i+1}</span><code>{line.trim().split("// @")[0].split("; "+(mode==="lists"?"listState":"mapState"))[0]}</code>{active&&<span className="trace-marker">완료</span>}</div>;})}</div>
 {!done&&(mode==="lists"?<div className="collection-comparison"><ArrayView step={step} prev={array.steps[index-1]}/><LinkedView step={linked.steps[index]} prev={linked.steps[index-1]}/></div>:<MapView step={step} prev={hash.steps[index-1]}/>)}
 {!done&&<div className="trace-explanation"><h3>왜 이렇게 바뀌었나요?</h3><p>{(mode==="lists"?listReasons:hashReasons)[step.mark]}</p></div>}
 {question&&<fieldset className="trace-prediction"><legend>다음 연산 결과 먼저 예측하기</legend><p>{question.q}</p>{question.options.map((o,i)=><button type="button" key={o} aria-pressed={choice===i} onClick={()=>{setPlaying(false);setChoice(i);setChecked(false);}}>{o}</button>)}<button disabled={choice===null} onClick={()=>setChecked(true)}>자료구조 예측 확인</button>{checked&&<p role="status">{choice===question.correct?"예측 일치":"다시 생각해 보세요"} · 다음 단계에서 실제 기록을 확인하세요.</p>}</fieldset>}
 {done&&<><h3>자료구조 실제 최종 출력</h3><pre>{data.output.join("\n")}{mode==="lists"?"\nLinkedList: "+linked.output.join("\n"):""}</pre></>}
 <details><summary>실무 선택 기준 및 비용 비교</summary>{mode==="lists"?<p>ArrayList는 인덱스 조회 O(1), 끝 추가는 분할 상환 O(1), 중간 삽입/삭제는 요소 이동으로 O(n)입니다. LinkedList는 인덱스 탐색 O(n), 이미 위치를 알고 있는 노드 연결 변경은 O(1)입니다. 인덱스로 삽입하면 탐색 비용도 듭니다. 실제 시간은 메모리 접근과 작업량에 따라 달라집니다.</p>:<p>HashMap은 해시 분산이 적절할 때 평균적으로 효율적인 키 조회를 제공합니다. 동등한 키는 동일한 해시를 가져야 합니다. 충돌과 확장 비용이 있으며 순서 보장이 없습니다. 가변 키는 동등성/해시 변경으로 검색 실패를 만들 수 있습니다.</p>}<p>복잡도 설명은 일반적인 알고리즘 비용이며 이 실험에서 측정한 실행 시간이나 CPU 명령 수가 아닙니다.</p></details>
 <details><summary>실제 계측 포함 전체 Java 소스</summary><pre>{evidence.source.join("\n")}</pre></details><p className="muted">이 화면은 고정 예제에서 연산 직후 reflection으로 읽은 OpenJDK 21 구현 상태와 키 호출 기록을 재생합니다. 라이브러리 내부 명령을 한 줄씩 디버깅하는 것은 아닙니다. 노드 ID는 정규화된 객체 식별자이며 주소가 아닙니다. JDK 구현 세부는 달라질 수 있습니다. AI 호출·점수 저장 없음.</p></section>;
}
