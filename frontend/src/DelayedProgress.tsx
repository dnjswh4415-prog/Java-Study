type History={passed:number;total:number;assistance:string;createdAt:string};
export type Followup={id:string;baselineId:string;delayDays:number;dueAt:string|null;state:string;baseline:History|null;firstAttempt:History|null;question:{title:string;description:string;sampleInput:string;sampleOutput:string;total:number}|null};

const topics:Record<string,string>={
  stock:"재고 예약",sum:"정수 합산",dedup:"중복 주문",policy:"수량 검증",
  "wallet-transfer-ledger":"지갑 이체","job-lease-state":"작업 큐","api-rate-limit":"API 호출 제한"
};
const complete=(attempt:History)=>attempt.total>0&&attempt.passed===attempt.total;

function Result({attempt}:{attempt:History}){
  const assistance=attempt.assistance==="AI_REPORTED"?"AI 도움 받음":
    attempt.assistance==="NO_AI_REPORTED"?"AI 도움 없음":"AI 도움 미기록";
  return <>
    <strong>{complete(attempt)?"전체 통과":"미통과"} · {attempt.passed}/{attempt.total}</strong>
    <progress style={{width:"100%"}} aria-label="순서대로 통과한 검사 수" max={attempt.total} value={attempt.passed}/>
    <small>{attempt.createdAt.slice(0,10)} · {assistance}</small>
  </>;
}

function Matched({rows,days}:{rows:Followup[];days:number}){
  const scheduled=rows.filter(row=>row.delayDays===days);
  if(!scheduled.length)return null;
  const paired=scheduled.filter(row=>row.state==="SUBMITTED"&&row.baseline&&row.firstAttempt);
  const before=paired.filter(row=>complete(row.baseline!)).length;
  const after=paired.filter(row=>complete(row.firstAttempt!)).length;
  return <div>
    <strong>{days}일 후 공개 · 비교 가능 {paired.length}/{scheduled.length}개</strong>
    <p>{paired.length?`첫 시도 전체 통과 · 기초 ${before}개 → 응용 ${after}개`:"아직 비교할 첫 제출 쌍이 없습니다."}</p>
  </div>;
}

export function DelayedProgress({rows,busy,open}:{rows:Followup[];busy:boolean;open:(id:string)=>void}){
  const groups=new Map<string,Followup[]>();
  for(const row of rows){
    const group=groups.get(row.baselineId)??[];
    group.push(row);
    groups.set(row.baselineId,group);
  }
  const available=(group:Followup[])=>Number(group.some(r=>r.state==="AVAILABLE"));
  return <section aria-label="첫 제출 비교" style={{overflowWrap:"anywhere"}}>
    <h3>새 요구사항도 처음에 해결했나요?</h3>
    <p>기초와 응용을 모두 제출한 과제만 기간별로 짝지어 봅니다. 미응시는 제외하며 AI 도움 여부는 자기 기록입니다.</p>
    <div className="lesson-grid">{[7,30].map(days=><Matched key={days} days={days} rows={rows}/>)}</div>
    <p>막대는 첫 실패 전까지 통과한 검사 수입니다. 검사 수와 난이도가 달라 점수 차이를 실력 변화로 단정할 수 없습니다.</p>
    {[...groups].sort((a,b)=>available(b[1])-available(a[1])).map(([id,group])=>{
      const baseline=group[0].baseline;
      return <article key={id} className="card">
        <h4>{topics[id]??id}</h4>
        {!baseline?<p>기초 시험 먼저 제출</p>:<div style={{display:"grid",gap:"1rem",gridTemplateColumns:"repeat(auto-fit,minmax(min(100%,10rem),1fr))"}}>
          <div><h5>기초 첫 제출</h5><Result attempt={baseline}/></div>
          {group.sort((a,b)=>a.delayDays-b.delayDays).map(row=><div key={row.id}>
            <h5>{row.delayDays}일 후 공개</h5>
            {row.state==="SUBMITTED"&&row.firstAttempt?<><Result attempt={row.firstAttempt}/>{row.dueAt&&<p>공개 {row.dueAt.slice(0,16).replace("T"," ")}</p>}</>:<>
              <p>{row.state==="WAITING"?"기한 대기":row.state==="AVAILABLE"?"응시 가능":"기록 미확인"}</p>
              {row.dueAt&&<small>공개 {row.dueAt.slice(0,16).replace("T"," ")}</small>}
              {row.state==="AVAILABLE"&&row.question&&<button disabled={busy} onClick={()=>open(row.id)}>후속 시험 열기 · {row.question.title}</button>}
            </>}
          </div>)}
        </div>}
      </article>;
    })}
  </section>;
}
