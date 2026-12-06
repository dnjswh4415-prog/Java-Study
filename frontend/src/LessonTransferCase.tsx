import React,{useState} from "react";
import cases from "./lesson-transfer-cases.json";

export function LessonTransferCase({domain,unitId}:{domain:"JAVA"|"SPRING"|"MYSQL"|"H2";unitId:string}){
 const item=cases.find(c=>c.domain===domain&&c.id===unitId);
 const [prediction,setPrediction]=useState(""),[revealed,setRevealed]=useState(false);
 if(!item)return null;
 return <section className="depth-question">
  <h3>실무 적용 미니 사례</h3>
  <p>{item.scenario}</p>
  <label>예상 결과와 검증 방법 (임시)<textarea rows={3} maxLength={2000} value={prediction} onChange={e=>{setPrediction(e.target.value);setRevealed(false);}}/></label>
  <button disabled={!prediction.trim()} onClick={()=>setRevealed(v=>!v)}>{revealed?"사례 해설 닫기":"예측과 검증 기준 비교"}</button>
  {revealed&&<div className="notice"><h4>기대 결과</h4><p>{item.expected}</p><h4>검증 기준</h4><p>{item.check}</p></div>}
  <p className="muted">고정된 예시 조건에 대한 자기 점검입니다. 실제 실행 결과나 자동 채점 결과가 아니며 숙련도에 합산하지 않습니다.</p>
  <a href={"#/grounded/"+domain+"/"+encodeURIComponent(item.query)}>관련 공식 근거·실험 검색 준비 ↗</a>
 </section>;
}
