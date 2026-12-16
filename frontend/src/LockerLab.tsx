import {useEffect, useRef, useState} from "react";
import {api} from "./api";
import "./LockerLab.css";

const labels={
  reference:"정상 구현", duplicate:"중복 입고 결함", missing:"없는 물품 출고 결함", collateral:"다른 물품까지 삭제되는 결함",
  create:"새 입고", repeat:"중복 입고", absent:"없는 물품 출고", reuse:"출고 후 재입고", caseSensitive:"대소문자 구분"
};
type Mode="JUNIT"|"API";
type Step={id:keyof typeof labels;status:"PASS"|"FAIL"|"ERROR";line:number|null};
type Report={status:"COMPLETE"|"BUILD_ERROR"|"UNSCORED";line:number|null;stages:Step[]};
const starter=`package com.example.reservation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LockerTest {
    @Test
    void deposit() {
        assertTrue(new Locker().put("A"));
    }
}`;

function Requirements({junit}:{junit:boolean}){
  return junit?<section className="card">
    <h2>정상 구현은 통과하고 결함은 잡아내는 테스트</h2>
    <p>새 Locker는 비어 있습니다. 비어 있지 않은 물품 ID로 동작을 검사하세요. A와 a는 서로 다른 물품입니다.</p>
    <div className="locker-flow">
      <div><code>boolean put(String id)</code><p>입고하면 true입니다. 이미 있으면 그대로 두고 false를 반환합니다.</p></div>
      <div><code>boolean take(String id)</code><p>출고하면 true이고 다시 입고할 수 있습니다. 없으면 그대로 두고 false를 반환합니다.</p></div>
      <div><code>int size()</code><p>현재 보관 중인 물품 수를 반환합니다.</p></div>
    </div>
    <p>JUnit 5 클래스 LockerTest 전체를 작성하세요. 일반 @Test 메서드 1~10개를 사용하고 이름은 영문자로 시작해 영문과 숫자로만 구성하세요.</p>
  </section>:<section className="card">
    <h2>독립 구현 · 보관함 API</h2>
    <p>Spring Boot의 @RestController 클래스 LockerController 전체를 작성하세요. 각 컨트롤러의 메모리에서 빈 상태로 시작합니다. ID는 영문자이며 대소문자를 구분합니다.</p>
    <div className="locker-flow">
      <div><code>PUT /lockers/{"{id}"}</code><p>입고 성공 201 · 이미 있으면 409</p></div>
      <div><code>DELETE /lockers/{"{id}"}</code><p>출고 성공 204 · 없으면 404</p></div>
      <div><code>GET /lockers/count</code><p>200과 함께 현재 보관 수를 정수로 응답합니다.</p></div>
    </div>
    <p>실패하면 보관 상태를 유지합니다. 출고한 ID를 다시 사용할 수 있어야 합니다. MockMvc로 요청과 응답을 검사합니다.</p>
  </section>;
}

function Walkthrough(){
  const [items,setItems]=useState<string[]>([]);
  const [request,setRequest]=useState<{id:string;put:boolean}|null>(null);
  const [prediction,setPrediction]=useState<boolean>();
  const present=request&&items.includes(request.id);
  const ok=request?.put?!present:!!present;
  const after=!request||!ok?items:request.put?[...items,request.id]:items.filter(id=>id!==request.id);
  const slots=(values:string[])=><div className="locker-slots">{["A","B"].map(id=>
    <span key={id} data-filled={values.includes(id)}>{values.includes(id)?id:"비어 있음"}</span>)}</div>;
  return <details className="card">
    <summary>그림으로 먼저 연습하기 · 반환값과 보관 상태</summary>
    <p>교육용 모의 실행입니다. 두 ID 중 하나를 골라 요청하고 반환값을 예측하세요. 실제 Java 코드는 실행하지 않습니다.</p>
    <strong>요청 전 · {items.length}개</strong>{slots(items)}
    {!request?<div className="locker-tools">{["A","B"].flatMap(id=>[true,false].map(put=>
      <button key={id+put} onClick={()=>setRequest({id,put})}>{id} {put?"입고":"출고"}</button>))}</div>:<>
      <p><code>box.{request.put?"put":"take"}("{request.id}")</code> 의 반환값은?</p>
      {prediction===undefined?<div className="locker-tools">{[true,false].map(v=>
        <button key={String(v)} onClick={()=>setPrediction(v)}>{String(v)}</button>)}</div>:<div aria-live="polite">
        <p>{prediction===ok?"예측 일치":"예측과 다릅니다"} · 반환값 {String(ok)} · {ok?(request.put?"새 물품을 넣었습니다.":"보관하던 물품을 꺼냈습니다."):present?"이미 있어 개수는 그대로입니다.":"꺼낼 물품이 없어 개수는 그대로입니다."}</p>
        <strong>요청 후 · {after.length}개</strong>{slots(after)}
        <button onClick={()=>{setItems(after);setRequest(null);setPrediction(undefined);}}>이 상태에서 다음 요청</button>
      </div>}
    </>}
    <button onClick={()=>{setItems([]);setRequest(null);setPrediction(undefined);}}>빈 상태로 초기화</button>
  </details>;
}

