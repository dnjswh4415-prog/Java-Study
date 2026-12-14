import React,{useState} from "react";
import {api} from "./api";
type Mode={mode:string;previousAttempts:number;recentAttempts:number;previousItems:number;recentItems:number;pairedItems:number;beforePass:number;afterPass:number;improved:number;regressed:number;changePercentagePoints:number|null};
type TransferComparison={
 attempts:number;priorTraining:number;priorOtherEngine:number;latestPassed:number;latestTotal:number;
 latestAt:string;latestVerified:boolean;comparable:boolean;fixed:string[];regressed:string[];remaining:string[];
};
type Exam={mode:string;item:string;passed:number;total:number;at:string;comparison?:TransferComparison|null};
type Report={previousStart:string;previousEnd:string;recentStart:string;recentEnd:string;days:number;modes:Mode[];firstExams:Exam[];notice:string};
const labels:Record<string,string>={JAVA_CODING:"Java 코딩",H2_CODING:"H2 코딩",SPRING_PREDICTION:"Spring 예측",MYSQL_EXECUTION:"MySQL 실행",RETENTION_SELF:"인출 자기평가",RETENTION_AI_ASSISTED:"인출 AI 보조 평가",PROJECT_H2:"Spring 실전 · H2",PROJECT_MYSQL:"Spring 실전 · MySQL",BLANK_EXAM:"백지 코딩 시험",INDEPENDENT_H2:"독립 응용 · H2",INDEPENDENT_MYSQL:"독립 응용 · MySQL"};
function ExamEvidence({exam}:{exam:Exam}){
 const c=exam.comparison;
 const title=exam.item==="bundle-reservation"?"두 상품 묶음 예약 API":exam.item==="seat-cancellation"?"좌석 취소":exam.item;
 const first=<p>{labels[exam.mode]||exam.mode} · {title} · {exam.passed}/{exam.total} · {exam.at.slice(0,10)}</p>;
 if(!c)return first;
 const engine=exam.mode==="INDEPENDENT_MYSQL"?"MYSQL":"H2";
 const priority=c.regressed[0]??c.remaining[0];
 return <article className="card" aria-label={title+" "+engine+" 제출 비교"}>
   {first}
   <p>첫 개별 제출 전 같은 버전의 연속 훈련 {c.priorTraining}건 · 다른 DB의 개별 제출 {c.priorOtherEngine}건</p>
   <p>이 DB의 개별 제출 {c.attempts}건 · 최근 {c.latestPassed}/{c.latestTotal}{!c.latestVerified&&" (항목 상세 미확인)"} · {c.latestAt.slice(0,10)}</p>
   {c.comparable?<ul>
     <li>처음 실패하고 최근 통과한 항목 · {c.fixed.join(", ")||"없음"}</li>
     <li>처음 통과하고 최근 실패한 항목 · {c.regressed.join(", ")||"없음"}</li>
   </ul>:<p>{c.attempts===1?"아직 비교할 두 번째 제출이 없습니다.":"저장된 계약 상세가 불완전해 항목별 비교를 보류했습니다."}</p>}
   {priority&&<p>먼저 확인할 항목 · {priority}. 실패 직전의 입력과 기대한 DB 상태를 적고 같은 조건으로 재검증하세요.</p>}
   {c.latestVerified&&c.latestPassed===c.latestTotal&&<p>현재 계약 범위에서 모두 통과했습니다. 요구사항을 하나 바꾸고 기존 테스트가 그 차이를 잡는지 확인해 보세요.</p>}
   <a href={"#/spring-project/"+exam.item+"/"+engine}>같은 과제와 DB로 이동</a>
 </article>;
}
export function LearningOutcomes({disabled}:{disabled:boolean}){
 const [days,setDays]=useState(7),[report,setReport]=useState<Report|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 async function load(){if(busy||disabled)return;setBusy(true);setReport(null);setError("");try{const r=await api<Report>("/learning-outcomes?days="+days);if(!Array.isArray(r?.modes)||!Array.isArray(r.firstExams))throw Error("성과 응답 형식 오류");setReport(r);}catch(e){setError(e instanceof Error?e.message:"성과 조회 실패");}finally{setBusy(false);}}
 return <section className="card"><h3>학습 성과 비교 · 1주 / 2주 / 4주</h3><p>같은 버전의 동일 문항에서 두 기간의 마지막 결과를 비교합니다. 새로운 문항을 더 많이 풀었다고 실력이 증가했다고 단정하지 않습니다.</p><label>성과 비교 기간 <select value={days} disabled={busy||disabled} onChange={e=>{setDays(Number(e.target.value));setReport(null);setError("");}}>{[7,14,28].map(d=><option key={d} value={d}>{d}일</option>)}</select></label><button disabled={busy||disabled} onClick={load}>성과 비교 조회</button>
 {error&&<p role="alert">{error}</p>}{report&&<><p>이전 {report.previousStart} ~ {report.previousEnd} / 최근 {report.recentStart} ~ {report.recentEnd}</p>{report.modes.map(m=><article className="card" key={m.mode}><h4>{labels[m.mode]||m.mode}</h4><p>시도 {m.previousAttempts} → {m.recentAttempts}건 · 고유 문항 {m.previousItems} → {m.recentItems}개</p>{m.pairedItems>0?<><p>공통 문항 {m.pairedItems}개 · 기준 충족 {m.beforePass}/{m.pairedItems} → {m.afterPass}/{m.pairedItems}</p><p>변화 {m.changePercentagePoints===null?"미측정":m.changePercentagePoints.toFixed(1)+"%p"} · 개선 {m.improved}개 · 하락 {m.regressed}개</p></>:<p>공통 문항 없음 · 변화 미측정</p>}</article>)}<h4>현행 시험 버전의 첫 저장 결과</h4><p>기간 필터와 별도로 전체 기록을 봅니다. Spring 시험은 같은 과제·버전·DB의 첫 개별 제출과 최근 제출을 비교합니다. 기록만으로 외부 도움 여부나 처음 접한 문제인지는 알 수 없습니다.</p>{report.firstExams.length?report.firstExams.map(r=><ExamEvidence key={r.mode+":"+r.item} exam={r}/>):<p>아직 첫 시험 기록이 없습니다.</p>}<p className="muted">{report.notice}</p></>}
 </section>;
}
