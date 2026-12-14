import {TraceRecall} from "./TraceRecall";
import {useState} from "react";
import record from "./reservationTrace.json";

const steps:Record<string,[string,string]>={
  before:["service.reserve(id, 2)","호출 전 재고는 5개입니다. Spring이 만든 서비스 프록시를 통해 예약 메서드에 들어갑니다."],
  changed:["item.reserve(amount)","관리 중인 엔티티에서 2개를 뺐습니다. 같은 ID로 다시 찾으면 변경된 객체를 얻지만 JDBC 조회는 아직 5를 읽습니다."],
  flushed:["repository.flush()","테스트가 flush를 요청했습니다. 변경 감지로 UPDATE가 반영돼 같은 트랜잭션의 JDBC 조회도 3을 읽습니다. 아직 커밋 전입니다."],
  committed:["service.reserve(id, 2) 반환","감사 기록 대역이 정상 반환했습니다. 프록시가 트랜잭션을 커밋한 후 다시 조회한 재고는 3입니다. 관리 중인 객체 변경에 별도 save 호출은 없었습니다."],
  rolledBack:['throw new IllegalStateException("audit failed")',"감사 기록 대역의 런타임 예외가 서비스 밖으로 전파됐습니다. 기본 규칙에 따라 롤백해 다시 조회한 재고는 5입니다."]
};

export function ReservationTrace(){
  const [mode,setMode]=useState<"commit"|"rollback">("rollback");
  const [index,setIndex]=useState(0);
  const [guess,setGuess]=useState<number>();
  const rows=record[mode];
  const row=rows[index];
  const [code,reason]=steps[row.stage];
  function move(i:number){setIndex(i);setGuess(undefined);}
  return <section className="card execution-trace" aria-label="예약 트랜잭션 관찰">
    <p className="eyebrow">Spring Boot · Hibernate · 메모리 H2 실험 기록 재생</p>
    <h2>재고를 바꿨는데 왜 다시 5개일까?</h2>
    <label>감사 기록 대역 <select value={mode} onChange={e=>{setMode(e.target.value as typeof mode);move(0);}}>
      <option value="rollback">런타임 예외 발생</option><option value="commit">정상 반환</option>
    </select></label>
    <p>실제 ItemService를 호출하고 테스트 대역에서 강제로 flush합니다. MySQL이나 다른 연결의 조회 결과는 측정하지 않았습니다.</p>
    <div aria-live="polite">
      <h3>{index+1} / {rows.length} · <code>{code}</code></h3>
      <p>트랜잭션 {row.active?"활성":"없음"} · 관리 객체 수량 {row.managedQuantity??"관찰 안 함"} · JDBC 수량 {row.jdbc}</p>
      <p className="trace-explanation">{reason}</p>
    </div>
    {index===2 && <fieldset className="trace-prediction"><legend>서비스 호출이 끝난 뒤 JDBC로 읽을 재고는?</legend>
      {[3,5].map(n=><button key={n} aria-pressed={guess===n} onClick={()=>setGuess(n)}>{n}개</button>)}
      {guess!==undefined && <p role="status">{guess===rows[3].jdbc?"예측 일치":"다시 생각해 보세요"} · flush 후 서비스가 정상 반환하는지 예외가 전파되는지 살펴보세요.</p>}
    </fieldset>}
    <div className="trace-controls">
      <button disabled={!index} onClick={()=>move(index-1)}>이전 예약 단계</button>
      <button disabled={index===rows.length-1} onClick={()=>move(index+1)}>다음 예약 단계</button>
      <button onClick={()=>move(0)}>예약 관찰 초기화</button>
    </div>
    <details><summary>프록시 경계 · 내부 호출은 왜 다를까?</summary>
      <p>ItemService 프록시 확인 {String(record.proxy)}. 별도 TxProbe 실험에서 기존 트랜잭션 없이 시작했습니다.</p>
      <pre>{'probe.inside() → '+record.external+'\nprobe.self() → this.inside() → '+record.self}</pre>
      <p>값은 메서드 안의 트랜잭션 활성 여부입니다. 같은 객체 내부 호출은 프록시를 다시 거치지 않습니다.
        새 경계가 필요하면 별도 빈의 메서드로 분리해 주입받은 프록시를 통해 호출하세요.</p>
    </details>
    {index===rows.length-1 && <TraceRecall nodes={['s-jpa', 's-transaction']}/>}
  </section>;
}