function LogPractice(){
  const [pick,setPick]=useState("");
  return <details className="locker-log">
    <summary>로그 읽기 연습 · 실패한 줄에서 출발하기</summary>
    <p>교육용 가상 로그입니다. 빈 보관함에 A를 한 번 넣은 뒤 아래 두 줄을 실행한 상황입니다.</p>
    <pre>{`LockerTest.java  12   assertEquals(1, box.size());
LockerTest.java  13   assertFalse(box.put("A"));

AssertionFailedError: expected: <false> but was: <true>
    at LockerTest.rejectRepeat(LockerTest.java:13)`}</pre>
    <p>이 로그만으로 확인할 수 있는 사실은 무엇인가요?</p>
    <div className="locker-tools">{["물품 수가 2가 됐다","두 번째 입고가 true를 반환했다","처음부터 물품이 없었다"].map((answer,i)=>
      <button key={answer} aria-pressed={pick===String(i)} onClick={()=>setPick(String(i))}>{answer}</button>)}</div>
    {pick&&<p role="status">{pick==="1"?"맞습니다. 13행은 반환값을 검사합니다. 실패한 요청 뒤 물품 수도 바뀌었는지 확인할 검증문을 추가해 보세요.":"13행에서 실제로 검사한 값과 12행이 실행된 순서를 다시 살펴보세요."}</p>}
  </details>;
}

const nextCheck={
  duplicate:"같은 ID를 다시 넣은 뒤 반환값과 개수를 검사해 보세요.",
  missing:"보관하지 않은 ID를 꺼낸 뒤 반환값과 기존 상태를 확인하세요.",
  collateral:"A와 B를 넣고 A만 꺼내세요. 개수가 1인지, B를 여전히 꺼낼 수 있는지도 검사해 보세요."
};

function Outcome({report,junit,jump}:{report:Report;junit:boolean;jump:(line:number)=>void}){
  const link=(line:number|null)=>line&&line>0?<button onClick={()=>jump(line)}>{line}행으로 이동</button>:null;
  if(report.status==="BUILD_ERROR")return <p>컴파일하지 못했습니다. 패키지와 클래스 이름, import와 문법을 확인하세요. {link(report.line)}</p>;
  if(report.status!=="COMPLETE"||!report.stages?.length)return <p>미채점 · 실행 환경과 제한을 확인하세요. JUnit은 실행 가능한 일반 테스트가 필요합니다.</p>;
  const baseline=report.stages.find(s=>s.id==="reference");
  if(junit&&!baseline)return <p>정상 구현 결과가 없어 비교할 수 없습니다.</p>;
  const blocked=junit&&baseline?.status!=="PASS";
  const stages=blocked?[baseline!]:report.stages;
  const faults=stages.slice(1);
  if(junit&&!blocked){
    const order=["reference","duplicate","missing","collateral"];
    if(stages.length!==order.length||stages.some((s,i)=>s.id!==order[i]||!["PASS","FAIL","ERROR"].includes(s.status)))
      return <p>미채점 · 결함별 실행 결과가 불완전합니다. 다시 실행하세요.</p>;
  }
  return <>
    <h2>{blocked?"먼저 정상 구현에서 테스트를 고쳐 보세요":junit?"내 테스트가 발견한 결함":"MockMvc 계약별 실행 결과"}</h2>
    {junit&&<p>{blocked?"요구사항과 기대값을 대조하세요. 정상 구현을 통과해야 결함을 비교합니다.":"정상 구현에서 통과한 검증문이 결함 구현에서 실패하면 해당 차이를 잡아낸 것입니다."}</p>}
    {junit&&!blocked&&(faults.some(f=>f.status==="ERROR")
      ?<p>점수 보류 · 실행 오류를 먼저 수정하세요. 오류가 난 결함은 판정할 수 없습니다.</p>
      :<p><strong>결함 검출 {faults.filter(f=>f.status==="FAIL").length} / {faults.length}</strong> · 정상 구현은 점수에서 제외합니다.</p>)}
    <div className="locker-flow">{stages.map(s=>{
      const mutant=junit&&s.id!=="reference";
      const error=s.status==="ERROR";
      const ok=mutant?s.status==="FAIL":s.status==="PASS";
      const text=error?"실행 오류 · 미판정":mutant?(ok?"검증 실패 · 결함 발견":"테스트 통과 · 결함 놓침"):(ok?"통과":"검증 실패");
      return <div key={s.id} data-tone={ok?"ok":"review"}>
        <strong>{labels[s.id]}</strong><p>{text}</p>
        {mutant&&!error&&<small>{ok
          ? "1점 · "+(s.line?"검증 실패 위치":"검증 실패 위치 미확인")
          : "0점 · "+nextCheck[s.id as keyof typeof nextCheck]}</small>}
        {link(s.line)}
      </div>;
    })}</div>
    {junit&&<><p>매번 같은 결과를 내는 테스트를 사용하세요. 시간이나 난수로 인한 실패도 결함 발견으로 표시될 수 있습니다.</p><LogPractice/></>}
  </>;
}

