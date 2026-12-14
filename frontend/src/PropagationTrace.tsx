import {useState} from "react";
import evidence from "./propagationEvidence.json";
import {TraceRecall} from "./TraceRecall";

type Mode=keyof typeof evidence;
const routes={
  REQUIRED:{
    title:"별도 빈 · REQUIRED",
    call:"writer.required(p);",
    entry:"@Transactional\npublic void required(Probe p) { failAfterWrite(p); }",
    reason:"안쪽 프록시가 런타임 예외를 받고 참여 중인 트랜잭션을 롤백 대상으로 표시합니다. 바깥에서 예외를 잡아도 이 표시는 남습니다."
  },
  REQUIRES_NEW:{
    title:"별도 빈 · REQUIRES_NEW",
    call:"writer.independent(p);",
    entry:"@Transactional(propagation=Propagation.REQUIRES_NEW)\npublic void independent(Probe p) { failAfterWrite(p); }",
    reason:"안쪽 프록시가 새 트랜잭션을 시작합니다. 이 트랜잭션이 롤백된 뒤 바깥 트랜잭션이 재개되어 B의 원래 수량을 읽습니다."
  },
  SELF:{
    title:"같은 객체 · this.independent",
    call:"writer.internal(p);",
    entry:"public void internal(Probe p) { this.independent(p); }\n@Transactional(propagation=Propagation.REQUIRES_NEW)\npublic void independent(Probe p) { failAfterWrite(p); }",
    reason:"internal 자체에는 트랜잭션 설정이 없습니다. this.independent는 프록시를 거치지 않아 새 트랜잭션을 열지 않습니다. 바깥에서 예외를 잡았고 이 실험의 JDBC 변경은 그대로 남습니다."
  }
};

export function PropagationTrace(){
  const [mode,setMode]=useState<Mode>("REQUIRED");
  const [guess,setGuess]=useState("");
  const [result,setResult]=useState("");
  const route=routes[mode],record=evidence[mode];
  const final=record.finalOuter+" / "+record.finalInner;
  const catchState="B "+record.innerAtCatch+" · rollbackOnly "+record.rollbackOnly;
  function reset(next:Mode){setMode(next);setGuess("");setResult("");}
  return <section className="card execution-trace" aria-label="트랜잭션 전파 실험">
    <p className="eyebrow">Spring 기본 프록시 · JDBC와 H2 관찰 기록</p>
    <h2>안쪽 예외를 잡으면 두 재고 변경이 남을까?</h2>
    <p>A와 B는 서로 다른 행이며 처음에 각각 5개입니다. 바깥 메서드는 A를 하나 차감합니다.
      안쪽 메서드는 B를 하나 차감한 뒤 런타임 예외를 던집니다.</p>
    <label>호출 경로 <select value={mode} onChange={e=>reset(e.target.value as Mode)}>
      {Object.entries(routes).map(([key,r])=><option key={key} value={key}>{r.title}</option>)}
    </select></label>
    <h3>1. 바깥 메서드에서 안쪽으로</h3>
    <p>실험 코드에서 선택한 호출 경로만 간추렸습니다.</p>
    <pre>{"@Transactional // Checkout.run\np.deduct(p.outer);\ntry { "+route.call+" }\ncatch (AllocationFailure caught) { /* 상태 관찰 */ }\n\n// Writer\n"+route.entry+"\n\n// failAfterWrite\np.deduct(p.inner);\nthrow new AllocationFailure();"}</pre>
    <p>예외 직전 JDBC로 읽은 B는 {record.innerAfterWrite}개입니다. rollbackOnly는 커밋할 수 없도록 표시된 상태를 뜻합니다.</p>
    <fieldset className="trace-prediction"><legend>2. 바깥 catch에서 읽은 B와 바깥 트랜잭션 상태는?</legend>
      {["B 4 · rollbackOnly true","B 4 · rollbackOnly false","B 5 · rollbackOnly false","B 5 · rollbackOnly true"].map(value=>
        <button key={value} aria-pressed={guess===value} onClick={()=>{setGuess(value);setResult("");}}>{value}</button>)}
    </fieldset>
    {guess&&<>
      <div role="status" className="trace-explanation">
        <strong>{guess===catchState?"예측 일치":"예측 불일치"} · {catchState}</strong>
        <p>바깥과 안쪽의 JDBC 자원은 {record.sameResource?"동일했습니다.":"서로 달랐습니다."} {route.reason}</p>
      </div>
      <fieldset className="trace-prediction"><legend>3. 프록시 호출이 끝난 후 다시 읽을 A / B 수량은?</legend>
        {["4 / 4","4 / 5","5 / 4","5 / 5"].map(value=>
          <button key={value} aria-pressed={result===value} onClick={()=>setResult(value)}>{value}</button>)}
      </fieldset>
    </>}
    {result&&<div className="trace-explanation" aria-live="polite">
      <strong>{result===final?"예측 일치":"예측 불일치"} · 최종 A / B = {final}</strong>
      <p>{record.outcome==="return"?"호출자에게 정상 반환했습니다.":
        "바깥 메서드 본문이 끝나고 프록시가 커밋을 시도할 때 UnexpectedRollbackException이 발생했습니다. 두 변경 모두 롤백됐습니다."}</p>
      <p>두 품목을 반드시 함께 예약해야 한다면 같은 트랜잭션에서 작업하고 실패를 호출자까지 전달하세요.
        독립 커밋이 필요한 별도 작업이라면 실패 후 남겨도 되는 변경부터 정하고 두 행을 재조회해 검증하세요.</p>
      <a href="#/spring-project/bundle-reservation/H2">두 상품을 함께 예약하는 API 직접 구현하기</a>
      <TraceRecall nodes={["s-transaction"]}/>
    </div>}
    <button onClick={()=>reset(mode)}>전파 실험 초기화</button>
    <p className="muted">고정 테스트 PropagationLabTest의 관찰입니다. 내부 JDBC 자원은 Spring이 DataSource에 연결한 객체로 비교했습니다. MySQL과 동시 요청은 이 실험에서 검증하지 않았습니다.</p>
  </section>;
}
