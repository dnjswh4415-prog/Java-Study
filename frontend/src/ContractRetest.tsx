import {useRef,useState} from "react";

export type CaseResult={id:string; label:string; status:string; hint:string};
type Snapshot={status:string;total:number;passed:number;cases?:CaseResult[];engine?:string};
const labels:Record<string,string>={PASS:"통과",FAIL:"실패",ERROR:"실행 예외"};

export function useContractRetest(){
  const history=useRef(new Map<string,CaseResult[]>());
  const [previous,setPrevious]=useState<CaseResult[]>();
  function record(challenge:string,revision:string,engine:string,mode:string,result:Snapshot){
    const rows=result.cases;
    setPrevious(undefined);
    if(!rows?.length || rows.length!==result.total || !["PASS","FAIL"].includes(result.status)
      || result.engine!==engine || rows.some(item=>!Object.hasOwn(labels,item.status))
      || new Set(rows.map(item=>item.id)).size!==rows.length
      || rows.filter(item=>item.status==="PASS").length!==result.passed
      || (result.status==="PASS")!==(result.passed===result.total))return;
    const key=JSON.stringify([challenge,revision,engine,mode,rows.map(row=>row.id).sort()]);
    setPrevious(history.current.get(key));
    history.current.set(key,rows);
  }
  return {previous,record};
}

export function ContractRetest({previous,rows}:{previous?:CaseResult[];rows:CaseResult[]}){
  const prior=new Map(previous?.map(item=>[item.id,item.status]));
  const changed=rows.filter(item=>prior.has(item.id)&&prior.get(item.id)!==item.status);
  const newlyFailing=changed.filter(item=>prior.get(item.id)==="PASS"&&item.status!=="PASS");
  const remaining=rows.filter(item=>item.status!=="PASS");
  const target=newlyFailing[0]??remaining[0];
  if(!previous&&!target)return null;
  return <section className="card" aria-label="계약 재검증">
    <h3>{previous?"직전 채점과 달라진 항목":"다음 실행에서 확인할 항목"}</h3>
    {previous&&<>
      <p>이 화면에서 같은 과제 버전, DB, 테스트 범위의 직전 유효한 결과와 비교합니다.</p>
      {changed.length?<ul>{changed.map(item=><li key={item.id}>
        {item.label} · {labels[prior.get(item.id)!]} → {labels[item.status]}
      </li>)}</ul>:<p>항목별 상태가 같습니다.</p>}
    </>}
    {target&&<div className="trace-explanation">
      <strong>{newlyFailing.length?"이전에 통과한 항목부터 확인하세요":"먼저 확인할 항목"} · {target.label}</strong>
      <p>{target.hint}</p>
      <p>{target.status==="ERROR"?"실행 예외가 발생했습니다. 예외가 난 위치와 테스트의 기대 조건을 구분하세요.":
        "처음 예상과 달라지는 입력이나 상태를 찾으세요. 수정 후 이 항목과 기존 통과 항목을 함께 확인하세요."}</p>
    </div>}
    <small>결과만 비교합니다. 코드 변경 여부나 실패 원인을 자동으로 판정하지 않습니다. 페이지를 벗어나면 비교 기준이 초기화됩니다.</small>
  </section>;
}
