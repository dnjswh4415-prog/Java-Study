import {useTraceState} from "./TraceSession";
import {TraceRecall} from "./TraceRecall";
import lab from "./counterTrace.json";

const explanations = [
  "A가 공유 값 0을 읽어 지역 변수 old에 복사했습니다. B가 읽을 때까지 A는 기다립니다.",
  "B도 0을 읽었습니다. 두 스레드의 old는 서로 다른 지역 변수입니다.",
  "A가 증가를 마쳤습니다. 공유 값은 1이지만 B가 복사했던 old는 여전히 0입니다.",
  "B가 old + 1을 쓰면 1을 다시 씁니다. incrementAndGet()은 현재 값 1에서 원자적으로 증가시켜 2가 됩니다.",
  "main이 두 작업의 완료를 확인했습니다. volatile은 변경을 볼 수 있게 해도 읽기와 쓰기를 하나의 연산으로 묶어 주지 않습니다."
];

export function CounterTrace() {
  const [step,setStep] = useTraceState("Counter.step", 0);
  const [guess,setGuess] = useTraceState("Counter.guess", "");
  function move(to:number) { setStep(to); setGuess(""); }

  return <section className="card execution-trace" aria-label="동시성 실행 기록">
    <p className="eyebrow">OpenJDK 21 · 두 스레드의 실제 출력 재생</p>
    <h2>요청 두 건을 처리했는데 카운터가 1이라면?</h2>
    <p>CountDownLatch로 두 작업이 모두 읽은 뒤 A, B 순서로 쓰게 했습니다.
      가능한 한 가지 순서를 재현한 실험입니다. 자연 발생 빈도나 성능은 측정하지 않았습니다.</p>
    <div className="collection-comparison">
      {(["split","atomic"] as const).map(mode=>{
        const seen=lab.scenarios[mode].slice(0,step+1).map(row=>row.split("\t"));
        const [thread,action,value]=seen[step];
        const read=(id:string)=>seen.find(r=>r[0]===id && r[1]==="read")?.[2]??"읽기 전";
        const line=lab.source.findIndex(s=>s.includes('"'+thread+'\\t'+action+'\\t'));
        return <section key={mode} aria-label={mode}>
          <h3>{mode==="split"?"volatile · 분리된 연산":"AtomicInteger · 원자 연산"}</h3>
          <p>A의 old {read("A")} · B의 old {read("B")}</p>
          <strong>공유 값 {value}</strong>
          <p>{thread} · {action} → {value}</p>
          <div className="trace-source"><code>{action==="result"?lab.source[line].trim():lab.source[line-1].trim()}</code></div>
          <pre>{lab.scenarios[mode].slice(0,step+1).join("\n")}</pre>
        </section>;
      })}
    </div>
    <p className="trace-explanation" aria-live="polite">{explanations[step]}</p>
    {step===2 && <fieldset className="trace-prediction"><legend>B가 쓴 직후 두 공유 값은 순서대로 얼마일까요?</legend>
      {["2, 2","1, 1","1, 2"].map(pair=><button key={pair} aria-pressed={guess===pair} onClick={()=>setGuess(pair)}>{pair}</button>)}
      {guess && <p role="status">{guess==="1, 2"?"예측 일치":"다시 생각해 보세요"} · 원자 연산 쪽에서 old는 관찰용입니다. 실제 증가에 쓰는 값을 비교하세요.</p>}
    </fieldset>}
    <div className="trace-controls">
      <button disabled={!step} onClick={()=>move(step-1)}>이전 동시성 기록</button>
      <span>{step+1} / {explanations.length}</span>
      <button disabled={step===explanations.length-1} onClick={()=>move(step+1)}>다음 동시성 기록</button>
      <button onClick={()=>move(0)}>동시성 초기화</button>
    </div>
    <details><summary>두 작업의 전체 코드</summary><pre>{lab.source.join("\n")}</pre></details>
    {step===4 && <details><summary>응용 · 서버 두 대에서 마지막 재고 한 개를 판매한다면?</summary>
      <p>각 JVM의 카운터는 다른 서버와 공유되지 않습니다. 재고 확인과 차감을 분리하면 둘 다 성공할 수 있습니다.
      동일한 DB에서 조건부 갱신 후 변경 행 수가 1일 때만 성공으로 처리하는 방식을 검토하세요.</p>
      <pre>UPDATE product SET stock = stock - 1 WHERE id = ? AND stock &gt; 0</pre>
      <p>설명용 SQL입니다. 주문 생성 실패 시 재고도 복구되도록 같은 트랜잭션 경계를 설계하세요.</p>
    </details>}
    {step===4 && <TraceRecall nodes={['advanced-concurrency']}/>}
  </section>;
}
