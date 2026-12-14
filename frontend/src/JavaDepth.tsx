import {ParameterTrace} from "./ParameterTrace";
import {CaptureTrace} from "./CaptureTrace";
import {CounterTrace} from "./CounterTrace";
import {StreamTrace} from "./StreamTrace";
import React,{useState} from "react";
import {LessonTransferCase} from "./LessonTransferCase";
import {UnitVisualConcepts} from "./VisualConcept";
import {JavaExecutionTrace} from "./JavaExecutionTrace";
import {ConstructorTrace} from "./ConstructorTrace";
import {ControlFlowTrace} from "./ControlFlowTrace";
import {CollectionTrace} from "./CollectionTrace";
import depth from "./java-depth.json";
export function JavaDepth({lessonId,sourceUrl}:{lessonId:string;sourceUrl:string}){
 const unit=depth.find(d=>d.id===lessonId);
 const [shown,setShown]=useState<Record<number,boolean>>({}),[responses,setResponses]=useState<Record<number,string>>({});
 if(!unit)return null;
 return <section className="card java-depth"><p className="eyebrow">교재 심화 · Java 21</p><h2>동작 원리부터 새로운 요구사항까지</h2><h3>{unit.title}</h3><p>{unit.mechanism}</p><h3>선택 기준과 실무 적용</h3><p>{unit.choice}</p><h3>실행 결과 먼저 예측하기</h3><p>아래 코드는 java.util, java.util.concurrent, java.util.concurrent.atomic, java.util.function, java.math, java.io 패키지를 필요한 만큼 import한 main 내부 코드입니다. CI에서 Java 21로 실행 결과를 검증합니다.</p><pre>{unit.code}</pre><UnitVisualConcepts key={"visual-"+lessonId} domain="JAVA" unitId={lessonId}/>{lessonId==="deep-dispatch"&&<JavaExecutionTrace/>}{["deep-dispatch","deep-references","advanced-jvm"].includes(lessonId)&&<ConstructorTrace/>}{lessonId==="deep-references"&&<ParameterTrace/>}<details><summary>내 예측 후 실행 결과 보기</summary><pre>{unit.expected}</pre></details><h3>난이도별 직접 설명</h3>{unit.questions.map((q,i)=><article key={q.level} className="depth-question"><h4>{q.level}</h4><p>{q.prompt}</p><label htmlFor={"depth-response-"+i}>내 답변 (임시)</label><textarea id={"depth-response-"+i} rows={3} maxLength={2000} value={responses[i]||""} onChange={e=>{setResponses(old=>({...old,[i]:e.target.value}));setShown(old=>({...old,[i]:false}));}}/><button disabled={!responses[i]?.trim()} onClick={()=>setShown(old=>({...old,[i]:!old[i]}))}>{shown[i]?"참고 설명 닫기":"내 답변과 참고 설명 비교"}</button>{shown[i]&&<p className="notice">{q.answer}</p>}</article>)}{["deep-flow","parse-exception","deep-checked","deep-exception-boundaries"].includes(lessonId)&&<ControlFlowTrace/>}{["list-filter","deep-equality","deep-collections","advanced-hashmap"].includes(lessonId)&&<CollectionTrace key={lessonId}/>}{lessonId==="advanced-stream"&&<StreamTrace/>}{lessonId==="advanced-concurrency"&&<CounterTrace/>}{lessonId==="advanced-functional"&&<CaptureTrace/>}<LessonTransferCase key={"transfer-"+lessonId} domain="JAVA" unitId={lessonId}/><p className="muted">위 답변은 현재 화면의 자기 점검용입니다. 자동 채점하거나 숙련도 점수로 저장하지 않습니다.</p><a href={sourceUrl} target="_blank" rel="noreferrer">기준 단원의 Java 21 공식 근거 ↗</a></section>;
}
