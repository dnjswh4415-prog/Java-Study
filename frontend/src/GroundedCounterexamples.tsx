import React,{useState} from "react";
import {api} from "./api";
type Question={id:string;sourceId:string;title:string;claim:string;evidence:string};
type Grade={id:string;correct:boolean;expected:string;reason:string;sourceUrl:string;practice:string};
const labels={SUPPORTED_BY_SUMMARY:"근거에 부합",CONTRADICTED:"근거와 모순",UNCERTAIN:"근거 부족"};
type Verdict=keyof typeof labels;
export function GroundedCounterexamples({domain,disabled}:{domain:string;disabled:boolean}){
 const [items,setItems]=useState<Question[]>([]),[started,setStarted]=useState(false),[index,setIndex]=useState(0),[choice,setChoice]=useState<Verdict|"">(""),[grades,setGrades]=useState<Grade[]>([]),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const current=items[index],grade=grades[index];
 async function start(){if(busy||disabled)return;setBusy(true);setError("");try{const q=await api<Question[]>("/grounded/counterexamples?domain="+encodeURIComponent(domain));setItems(q);setIndex(0);setGrades([]);setChoice("");setStarted(true);}catch(e){setError(e instanceof Error?e.message:"반례 불러오기 실패");}finally{setBusy(false);}}
 async function submit(){if(!current||!choice||grade||busy||disabled)return;setBusy(true);setError("");try{const result=await api<Grade>("/grounded/counterexamples/grade","POST",{id:current.id,verdict:choice});if(result.id!==current.id)throw new Error("문항 식별자 불일치");setGrades(prev=>[...prev,result]);}catch(e){setError(e instanceof Error?e.message:"채점 실패");}finally{setBusy(false);}}
 return <section className="card"><h3>AI 오답 구별 훈련</h3><p>편집된 예시 주장과 공식 문서 요약을 비교하세요. 실제 AI 출력이 아니며 AI 호출 없이 채점합니다. 점수는 이 문항들의 판단 결과일 뿐 자동 숙련도에는 반영하지 않습니다.</p>
 <button disabled={busy||disabled} onClick={start}>{started?"새 연습 시작":"반례 연습 시작"}</button>
 {error&&<p role="alert">{error}</p>}
 {started&&!items.length&&<p>이 분야의 등록된 반례가 없습니다.</p>}
 {current&&<><p>문항 {index+1}/{items.length} · 맞힌 수 {grades.filter(g=>g.correct).length}/{grades.length}</p><h4>{current.title}</h4><p><strong>예시 주장:</strong> {current.claim}</p><p><strong>제공된 요약:</strong> {current.evidence}</p>
 <fieldset disabled={busy||disabled||!!grade}><legend>요약에 비추어 주장 판단</legend>{(Object.keys(labels) as Verdict[]).map(v=><label key={v}><input type="radio" name="counterexample-verdict" checked={choice===v} onChange={()=>setChoice(v)}/>{labels[v]}</label>)}</fieldset>
 <button disabled={!choice||busy||disabled||!!grade} onClick={submit}>판단 제출</button>
 {grade&&<div role="status"><p>{grade.correct?"정답":"오답"} · {labels[grade.expected as Verdict]}</p><p>{grade.reason}</p><p>직접 검증: {grade.practice}</p><a href={grade.sourceUrl} target="_blank" rel="noreferrer">반례 공식 근거 ↗</a></div>}
 {grade&&index+1<items.length&&<button disabled={busy||disabled} onClick={()=>{setIndex(i=>i+1);setChoice("");}}>다음 반례</button>}
 {grade&&index+1===items.length&&<p>반례 연습 완료: {grades.filter(g=>g.correct).length}/{items.length}</p>}</>}
 </section>;
}
