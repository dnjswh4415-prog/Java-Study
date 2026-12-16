import {useTraceState} from "./TraceSession";
import evidence from "./orderkeyTrace.json";
import {TraceRecall} from "./TraceRecall";

const [start, failed] = evidence.scenarios.mutable.map(row => row.split("\t"));
const [before, repaired] = evidence.scenarios.id.map(row => row.split("\t"));

function Observation({row}: {row:string[]}) {
  const [status, hash, size, quantity] = row;
  return <div className="collection-slots">
    {["status", "hashCode()", "size()", "get(key)"].map((label,i) =>
      <div key={label}><small>{label}</small><strong>{[status,hash,size,quantity][i]}</strong></div>)}
  </div>;
}

export function OrderKeyTrace() {
  const [guess,setGuess] = useTraceState("OrderKey.guess", "");
  const [fix,setFix] = useTraceState("OrderKey.fix", "");
  const [scope,setScope] = useTraceState("OrderKey.scope", "");
  const stable = fix==="주문 ID로 조회";
  return <section className="card execution-trace" aria-label="주문 조회 오류 실험">
    <p className="eyebrow">OpenJDK 21 · 고정 예제 실행 기록</p>
    <h2>주문이 남아 있는데 수량을 찾을 수 없다면?</h2>
    <p>주문 7번의 수량은 3입니다. 접수(1)에서 결제(2)로 넘어갑니다.
      Order의 equals는 id와 status를 모두 비교합니다.</p>
    <pre>{evidence.source.slice(evidence.source.findIndex(line=>line.includes("public int hashCode")),
      evidence.source.findIndex(line=>line.includes("return obj instanceof"))+2).map(line=>line.slice(8)).join("\n")}</pre>
    <p>key에 주문 객체를 넘긴 뒤 quantities.put(key, 3)을 실행한 결과입니다.</p>
    <Observation row={start}/>
    <pre>{"order.status = 2;\nquantities.get(key);"}</pre>
    <fieldset className="trace-prediction"><legend>같은 객체로 다시 조회하면?</legend>
      {["3","null"].map(value=><button key={value} aria-pressed={guess===value}
        onClick={()=>{setGuess(value);setFix("");setScope("");}}>{value}</button>)}
    </fieldset>
    {guess && <>
      <div className="trace-explanation" role="status">
        <strong>{guess===failed[3]?"예측 일치":"예측 불일치"} · 상태 변경 후</strong>
        <Observation row={failed}/>
        <p>저장할 때 사용한 해시는 {start[1]}입니다. 조회할 때 계산한 해시는 {failed[1]}입니다.
          HashMap은 변경된 키에 맞춰 기존 항목을 옮기지 않습니다. 이 실행에서 항목은 남았지만 조회는 실패했습니다.</p>
        <p>Map에 넣은 키의 동등성에 영향을 주는 값을 바꾸면 동작을 보장할 수 없습니다. 항상 null이 나온다고 가정하지 마세요.</p>
      </div>
      <fieldset className="trace-prediction"><legend>상태가 달라져도 같은 주문을 찾으려면?</legend>
        {["참조에 final 추가","주문 ID로 조회"].map(value=><button key={value} aria-pressed={fix===value}
          onClick={()=>{setFix(value);setScope("");}}>{value}</button>)}
      </fieldset>
    </>}
    {fix && !stable && <p>이미 final Order order로 선언했습니다. 참조의 재대입만 막으므로 status는 여전히 바뀝니다.</p>}
    {stable && <div className="trace-explanation">
      <pre>{"- observe(order, order);\n+ observe(order, order.id);"}</pre>
      <p>주문마다 고유한 ID가 있다고 가정합니다. 키로 넘긴 Integer 값은 주문 상태와 독립적입니다.</p>
      <Observation row={before}/><p>↓ 결제 후</p><Observation row={repaired}/>
      <fieldset className="trace-prediction"><legend>두 상점이 각각 주문 7번을 발급한다면 어떤 키가 필요할까요?</legend>
        {["주문 번호만","상점과 주문 번호의 쌍"].map(value=><button key={value} aria-pressed={scope===value}
          onClick={()=>setScope(value)}>{value}</button>)}
      </fieldset>
      {scope && (scope==="주문 번호만"?<p>같은 번호로 put하면 다른 상점의 수량이 교체됩니다. 주문을 구별하는 범위를 넓혀 보세요.</p>:
        <><p>두 값이 함께 고유하다면 record OrderId(long shopId, long number)로 표현할 수 있습니다.
          두 상점의 주문을 넣고 한쪽의 상태만 바꿔도 각각의 수량이 유지되는지 테스트해 보세요.</p>
          <TraceRecall nodes={["deep-equality","advanced-hashmap"]}/></>)}
    </div>}
    <details><summary>OrderKeyDemo 전체 소스와 실행 방법</summary>
      <pre>{evidence.source.join("\n")}</pre>
      <pre>{"java OrderKeyDemo.java mutable\njava OrderKeyDemo.java id"}</pre>
      <p>출력 순서는 상태, 키의 해시, 항목 수, 조회 결과입니다. 두 상점 예시는 응용 과제입니다.</p>
    </details>
    <button onClick={()=>{setGuess("");setFix("");setScope("");}}>주문 조회 실험 초기화</button>
  </section>;
}
