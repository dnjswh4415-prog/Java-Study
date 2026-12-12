import React,{useState,useId} from "react";
import {scenesForUnit,sceneForCase,type Scene,type State} from "./visualConcepts";
function StateColumn({title,code,states}:{title:string;code:string;states:State[]}){
 return <section className="visual-concept-column"><h4>{title}</h4><pre>{code}</pre><dl>{states.map(v=><div className="visual-concept-state" key={v.label}><dt>{v.label}</dt><dd>{v.value}</dd></div>)}</dl></section>;
}
export function VisualConcept({scene,caseStatus}:{scene:Scene;caseStatus?:string}){
 const [step,setStep]=useState(0),[choice,setChoice]=useState<number|null>(null),[checked,setChecked]=useState(false);
 const id=useId(),frame=scene.frames[step],isolation=scene.id==="isolation";
 return <section className="visual-concept" aria-label={scene.title}>
 <p className="eyebrow">시각적 개념 실험 · 고정 예시</p><h3>{scene.title}</h3>
 {caseStatus&&<p className="visual-concept-note"><strong>선택한 실제 계약 상태: {caseStatus}</strong> · 관련 개념의 예시이며 제출 코드의 실행 경로나 실패 원인을 확정한 결과가 아닙니다.</p>}
 <p><strong>왜 쓰나요?</strong> {scene.why}</p><p><strong>실무에서 언제?</strong> {scene.when}</p>
 <fieldset className="visual-concept-predict"><legend>결과 먼저 예측하기</legend><p>{scene.question}</p>
 {scene.options.map((o,i)=><label key={o}><input type="radio" name={id} checked={choice===i} onChange={()=>{setChoice(i);setChecked(false);}}/> {o}</label>)}
 <button disabled={choice===null} onClick={()=>setChecked(true)}>예측 확인</button>
 {checked&&<p role="status"><strong>{choice===scene.correct?"예측 일치":"다시 생각해 보세요"}</strong> · {scene.reason}</p>}</fieldset>
 <div className="visual-concept-controls"><button disabled={step===0} onClick={()=>setStep(v=>v-1)}>이전 동작</button><span>단계 {step+1}/{scene.frames.length}</span><button disabled={step===scene.frames.length-1} onClick={()=>setStep(v=>v+1)}>다음 동작</button><button onClick={()=>{setStep(0);setChoice(null);setChecked(false);}}>실험 초기화</button></div>
 <progress value={step+1} max={scene.frames.length} aria-label="개념 실험 진행 단계"/>
 <h4 aria-live="polite">{frame.event}</h4>
 <div className="visual-concept-grid"><StateColumn title={isolation?"READ COMMITTED":"문제가 생기는 방식"} code={scene.wrongCode} states={frame.wrong}/><StateColumn title={isolation?"REPEATABLE READ":"개선 방식"} code={scene.rightCode} states={frame.right}/></div>
 <p className="visual-concept-note">{frame.explain}</p>
 <details><summary>새로운 상황에 응용하기 · 실제 검증 방법</summary><p><strong>응용 질문:</strong> {scene.transfer}</p><p><strong>직접 검증:</strong> {scene.verify}</p></details>
 <p className="muted">설명용 단계 시뮬레이션 및 코드 일부입니다. 실제 실행 결과나 자동 채점 점수가 아니며, AI 호출·기록 저장·코드 변경을 하지 않습니다.</p>
 </section>;
}
export function UnitVisualConcepts({domain,unitId}:{domain:string;unitId:string}){
 const items=scenesForUnit(domain,unitId);
 if(!items.length)return null;
 return <section className="card visual-concept-library"><h2>코드가 왜 필요한지 눈으로 확인하기</h2>{items.map(scene=><details key={scene.id}><summary>{scene.title} · 단계별 비교 열기</summary><VisualConcept scene={scene}/></details>)}</section>;
}
export function CaseVisualConcept({caseId,status}:{caseId:string;status:string}){
 const scene=sceneForCase(caseId);
 if(!scene||!["FAIL","ERROR"].includes(status))return null;
 return <details className="visual-concept-library"><summary>관련 개념 시각화 · {scene.title}</summary><VisualConcept key={caseId} scene={scene} caseStatus={status}/></details>;
}
