import {useTraceState} from "./TraceSession";
import {TraceRecall} from "./TraceRecall";
import log from "./streamTrace.json";

type Mode = keyof typeof log.scenarios;
const labels = {first:"findFirst()", all:"toList()", loop:"for + return"};
const stages = ["ready", "terminal", "filter", "map", "result"];

function describe(mode: Mode, event: string, n: string, value: string) {
  switch (event) {
    case "ready": return "파이프라인을 구성했습니다. 아직 filter와 map은 한 번도 호출되지 않았습니다.";
    case "terminal": return mode === "loop" ? "반복문에 진입하기 직전입니다." :
      labels[mode] + " 호출 직전입니다. 결과를 요청하면 첫 원소부터 검사합니다.";
    case "filter": return value === "true" ? n+"은 짝수입니다. 이 원소를 변환할 수 있습니다." :
      n+"은 홀수입니다. 이 원소는 map에 전달되지 않습니다.";
    case "map": return n+" × 10 = "+value+(mode==="all" ?
      ". 전체 결과를 모으려면 남은 입력도 확인해야 합니다." :
      mode==="loop" ? ". 출력 후 return으로 main을 끝냅니다." : ". 첫 결과를 찾았으므로 더 검사할 필요가 없습니다.");
    default: return "최종 출력 "+value;
  }
}

export function StreamTrace() {
  const [mode,setMode] = useTraceState<Mode>("Stream.mode", "first");
  const [index,setIndex] = useTraceState("Stream.index", 0);
  const [guess,setGuess] = useTraceState("Stream.guess", "");
  const rows = log.scenarios[mode];
  const seen = rows.slice(0,index+1).map(row=>row.split("\t"));
  const [event,n,value] = seen[index];
  const next = rows[index+1]?.split("\t")[0];
  const line = log.source.findIndex(s=>s.includes('"'+event+'\\t') &&
    (event==="terminal" ? s.includes("loop")===(mode==="loop") :
     event!=="result" || s.includes({first:"findFirst",all:"toList",loop:"map(n)"}[mode])));
  function go(i:number) { setIndex(i); setGuess(""); }
  return <section className="card execution-trace" aria-label="Stream 실행 기록">
    <p className="eyebrow">OpenJDK 21 · 고정 예제의 실제 표준 출력 재생</p>
    <h2>첫 짝수와 모든 짝수는 언제 갈라질까?</h2>
    <label>실행 방식 <select value={mode} onChange={e=>{setMode(e.target.value as Mode);go(0);}}>
      {Object.entries(labels).map(([key,label])=><option key={key} value={key}>{label}</option>)}
    </select></label>
    <p>입력 1, 2, 3, 4, 5 · 짝수만 골라 10을 곱합니다. 아래 줄은 로그를 남긴 위치입니다.</p>
    <div className="trace-source"><div className="trace-line trace-active" aria-current="step">
      <span className="trace-line-no">{line+1}</span><code>{log.source[line].trim()}</code>
    </div></div>
    <div className="trace-explanation" aria-live="polite">
      <strong>{index+1}/{rows.length} · {event}</strong>
      <p>{describe(mode,event,n,value)}</p>
      <p>검사한 입력  {seen.filter(r=>r[0]==="filter").map(r=>r[1]).join(", ")||"없음"}</p>
      <p>변환한 값  {seen.filter(r=>r[0]==="map").map(r=>r[2]).join(", ")||"없음"}</p>
    </div>
    {next && <fieldset className="trace-prediction"><legend>다음에 출력될 기록을 예측하세요</legend>
      {stages.slice(1).map(stage=><button key={stage} aria-pressed={guess===stage}
        onClick={()=>setGuess(stage)}>{stage}</button>)}
      {guess && <p role="status">{guess===next?"예측 일치":"다시 생각해 보세요"} · {event==="ready"?
        "중간 연산을 등록하는 시점과 결과를 요청하는 시점을 구분하세요.":
        "현재 원소가 통과했는지, 결과가 몇 개 필요한지 확인하세요."}</p>}
    </fieldset>}
    <div className="trace-controls">
      <button disabled={!index} onClick={()=>go(index-1)}>이전 Stream 기록</button>
      <button disabled={!next} onClick={()=>go(index+1)}>다음 Stream 기록</button>
      <button onClick={()=>go(0)}>Stream 초기화</button>
    </div>
    <details><summary>지금까지의 실제 출력과 전체 코드</summary>
      <pre>{rows.slice(0,index+1).join("\n")}</pre><pre>{log.source.join("\n")}</pre>
    </details>
    <p>메서드 참조 <code>StreamDemo::filter</code>는 여기서 람다 <code>n -&gt; StreamDemo.filter(n)</code>로 쓸 수 있습니다.
      이 순서는 순차 실행에서 관찰했습니다. 병렬 실행 순서나 속도는 비교하지 않았습니다.</p>
    {!next && <details><summary>응용 · 배송 가능한 첫 주문이 없다면?</summary>
      <p>이미 정렬된 목록에서 첫 주문만 찾을 때는 findFirst()를 사용합니다. 조건을 만족하는 주문이 없으면 빈 Optional입니다.
      예제의 orElseThrow()는 이때 NoSuchElementException을 던집니다. 빈 결과가 정상이라면 Optional을 호출자에게 전달해 처리하세요.</p>
    </details>}
    {!next && <TraceRecall nodes={['advanced-stream']}/>}
  </section>;
}
