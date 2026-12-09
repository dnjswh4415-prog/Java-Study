import React,{useState} from "react";
import {api} from "./api";
type Stage={id:string;title:string;challengeId:string;revision:string;engine:string;total:number;instruction:string};
type Event={id:number;stage:number;attemptId:string;sourceHash:string;acceptedAt:string;challengeId:string;revision:string;engine:string;passed:number;total:number};
type Candidate={attemptId:string;status:string;passed:number;total:number;at:string;sourceHash:string;fullPass:boolean;sameCode:boolean};
type View={id:string;revision:string;status:string;stage:number;checkpoint:number;enteredAt:string;stages:Stage[];current:Stage|null;href:string|null;baseline:Event|null;candidates:Candidate[];replacements:Candidate[];events:Event[];notice:string};
type Summary={id:string;revision:string;status:string;stage:number;startedAt:string};
const statusNames:Record<string,string>={ACTIVE:"진행 중",COMPLETE:"완료",ABANDONED:"중단"};
export function ProgressiveProject(){
 const [session,setSession]=useState<View|null>(null),[history,setHistory]=useState<Summary[]|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState(""),[confirm,setConfirm]=useState(false);
 async function refreshHistory(){setHistory(await api<Summary[]>("/progressive-project"));}
 function show(v:View){if(!v||!Array.isArray(v.stages)||!Array.isArray(v.events))throw Error("프로젝트 응답 형식 오류");setSession(v);setConfirm(false);}
 async function act(fn:()=>Promise<void>){if(busy)return;setBusy(true);setError("");try{await fn();}catch(e){setError(e instanceof Error?e.message:"요청 실패");}finally{setBusy(false);}}
 async function accept(c:Candidate,replaceH2:boolean){if(!session)return;show(await api<View>("/progressive-project/"+session.id+"/accept","POST",{stage:session.stage,checkpoint:session.checkpoint,attemptId:c.attemptId,replaceH2}));await refreshHistory();}
 return <section className="card"><h1>연속 실전 백엔드 프로젝트</h1><p>예약 API V1에서 좌석 취소 요구사항 V2로 전환하는 훈련입니다. 각 버전은 H2와 MySQL에서 같은 세 파일을 검증합니다. 기존 과제와 기록을 재사용하며 자동 채점이나 AI 호출은 하지 않습니다.</p>
 <div className="actions"><button disabled={busy} onClick={()=>act(async()=>{show(await api<View>("/progressive-project","POST"));await refreshHistory();})}>연속 프로젝트 시작 / 이어가기</button><button disabled={busy} onClick={()=>act(refreshHistory)}>프로젝트 이력 조회</button><a href="#/home">홈으로</a></div>
 {error&&<p role="alert">{error}</p>}
 {history&&<label>저장된 프로젝트 <select disabled={busy} value={session?.id||""} onChange={e=>{const id=e.target.value;if(id)act(async()=>show(await api<View>("/progressive-project/"+id)));}}><option value="">선택</option>{history.map(h=><option key={h.id} value={h.id}>{h.startedAt.slice(0,16)} · {statusNames[h.status]} · {h.stage}/4</option>)}</select></label>}
 {session&&<><h2>{statusNames[session.status]} · {session.stage}/4 프로젝트 단계</h2><progress max={4} value={session.stage} aria-label="연속 프로젝트 진행률"/><ol>{session.stages.map((s,i)=><li key={s.id}>{s.title} · {i<session.stage?"조건 충족":session.stage===i&&session.status==="ACTIVE"?"현재":"미진행"}</li>)}</ol>
 {session.current&&<article className="card"><h3>{session.current.title}</h3><p>{session.current.instruction}</p><p>전체 계약 {session.current.total}개 · {session.current.engine} · {session.current.revision}</p>{session.href&&<a href={session.href}>현재 구현 학습실 열기 →</a>}
 {session.baseline&&<div className="notice"><p>H2 기준 코드 SHA-256: <code style={{overflowWrap:"anywhere"}}>{session.baseline.sourceHash}</code></p><a href={"#/spring-project/"+session.baseline.challengeId+"/H2/"+session.baseline.attemptId}>변경 코드 H2 재검증 →</a><p>MySQL에서 코드를 수정했다면 먼저 H2 전체 테스트를 다시 통과한 뒤 기준을 갱신하세요.</p></div>}
 <p><button disabled={busy} onClick={()=>act(async()=>show(await api<View>("/progressive-project/"+session.id)))}>현재 단계 제출 기록 조회</button></p>
 <h4>현재 단계 이후 제출 결과</h4>{session.candidates.length===0?<p>해당 버전 및 DB의 새 전체 제출 기록이 없습니다.</p>:session.candidates.map(c=><div key={c.attemptId} className="notice"><p>{c.at.slice(0,19)} · {c.passed}/{c.total} · {c.status}{session.baseline?" · "+(c.sameCode?"동일 코드":"기준 코드 불일치"):""}</p><button disabled={busy||!c.fullPass||!c.sameCode} onClick={()=>act(()=>accept(c,false))}>이 전체 제출을 단계 근거로 채택</button></div>)}
 {session.baseline&&<><h4>변경된 H2 기준 갱신</h4>{session.replacements.length?session.replacements.map(c=><div key={c.attemptId}><p>{c.at.slice(0,19)} · H2 {c.passed}/{c.total}</p><button disabled={busy||!c.fullPass} onClick={()=>act(()=>accept(c,true))}>새 H2 기준 채택 · MySQL 다시 검증</button></div>):<p>새 H2 전체 제출 없음</p>}</>}
 </article>}
 {session.status==="COMPLETE"&&<p role="status">두 요구사항 버전에서 각각 동일 코드로 H2/MySQL 전체 계약을 통과한 기록이 저장되었습니다.</p>}
 <details><summary>채택한 코드 이력 ({session.events.length}건)</summary>{session.events.map(e=><div className="notice" key={e.id}><p>{e.stage+1}단계 · {e.engine} · {e.passed}/{e.total} · {e.acceptedAt.slice(0,19)}</p><p style={{overflowWrap:"anywhere"}}>SHA-256 {e.sourceHash}</p><a href={"#/spring-project/"+e.challengeId+"/"+e.engine+"/"+e.attemptId}>채택한 제출 코드 선택 화면 →</a></div>)}</details>
 {session.status==="ACTIVE"&&<><label><input type="checkbox" checked={confirm} onChange={e=>setConfirm(e.target.checked)} disabled={busy}/>현재 세션을 중단하고 이력을 보존합니다.</label><button disabled={!confirm||busy} onClick={()=>act(async()=>{show(await api<View>("/progressive-project/"+session.id+"/abandon","POST",{stage:session.stage,checkpoint:session.checkpoint}));await refreshHistory();})}>중단 확정</button></>}
 <p className="muted">{session.notice}</p></>}
 </section>;
}
