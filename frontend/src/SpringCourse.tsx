import {PropagationTrace} from "./PropagationTrace";
import {RenameDiagnosis} from "./RenameDiagnosis";
import {BeanTrace} from "./BeanTrace";
import {ReservationTrace} from "./ReservationTrace";
import React,{useEffect,useState} from "react";
import {api} from "./api";
import {BackendDepth} from "./BackendDepth";
import {UnitVisualConcepts} from "./VisualConcept";
type Attempt={choice:number;correct:boolean;attempts:number;explanation:string};
type Unit={id:string;title:string;whyLearn:string;whyUse:string;mechanism:string;code:string;application:string;aiEra:string;pitfall:string;prompt:string;options:string[];exercise:string;verify:string;sourceUrl:string;revision:string;read:boolean;latest:Attempt|null};
export function SpringCourse({unitId}:{unitId?:string}){
 const [units,setUnits]=useState<Unit[]|null>(null),[error,setError]=useState(""),[busy,setBusy]=useState(false),[choice,setChoice]=useState<number|null>(null),[retry,setRetry]=useState(0);
 useEffect(()=>{let active=true;setError("");setUnits(null);api<Unit[]>("/spring-course").then(v=>{if(active)setUnits(v);}).catch(()=>{if(active)setError("Spring 학습 자료 조회 실패. 다시 시도하세요.");});return()=>{active=false;};},[retry]);
 const unit=units?.find(u=>u.id===unitId);
 async function answer(){
  if(!unit||choice===null||busy)return;setBusy(true);setError("");
  try{const latest=await api<Attempt>("/spring-course/"+unit.id+"/answer","POST",{choice,revision:unit.revision});
   setUnits(old=>old?.map(u=>u.id===unit.id?{...u,latest}:u)||null);}
  catch{setError("답안 저장 실패. 기록으로 반영되지 않았습니다. 다시 시도하세요.");}finally{setBusy(false);}
 }
 async function mark(){
  if(!unit||busy)return;setBusy(true);setError("");try{await api("/spring-course/"+unit.id+"/read","PUT");setUnits(old=>old?.map(u=>u.id===unit.id?{...u,read:true}:u)||null);}
  catch{setError("읽기 표시 저장 실패.");}finally{setBusy(false);}
 }
 const index=units?.findIndex(u=>u.id===unitId)??-1;
 return <div className="spring-course">
 <div className="page-heading"><p className="eyebrow">Java 21 · Spring Boot 3.5.12 · 실제 프로젝트 실습</p><h1>{unit?unit.title:"Spring Boot 전문 학습실"}</h1>
 <p>왜 배우는지, 왜 사용하는지, 실제 백엔드와 AI 시대의 코드 검증으로 이어지는 과정입니다.</p></div>
 {error&&<p role="alert" className="notice error">{error} <button disabled={busy} onClick={()=>setRetry(n=>n+1)}>다시 조회</button></p>}
 {!units&&!error&&<p role="status">Spring 학습 자료 불러오는 중…</p>}
 {units&&!unit&&unitId&&<p>해당 단원이 없습니다. <a href="#/spring">단원 목록 →</a></p>}
 {units&&!unitId&&<><div className="card spring-intro"><h2>실습 방법</h2><p>개념 읽기 → 결과 예측 → 직접 프로젝트 수정 → 테스트 → 자신의 말로 설명하기. 브라우저 예측 문제는 실제 코드 실행 점수가 아닙니다.</p>
 <p><a className="button" href="#/spring-project">Spring 실전 구현 과제 열기 →</a></p><pre>mvn -f labs/spring-boot-course/pom.xml test</pre><p>저장소를 IntelliJ에서 열고 해당 실습 프로젝트를 수정하세요. 테스트는 이미 통과하도록 작성된 기준 프로젝트입니다. 복사본에서 의도적으로 오류를 만들고 고쳐 보세요. H2 실습이며 MySQL은 별도 과정입니다.</p><p>읽기 {units.filter(u=>u.read).length}/{units.length} · 예측 시도 {units.filter(u=>u.latest).length}/{units.length} 단원</p></div>
 <div className="lesson-grid">{units.map(u=><a className="card lesson-card" key={u.id} href={"#/spring/"+u.id}><h2>{u.title}</h2><p>{u.whyLearn}</p><small>{u.read?"읽기 표시 · ":""}{u.latest?(u.latest.correct?"최근 예측 정답":"최근 예측 다시 확인"):"예측 미시도"} →</small></a>)}</div></>}
 {unit&&<><a href="#/spring">← 단원 목록</a><article className="reader spring-reader">
 {([["왜 배우나요?",unit.whyLearn],["왜 사용하고 언제 다른 방법을 선택하나요?",unit.whyUse],["동작 원리",unit.mechanism]] as [string,string][]).map(([title,body])=><section key={title}><h2>{title}</h2><p>{body}</p></section>)}
 <h2>코드로 이해하기</h2><pre>{unit.code}</pre><UnitVisualConcepts key={"visual-"+unit.id} domain="SPRING" unitId={unit.id}/>
 <h2>실무 백엔드에서는?</h2><p>{unit.application}</p><h2>AI 시대에는 어떻게 응용하고 검증하나요?</h2><p>{unit.aiEra}</p>
 <div className="notice warm"><strong>주의할 점</strong><p>{unit.pitfall}</p></div>
 {["boot","ioc"].includes(unit.id)&&<BeanTrace key={"beans-"+unit.id}/>}
 {["mvc","layers"].includes(unit.id)&&<p><a className="button" href="#/execution-trace/http">예약 요청을 컨트롤러부터 DB까지 추적하기 →</a></p>}
 {unit.id==="jpa"&&<RenameDiagnosis/>}
 {["jpa","transaction"].includes(unit.id)&&<ReservationTrace key={"reservation-"+unit.id}/>}
 {unit.id==="transaction"&&<PropagationTrace/>}
 <BackendDepth key={unit.id} domain="SPRING" unitId={unit.id} sourceUrl={unit.sourceUrl} verifyText={"기존 Spring 실습: "+unit.verify}/>
 <section className="card"><h2>결과를 먼저 예측해 보세요</h2><p>{unit.prompt}</p><fieldset disabled={busy}><legend>하나를 선택하세요</legend>{unit.options.map((v,i)=><label key={i}><input type="radio" name="spring-prediction" checked={choice===i} onChange={()=>setChoice(i)}/> {v}</label>)}</fieldset>
 <button disabled={choice===null||busy} onClick={answer}>예측 제출 및 해설 보기</button>
 {unit.latest&&<div className="notice" aria-live="polite"><strong>{unit.latest.correct?"최근 예측 정답":"최근 예측 다시 확인"} · {unit.latest.attempts}회 시도</strong><p>최근 선택: {unit.options[unit.latest.choice]}</p><p>{unit.latest.explanation}</p><small>같은 질문을 다시 맞히는 것은 숙련도 증명이 아닙니다.</small></div>}</section>
 <section className="card"><h2>실제 Spring 프로젝트에서 검증</h2><p>{unit.exercise}</p><p><a href="#/spring-project">여러 파일을 직접 구현하고 계약 테스트하기 →</a></p><pre>{"mvn -f labs/spring-boot-course/pom.xml -Dtest="+unit.verify+" test"}</pre><p>이 명령은 로컬 기준 프로젝트의 JUnit 테스트를 실행합니다. 브라우저에서는 임의 코드를 실행하지 않습니다.</p></section>
 <p><a href={unit.sourceUrl} target="_blank" rel="noreferrer">Spring 공식 문서 ↗</a></p>
 <div className="actions"><button disabled={busy||unit.read} onClick={mark}>{unit.read?"읽기 표시 완료":"읽었다고 표시"}</button>{units&&index+1<units.length&&<a className="button" href={"#/spring/"+units[index+1].id}>다음 단원 →</a>}</div>
 </article></>}
 </div>;
}