export function LockerLab(){
  const [mode,setMode]=useState<Mode>("JUNIT");
  const [drafts,setDrafts]=useState({JUNIT:"",API:""});
  const [enabled,setEnabled]=useState<boolean>();
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState("");
  const [report,setReport]=useState<Report>();
  const editor=useRef<HTMLTextAreaElement>(null);
  const junit=mode==="JUNIT",code=drafts[mode],bytes=new TextEncoder().encode(code).length;
  useEffect(()=>{
    let alive=true;
    api<{enabled:boolean}>("/locker-lab").then(data=>{if(alive)setEnabled(data.enabled===true);})
      .catch(()=>{if(alive)setError("실행 환경을 확인하지 못했습니다. 화면을 다시 여세요.");});
    return ()=>{alive=false;};
  },[]);
  function clear(){setReport(undefined);if(enabled!==undefined)setError("");}
  function edit(next:string){setDrafts({...drafts,[mode]:next});clear();}
  function jump(line:number){
    const area=editor.current, lines=code.split("\n");
    if(!area||lines[line-1]===undefined)return;
    const start=lines.slice(0,line-1).reduce((p,l)=>p+l.length+1,0);
    area.focus();
    area.setSelectionRange(start,start+lines[line-1].length);
    area.scrollTop=Math.max(0,(line-3)*22);
  }
  async function run(){
    if(!enabled||busy||bytes>8000||!code.trim())return;
    clear();setBusy(true);
    try{setReport(await api<Report>("/locker-lab","POST",{mode,code}));}
    catch{setError("격리 실행을 완료하지 못했습니다. 코드는 유지됩니다. 채점 환경과 실행 중인 요청을 확인하세요.");}
    finally{setBusy(false);}
  }
  return <div className="locker-lab">
    <h1>보관함 테스트 실습실</h1>
    <div className="locker-tools">{(["JUNIT","API"] as const).map(m=>
      <button key={m} disabled={busy} aria-pressed={m===mode} onClick={()=>{if(mode!==m){setMode(m);clear();}}}>{m==="JUNIT"?"01  JUnit 테스트 작성":"02  Spring API 독립 구현"}</button>)}</div>
    <Requirements junit={junit}/>
    {junit&&<Walkthrough/>}
    <section className="card">
      <div className="locker-tools">
        <label htmlFor="locker-code">{junit?"LockerTest.java":"LockerController.java"}</label>
        {junit&&<button disabled={busy||!!code} onClick={()=>edit(starter)}>빈 편집기에 첫 테스트 넣기</button>}
      </div>
      <p>패키지 <code>com.example.reservation</code> · 화면을 떠나면 코드가 사라집니다.</p>
      <textarea id="locker-code" ref={editor} value={code} disabled={busy} onChange={e=>edit(e.target.value)} rows={13} wrap="off" spellCheck={false}/>
      <div className="locker-tools">
        <button className="primary" onClick={run} disabled={!enabled||busy||!code.trim()||bytes>8000}>{busy?"격리 실행 중…":junit?"JUnit 격리 실행":"API 격리 실행"}</button>
        <span>{bytes} / 8000 바이트</span>
        {bytes>8000&&<span role="alert">코드를 줄여 주세요.</span>}
      </div>
      {enabled===false&&<p>Spring 격리 실행이 꺼져 있습니다. 코드를 작성할 수 있지만 실행할 수 없습니다.</p>}
      <p>실행할 때만 코드를 로컬 격리 환경으로 보냅니다. {junit?"정상 구현과 결함 세 개를 새 컨테이너에서 각각 최대 90초씩, 총 360초까지 검사합니다.":"새 컨테이너에서 최대 90초 동안 검사합니다."} 시험 점수와 복습 기록에는 반영하지 않습니다.</p>
      {error&&<p role="alert">{error}</p>}
      <div aria-live="polite">{report&&<Outcome report={report} junit={junit} jump={jump}/>}</div>
    </section>
  </div>;
}
