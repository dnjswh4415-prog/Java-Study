import React,{useState} from "react";
import {api} from "./api";
type Report={start:string;end:string;delayedRecall:{band:string;cards:number;good:number;goodPercent:number|null}[];mistakes:{questionId:number;prompt:string;currentCause:string;incorrect:number;attempts:number}[];assistance:{kind:string;firstAttempts:number;passed:number;timedAttempts:number;reportedMinutes:number|null;timedPassed:number}[];notice:string};
const names:Record<string,string>={"24H_TO_7D":"24시간 이상 ~ 7일 미만","7D_TO_30D":"7일 이상 ~ 30일 미만","30D_PLUS":"30일 이상",NO_AI_REPORTED:"AI 무도움 자기 기록",AI_REPORTED:"AI 도움 자기 기록",UNKNOWN:"도움 미기록",CONCEPT:"개념",CARELESS:"부주의",MISREAD:"문제 해석",OTHER:"기타",UNCLASSIFIED:"미분류"};
export function LearningEvidence({disabled}:{disabled:boolean}){
 const [days,setDays]=useState(28),[report,setReport]=useState<Report|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 async function load(){if(busy||disabled)return;setBusy(true);setReport(null);setError("");try{const v=await api<Report>("/learning-evidence?days="+days);if(!Array.isArray(v?.delayedRecall)||!Array.isArray(v.mistakes)||!Array.isArray(v.assistance))throw Error("학습 근거 응답 오류");setReport(v);}catch(e){setError(e instanceof Error?e.message:"학습 근거 조회 실패");}finally{setBusy(false);}}
 return <section className="card"><h3>장기 기억·독립 시험·반복 오답 분석</h3><label>심화 분석 기간 <select value={days} disabled={busy||disabled} onChange={e=>{setDays(Number(e.target.value));setReport(null);setError("");}}>{[7,14,28].map(d=><option key={d} value={d}>{d}일</option>)}</select></label><button disabled={busy||disabled} onClick={load}>학습 근거 분석 조회</button>{error&&<p role="alert">{error}</p>}{report&&<>
 <p>{report.start} ~ {report.end}</p><h4>실제 평가 간격별 인출 자기평가</h4>{report.delayedRecall.map(b=><p key={b.band}>{names[b.band]} · {b.cards?b.good+"/"+b.cards+" GOOD ("+b.goodPercent?.toFixed(1)+"%)":"관찰 없음 · 미측정"}</p>)}
 <h4>반복 오답 · 현재 메모 분류</h4>{report.mistakes.length?report.mistakes.slice(0,20).map(m=><p key={m.questionId}><a href={"/index.html?practice="+m.questionId}>{m.prompt}</a> · {names[m.currentCause]||m.currentCause} · 오답 {m.incorrect}/{m.attempts}회 {m.incorrect>=2?"· 반복":""}</p>):<p>기간 내 객관식 오답 기록 없음</p>}
 <h4>백지 코딩 현행 버전 첫 제출 · 자기 보고 기준</h4>{report.assistance.map(a=><p key={a.kind}>{names[a.kind]} · {a.firstAttempts?a.passed+"/"+a.firstAttempts+" 전체 통과":"관찰 없음"} · 시간 기록 {a.timedAttempts}건 {a.reportedMinutes===null?"· 미측정":"· 합계 "+a.reportedMinutes+"분 · 그중 통과 "+a.timedPassed+"건"}</p>)}
 <p><a href="#/blank-exam">독립 응용 시험 열기</a> · <a href="#/retention">누적 인출 시험 열기</a></p><p className="muted">{report.notice}</p></>}
 </section>;
}
