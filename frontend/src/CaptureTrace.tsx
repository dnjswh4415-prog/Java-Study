import {useTraceState} from "./TraceSession";
import data from "./captureEvidence.json";
import {TraceRecall} from "./TraceRecall";

export function CaptureTrace(){
  const [answer,setAnswer]=useTraceState("Capture.answer", "");
  const [pair,setPair]=useTraceState("Capture.pair", "");
  const [when,setWhen]=useTraceState("Capture.when", "");
  const compiled=answer==="컴파일 오류";
  const source=data.source.join("\n");
  const [before,after]=data.rows.map(line=>line.split("\t").slice(1).join(", "));

  return <section className="card execution-trace" aria-label="람다 캡처 실험">
    <p className="eyebrow">OpenJDK 21 · javac 진단과 수정 후 JVM 출력</p>
    <h2>할인 기준이 바뀌면 람다의 판단도 바뀔까?</h2>
    <p>가격은 15입니다. fixed는 지역 변수 minimum을 읽고 live는 policy의 필드를 읽습니다.
      두 조건을 만든 후 기준을 10에서 20으로 바꿉니다.</p>
    <pre>{source.replace("policy.minimum = 20;","minimum = 20;")}</pre>
    <fieldset className="trace-prediction"><legend>이 코드를 컴파일하고 실행하려 하면?</legend>
      {["두 조건 모두 변경","컴파일 오류","fixed만 변경"].map(option=>
        <button key={option} aria-pressed={answer===option} onClick={()=>{setAnswer(option);setPair("");setWhen("");}}>{option}</button>)}
    </fieldset>
    {answer && <div className="trace-explanation" role="status">
      <strong>{compiled?"예측 일치":"출력 전에 컴파일이 실패했습니다"}</strong>
      <pre>{data.diagnostic}</pre>
      <p>람다가 읽는 지역 변수는 final이거나 처음 값을 받은 뒤 다시 대입되지 않아야 합니다.
        javac는 11행의 캡처를 가리킵니다. 원인은 14행에서 minimum을 다시 대입한 것입니다.</p>
    </div>}
    {compiled && <>
      <h3>14행을 바꿔서 객체의 필드만 변경하기</h3>
      <pre>{"- minimum = 20;\n+ policy.minimum = 20;"}</pre>
      <p>수정 후 변경 전 결과는 {before}입니다. policy 참조는 그대로입니다.</p>
      <fieldset className="trace-prediction"><legend>변경 후 fixed.test(15), live.test(15)의 결과는?</legend>
        {["false, false","true, true","true, false","false, true"].map(option=>
          <button key={option} aria-pressed={pair===option} onClick={()=>{setPair(option);setWhen("");}}>{option}</button>)}
      </fieldset>
    </>}
    {pair && <div className="trace-explanation">
      <strong>{pair===after?"예측 일치":"예측 불일치"} · 실제 결과 {after}</strong>
      <p>fixed는 복사해 둔 10을 사용합니다. live는 호출 시 같은 객체의 필드를 읽어 20을 사용합니다.
        이 예제는 한 스레드에서 실행했으며 다른 스레드에 변경이 보이는지는 검증하지 않았습니다.</p>
      <details><summary>수정한 전체 소스와 실제 출력</summary><pre>{source}</pre><pre>{data.rows.join("\n")}</pre></details>
      <fieldset><legend>주문 접수 당시 기준을 유지해야 한다면?</legend>
        {["fixed","live"].map(option=><button key={option} aria-pressed={when===option} onClick={()=>setWhen(option)}>{option}</button>)}
      </fieldset>
      {when && <p>{when==="fixed"?"접수할 때 기준값을 복사해 보관하면 됩니다.":"live는 나중에 바뀐 기준을 읽을 수 있습니다."}
        재시작 이후에도 같은 판단이 필요하다면 적용한 기준값이나 정책 버전을 주문에 함께 기록하세요.</p>}
      {when && <TraceRecall nodes={["advanced-functional"]}/>}
    </div>}
    <button onClick={()=>{setAnswer("");setPair("");setWhen("");}}>람다 실험 초기화</button>
  </section>;
}
