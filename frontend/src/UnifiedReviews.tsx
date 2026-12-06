import React,{useEffect,useState} from "react";
import {api} from "./api";
type Entry={type:string;id:string;title:string;href:string;dueAt:string;due:boolean;attempts:number;note:string};
const labels:Record<string,string>={PRACTICE:"객관식",RECALL:"인출",CODING:"Java/H2 코딩",SPRING:"Spring 예측",MYSQL:"MySQL 실제 채점",RETENTION:"장기 인출 자기평가",INTERVIEW:"기술 면접 자기평가",SPRING_PROJECT:"Spring 실전 계약"};
export function UnifiedReviews(){
 const [rows,setRows]=useState<Entry[]|null>(null),[error,setError]=useState(false),[filter,setFilter]=useState("ALL"),[dueOnly,setDueOnly]=useState(false);
 useEffect(()=>{let active=true;api<Entry[]>("/unified-reviews").then(v=>{if(active)setRows(v);}).catch(()=>{if(active)setError(true);});return()=>{active=false;};},[]);
 const shown=rows?.filter(r=>(filter==="ALL"||r.type===filter)&&(!dueOnly||r.due));
 return <div className="insights"><h1>통합 복습 기록</h1><p><a className="button" href="#/retention">누적 인출 시험 →</a></p><p>기존 객관식·인출·코딩 일정과 Spring 예측 및 MySQL 제출의 복습일을 함께 확인합니다. 서로 다른 평가 결과는 하나의 점수로 합치지 않습니다.</p>
 <p className="notice">Spring/MySQL은 현재 단원 버전의 실제 제출에서 오답 1일, 성공 2일 뒤를 추천합니다. 기한 전 반복 성공은 복습일을 늦추지 않습니다. 로컬 서버 날짜 기준입니다.</p>
 {error&&<p role="alert">복습 기록 조회 실패. 기록이 없다고 판단하지 않습니다.</p>}{!rows&&!error&&<p role="status">복습 기록 조회 중…</p>}
 {rows&&<><div className="insight-filters"><label>복습 유형 <select value={filter} onChange={e=>setFilter(e.target.value)}><option value="ALL">전체</option>{Object.entries(labels).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></label><label><input type="checkbox" checked={dueOnly} onChange={e=>setDueOnly(e.target.checked)}/> 기한 도래만</label></div>
 {shown?.length===0&&<p>해당 일정이 없습니다.</p>}{shown?.map(r=><a className="card task-row" key={r.type+":"+r.id} href={r.href}><div><small>{labels[r.type]} · {r.due?"복습할 시간":"예정"}</small><h2>{r.title}</h2><p>{r.note} · 기록 {r.attempts}회</p></div><span>{r.dueAt.slice(0,10)} →</span></a>)}</>}
 </div>;
}
