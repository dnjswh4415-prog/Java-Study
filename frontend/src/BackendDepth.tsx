import React,{useState} from "react";
import depth from "./backend-depth.json";
export function BackendDepth({domain,unitId,sourceUrl,verifyText}:{domain:"SPRING"|"MYSQL"|"H2";unitId:string;sourceUrl:string;verifyText:string}){
 const unit=depth.find(d=>d.domain===domain&&d.id===unitId);
 const [answers,setAnswers]=useState<Record<number,string>>({}),[shown,setShown]=useState<Record<number,boolean>>({});
 if(!unit)return null;
 return <section className="card java-depth"><p className="eyebrow">교재 심화 · {domain==="SPRING"?"Spring Boot 3.5 / Framework 6.2":domain==="MYSQL"?"MySQL 8.4":"H2 SQL"}</p><h2>실무 판단과 반례 검증</h2><h3>{unit.title}</h3><p>{unit.mechanism}</p><h3>선택 이유와 대안</h3><p>{unit.choice}</p><h3>기존 실습을 활용한 확인</h3><p>{unit.experiment}</p><p className="muted">{verifyText} · 결과를 예상한 뒤 아래 기존 단원 실습을 실행하세요. 이 설명 문항 자체는 자동 채점되지 않습니다.</p>{unit.questions.map((q,i)=><article key={q.level} className="depth-question"><h4>{q.level}</h4><p>{q.prompt}</p><label htmlFor={"backend-depth-"+i}>내 답변 (임시)</label><textarea id={"backend-depth-"+i} rows={3} maxLength={2000} value={answers[i]||""} onChange={e=>{setAnswers(a=>({...a,[i]:e.target.value}));setShown(s=>({...s,[i]:false}));}}/><button disabled={!answers[i]?.trim()} onClick={()=>setShown(s=>({...s,[i]:!s[i]}))}>{shown[i]?"참고 설명 닫기":"내 답변과 참고 설명 비교"}</button>{shown[i]&&<p className="notice">{q.answer}</p>}</article>)}<p className="muted">자기 점검용 임시 답변으로 숙련도와 복습 점수를 변경하지 않습니다.</p><a href={sourceUrl} target="_blank" rel="noreferrer">기준 단원 공식 문서 ↗</a></section>;
}
