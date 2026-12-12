import React,{useState} from "react";
import {api} from "./api";
type History={id:string;stage:number;revision:string;engine:string;status:string;passed:number;total:number;createdAt:string};
type Report={attemptId:string;anchor:string;asOf:string;windows:{day:number;start:string;endExclusive:string;status:string;firstSelfRatings:{cardId:string;nodeId:string;kind:string;rating:string;at:string}[]}[];firstStandaloneExams:{engine:string;passed:number;total:number;at:string}[];notice:string};
const labels:Record<string,string>={NOT_DUE:"아직 기한 전",DUE:"관찰 기간 진행 중",OBSERVED:"자기평가 기록 있음",MISSED:"미측정"};
export function CommerceFollowup({history}:{history:History[]}){
 const [id,setId]=useState(""),[report,setReport]=useState<Report|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const options=history.filter(h=>h.stage===5&&h.revision==="commerce-evolution-v5-r1"&&h.engine==="MYSQL"&&h.status==="PASS"&&h.passed===34&&h.total===34);
 async function load(){if(!id||busy)return;setBusy(true);setError("");setReport(null);try{setReport(await api<Report>("/commerce-evolution/followup/"+encodeURIComponent(id)));}catch{setError("V5 통과 기록 또는 지연 복습 기록 조회 실패");}finally{setBusy(false);}}
 return <section className="card"><h3>V5 이후 지연 복습 및 독립 구현 관찰</h3><p>선택한 MySQL 전체 통과 시각부터 1·3·7·14·28일 관찰 구간을 계산합니다. 각 기간의 관련 인출 문항 첫 자기평가만 사용하며, 미측정은 실패나 0점이 아닙니다.</p>
 <label>지연 복습 기준 제출 <select aria-label="지연 복습 기준 제출" disabled={busy} value={id} onChange={e=>{setId(e.target.value);setReport(null);setError("");}}><option value="">선택</option>{options.map(h=><option key={h.id} value={h.id}>{h.createdAt} · V5 MYSQL 34/34</option>)}</select></label>
 <button disabled={!id||busy} onClick={load}>지연 학습 기록 조회</button>
 {!options.length&&<p>선택할 V5 MySQL 전체 통과 기록이 없습니다.</p>}
 {error&&<p role="alert">{error}</p>}
 {report&&<><p>기준 {report.anchor} · 서버 관찰 {report.asOf}</p><ol>{report.windows.map(w=><li key={w.day}><strong>{w.day}일 · {labels[w.status]||w.status}</strong><p>{w.start} ~ {w.endExclusive} (끝 시각 제외)</p>{w.firstSelfRatings.map(x=><p key={x.cardId}>{x.cardId} · {x.kind==="TRANSFER"?"응용":"인출"} · {x.rating} · {x.at}</p>)}</li>)}</ol><h4>별도 독립 구현 최초 제출 기록</h4><p>좌석 취소 독립 과제의 DB별 최초 제출입니다. V5 기준 이전 기록도 표시하며, 새로운 문제를 처음 보았다는 보장은 없습니다.</p>{report.firstStandaloneExams.length?report.firstStandaloneExams.map(e=><p key={e.engine}>{e.engine} · {e.passed}/{e.total} · {e.at}</p>):<p>독립 과제 기록 없음</p>}<p>{report.notice}</p></>}
 <p><a href="#/retention">기존 누적 인출 시험 →</a> · <a href="#/spring-project">독립 실전 구현 →</a> · <a href="#/blank-exam">백지 코딩 시험 →</a></p></section>;
}
