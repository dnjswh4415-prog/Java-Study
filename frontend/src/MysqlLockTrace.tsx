import {TraceRecall} from "./TraceRecall";
import {useState} from "react";
import rows from "./mysqlLockTrace.json";

const notes=[
  "EXPLAIN의 key가 PRIMARY입니다. 기본 키로 행을 찾을 계획입니다. EXPLAIN은 여기서 실제 잠금 조회를 수행하지 않습니다.",
  "A가 한 행을 변경했습니다. 아직 커밋하지 않아 해당 행의 쓰기 잠금을 보유합니다.",
  "A는 자신이 쓴 값을 읽습니다. 다른 연결도 같은 값을 읽는지는 별도 확인이 필요합니다.",
  "B의 일반 조회는 일관된 읽기로 변경 전 수량을 봅니다. 이제 B에서 같은 행의 잠금을 요청합니다.",
  "오류 3572가 발생했습니다. NOWAIT는 필요한 잠금을 즉시 얻지 못하면 실패합니다. 잠금 대기 시간 초과(1205)나 교착 상태(1213)와 다릅니다.",
  "A가 변경을 취소하고 잠금을 놓았습니다. B에서 직전의 잠금 조회를 다시 시도합니다.",
  "B가 잠금을 얻고 수량 5를 읽었습니다. 테스트는 마지막에 B도 롤백해 잠금을 해제합니다."
];
const labels=["선택한 인덱스","변경 행 수","수량","수량","오류 번호","처리 결과","수량"];

export function MysqlLockTrace(){
  const [index,setIndex]=useState(0);
  const [choice,setChoice]=useState("");
  const [connection,sql,value]=rows[index];
  function move(i:number){setIndex(i);setChoice("");}
  return <section className="card execution-trace" aria-label="MySQL 잠금 관찰">
    <p className="eyebrow">MySQL 8.4.6 · InnoDB · 두 JDBC 연결의 실제 실험 기록</p>
    <h2>조회가 됐는데 왜 잠금은 실패할까?</h2>
    <p>초기 수량 5 · 자동 커밋 해제 · B는 REPEATABLE READ입니다. 화면에서 SQL을 실행하지 않습니다.</p>
    <div aria-live="polite">
      <h3>{index+1} / {rows.length} · 연결 {connection}</h3>
      <pre>{sql}</pre><strong>{labels[index]} {value}</strong>
      <p className="trace-explanation">{notes[index]}</p>
    </div>
    <div className="collection-comparison">{["A","B"].map(id=><section key={id}>
      <h3>연결 {id}의 기록</h3>
      <ul>{rows.slice(0,index+1).map(([who,statement,result],i)=>who===id &&
        <li key={i}>{i+1}. {statement.split(" ")[0]} · {labels[i]} {result}</li>)}</ul>
    </section>)}</div>
    {(index===3||index===5)&&<fieldset className="trace-prediction">
      <legend>B에서 FOR UPDATE NOWAIT를 실행하면?</legend>
      {["5","3572","1205"].map(v=><button key={v} aria-pressed={choice===v} onClick={()=>setChoice(v)}>
        {v==="5"?"수량 5 반환":"오류 "+v}</button>)}
      {choice&&<p role="status">{choice===rows[index+1][2]?"예측 일치":"다시 생각해 보세요"} · A가 잠금을 놓았는지와 NOWAIT의 의미를 확인하세요.</p>}
    </fieldset>}
    <div className="trace-controls">
      <button disabled={!index} onClick={()=>move(index-1)}>이전 잠금 단계</button>
      <button disabled={index===rows.length-1} onClick={()=>move(index+1)}>다음 잠금 단계</button>
      <button onClick={()=>move(0)}>잠금 관찰 초기화</button>
    </div>
    {index===6 && <details><summary>응용 · 예약 API가 잠금을 얻지 못했다면?</summary>
      <p>현재 트랜잭션을 정리한 뒤 충돌을 응답하거나 제한적으로 재시도합니다. 재시도할 때는 재고를 다시 확인하고
        같은 주문 요청이 두 번 처리되지 않도록 요청 ID로 중복을 검사하세요.</p>
    </details>}
    {index===rows.length-1 && <TraceRecall nodes={['m-index', 'm-transaction', 'm-locking']}/>}
  </section>;
}
