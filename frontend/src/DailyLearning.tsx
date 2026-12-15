import React,{useEffect,useState} from "react";
import {api,type Lesson} from "./api";
import {LongTermCurriculum} from "./LongTermCurriculum";
import {CurriculumHistory} from "./CurriculumHistory";
import {LearningOutcomes} from "./LearningOutcomes";
import {LearningEvidence} from "./LearningEvidence";
import {nextDailyStep} from "./DailyCompanion";
type Step={id:string;kind:string;title:string;href:string;minutes:number;reason:string};
type Plan={day:string;minutes:number;targetId:string;targetTitle:string;learningStatus:string;steps:Step[]};
type Pool={pool:string;limit:number;used:number;remaining:number;reportedInputTokens:number;reportedOutputTokens:number;inputMeasuredCalls:number;outputMeasuredCalls:number};
type Dashboard={day:string;plan:Plan|null;marks:string[];targets:{id:string;title:string;domain:string;status:string}[];dueReviews:number;focusStats:{completedToday:number;plannedFocusMinutesToday:number;completedLast7Days:number;plannedFocusMinutesLast7Days:number};focusSession:{id:number;goal:string;state:string}|null;budgets:Pool[];activity:{day:string;markedSteps:number}[];notice:string};
export function DailyLearning({lessons,progress,progressFailed}:{lessons:Lesson[];progress:string[]|null;progressFailed:boolean}){
 const [data,setData]=useState<Dashboard|null>(null),[minutes,setMinutes]=useState(60),[target,setTarget]=useState(""),[busy,setBusy]=useState(false),[error,setError]=useState("");
 async function refresh(){const v=await api<Dashboard>("/daily-learning");if(!v||!Array.isArray(v.targets)||!Array.isArray(v.budgets)||!Array.isArray(v.marks)||!Array.isArray(v.activity)||!v.focusStats)throw Error("학습 계획 응답 형식 오류");setData(v);}
 useEffect(()=>{refresh().catch(()=>setError("오늘의 학습 계획을 조회하지 못했습니다."));},[]);
 async function action(fn?:()=>Promise<unknown>){if(busy)return;setBusy(true);setError("");try{if(fn)await fn();await refresh();}catch(e){setError(e instanceof Error?e.message:"요청 실패");}finally{setBusy(false);}}
 const [backupConsent,setBackupConsent]=useState(false),[backup,setBackup]=useState<{directory:string;bytes:number;sha256:string;notice:string}|null>(null);
 async function createBackup(){if(!backupConsent||busy)return;setBusy(true);setError("");try{setBackup(await api("/study-backup","POST",{consent:true}));setBackupConsent(false);}catch(e){setError(e instanceof Error?e.message:"백업 실패");}finally{setBusy(false);}}
 const plan=data?.plan;
 const next=plan?nextDailyStep(plan.steps,data?.marks||[]):undefined;
 const unread=progress?lessons.find(l=>!progress.includes(l.id)):undefined;
 const loading=(!data&&!error)||(!plan&&!progress&&!progressFailed);
 const unknown=!data||!plan&&!progress;
 const done=plan&&!next;
 const start=next?.href??(done?"#/insights":unread?"#/books/"+unread.id:"#/reviews-all");
 return <>
  <section className="start-panel">
    <div>
      {loading?<h1>오늘의 학습 확인 중…</h1>:unknown?<><h1>개념부터 살펴볼까요?</h1>
        <p>기록을 모두 확인하지 못했습니다. 원하는 단원을 직접 고를 수 있습니다.</p>
        <a className="start-action" href="#/books">개념서 열기 →</a></>:<>
      <span className="start-kicker">{next?`오늘의 계획 · ${next.kind} · ${next.minutes}분`:done?"오늘의 활동 체크 완료":unread?unread.topic+" 학습 · "+(lessons.indexOf(unread)+1)+"번째 단원":"복습"}</span>
      <h1>{next?.title??(done?"오늘의 학습을 돌아보세요":unread?.title??"기억나는지 확인해 보세요")}</h1>
      <p>{next?.reason??(done?"제출 결과와 다시 볼 개념을 확인하세요.":unread?.summary??"읽은 내용을 직접 떠올려 보세요.")}</p>
      <a className="start-action" href={start}>{next?"다음 학습 시작 →":done?"학습 결과 보기 →":unread?(progress?.length?"다음 개념 읽기 →":"첫 개념 읽기 →"):"복습 시작 →"}</a></>}
    </div>
    <svg className="start-art" viewBox="0 0 238 148" aria-hidden="true" fill="none">
      <rect x="27" y="21" width="169" height="111" rx="13" fill="#5262ac" transform="rotate(-8 27 21)"/>
      <rect x="44" y="19" width="169" height="111" rx="12" fill="#f3f6ff"/>
      <path d="M44 44H213" stroke="#cdd7ee"/>
      <g fill="#8294ce">{[59,69,79].map(x=><circle key={x} cx={x} cy="32" r="2.7"/>)}</g>
      <path d="m88 68-15 14 15 14m35-28 15 14-15 14m-23 6 12-41" stroke="#46589e" strokeWidth="6" strokeLinecap="round" strokeLinejoin="round"/>
      <circle cx="193" cy="111" r="27" fill="#83ebcc" stroke="#243365" strokeWidth="5"/>
      <path d="m183 111 7 7 13-15" stroke="#17433e" strokeWidth="5" strokeLinecap="round" strokeLinejoin="round"/>
    </svg>
  </section>
  <div className="start-choices">
    <a href="#/execution-trace"><span aria-hidden="true">▶</span>Java 실행 보기</a>
    <a href="#/execution-trace/http"><span aria-hidden="true">⇄</span>Spring 요청 추적</a>
    <a href="#/locker-lab"><span aria-hidden="true">✓</span>JUnit 실습</a>
    <a href="#/reviews-all"><span aria-hidden="true">↻</span>복습하기{data?.dueReviews? ` · ${data.dueReviews}건`:""}</a>
  </div>
  <section className="card daily-learning">
  <h2>오늘의 맞춤 학습 계획</h2>
  {!plan&&<p>시간과 목표를 고르면 복습부터 구현과 면접까지 순서를 정해 드립니다.</p>}
  {error&&<p role="alert">{error}</p>}
  {!data&&(error?<button onClick={()=>action()} disabled={busy}>학습 계획 다시 조회</button>:<p role="status">계획 확인 중…</p>)}
  {data&&<><p className="day-note">{data.day} · 복습 기한 {data.dueReviews}건</p>{!plan?<div className="plan-fields"><label>오늘 공부할 시간 <select value={minutes} disabled={busy} onChange={e=>setMinutes(Number(e.target.value))}>{[30,45,60,75,90,105,120].map(n=><option key={n} value={n}>{n}분</option>)}</select></label><label>학습 목표 <select aria-label="학습 목표" value={target} disabled={busy} onChange={e=>setTarget(e.target.value)}><option value="">취약 개념 자동 추천</option>{data.targets.map(t=><option key={t.id} value={t.id}>{t.domain} · {t.title}</option>)}</select></label><button disabled={busy} onClick={()=>action(()=>api("/daily-learning","POST",{minutes,target:target||null}))}>오늘의 계획 만들기</button></div>:<><h3>{plan.targetTitle} · {plan.minutes}분</h3><p>오늘의 활동 체크 {data.marks.length}/{plan.steps.length}</p><progress aria-label="오늘 활동 표시 진행률" max={plan.steps.length} value={data.marks.length}/><div className="daily-steps">{plan.steps.map((s,i)=><article key={s.id} className="card"><h4>{i+1}. {s.kind} · {s.minutes}분</h4><p>{s.title} — {s.reason}</p><a href={s.href}>학습하기 →</a><label><input type="checkbox" checked={data.marks.includes(s.id)} disabled={busy} onChange={e=>action(()=>api("/daily-learning/steps/"+s.id,"PUT",{done:e.target.checked,day:plan.day}))}/> 활동 완료 (직접 표시)</label></article>)}</div></>}
 <details><summary>장기 계획 및 이력</summary><LongTermCurriculum targets={data.targets} disabled={busy} onTodayTarget={plan?undefined:setTarget}/>
 <CurriculumHistory today={data.day} disabled={busy}/></details>
 <details><summary>학습 성과 및 근거 분석</summary><LearningOutcomes disabled={busy}/>
 <LearningEvidence disabled={busy}/></details>
 <details><summary>집중 학습 및 최근 활동</summary><h3>집중 학습</h3><p>{data.focusSession?"진행 중: "+data.focusSession.goal+" · "+data.focusSession.state:"현재 진행 중인 집중 세션 없음"}</p><a href="/focus.html">집중 타이머·사이트 차단 설정 →</a><p>오늘 완료 세션 {data.focusStats.completedToday}회 · 계획된 집중 {data.focusStats.plannedFocusMinutesToday}분 · 최근 7일 {data.focusStats.plannedFocusMinutesLast7Days}분</p><p>타이머 완료 기록은 실제 집중을 측정하지 않습니다. 확장 프로그램은 별도 설치 및 동의가 필요합니다.</p>
 <h3>최근 7일 활동 체크</h3><div style={{display:"flex",gap:8,alignItems:"end",height:100}}>{Array.from({length:7},(_,i)=>{const d=new Date(data.day+"T12:00:00Z");d.setUTCDate(d.getUTCDate()-6+i);const date=d.toISOString().slice(0,10);const n=data.activity.find(x=>x.day===date)?.markedSteps||0;return <div key={date} style={{flex:1,textAlign:"center"}}><small>{n}회</small><div style={{height:Math.max(3,n*14),background:"#0d9488",borderRadius:4}}/><small>{date.slice(5)}</small></div>;})}</div>
 </details><details><summary>통합 AI 사용량</summary>{data.budgets.map(p=><p key={p.pool}>{p.pool} · {p.used}/{p.limit}회 · 보고된 토큰 입력 {p.inputMeasuredCalls?p.reportedInputTokens:"미측정"} / 출력 {p.outputMeasuredCalls?p.reportedOutputTokens:"미측정"} ({p.inputMeasuredCalls}/{p.used}회 입력 집계)</p>)}<p>비용 또는 실제 모든 토큰 사용량이 아닙니다. 기능별 한도도 유지됩니다.</p><button disabled={busy} onClick={()=>action()}>기록 새로고침</button></details><details><summary>학습 기록 백업</summary><p>로컬 H2의 학습 답안 및 기록을 일관된 ZIP으로 저장합니다. 복구는 새 폴더로만 진행하세요.</p><label><input type="checkbox" checked={backupConsent} disabled={busy} onChange={e=>setBackupConsent(e.target.checked)}/> 개인 학습 기록이 포함된 로컬 파일 생성 동의</label><button disabled={!backupConsent||busy} onClick={createBackup}>학습 DB 백업</button>{backup&&<p role="status">{backup.directory} · {backup.bytes} bytes · {backup.notice}</p>}</details><p>{data.notice}</p></>}</section></>;
}
