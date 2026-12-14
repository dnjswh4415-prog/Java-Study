import {useState} from "react";
import type {Sample} from "./api";

export function SampleReplay({source,outputs,samples}:{source:string;outputs:string[];samples:Sample[]}){
  const [sample,setSample]=useState(0);
  const [index,setIndex]=useState(0);
  const lines=source.split(/\r?\n/);
  const rows=outputs[sample].split(/\r?\n/);
  const marker=/^@step ([1-9]\d*) (.+)$/.exec(rows[index]);
  const line=Number(marker?.[1]);
  const valid=marker && line<=lines.length;
  return <section className="execution-trace" aria-label="내 예제 출력 재생">
    <h3>내 예제 출력 재생</h3>
    <p>격리 실행에서 받은 출력과 오류 메시지를 줄 단위로 봅니다. 줄 번호와 값은 코드가 출력한 내용이며 JVM이 확인한 위치나 메모리 상태가 아닙니다.</p>
    <label>실행한 예제 <select value={sample} onChange={e=>{setSample(Number(e.target.value));setIndex(0);}}>
      {outputs.map((_,i)=><option key={i} value={i}>예제 {i+1}</option>)}
    </select></label>
    <h4>입력</h4><pre>{samples[sample].input||"입력 없음"}</pre>
    <div aria-live="polite">
      <p>출력 {index+1} / {rows.length}</p>
      {valid && <div className="trace-source"><div className="trace-line trace-active" aria-current="step">
        <span className="trace-line-no">{line}</span><code>{lines[line-1]}</code>
      </div></div>}
      {marker && !valid && <p>표시한 줄 번호가 소스 범위를 벗어났습니다.</p>}
      <pre>{valid?marker[2]:rows[index]||"빈 출력"}</pre>
    </div>
    <div className="trace-controls">
      <button disabled={!index} onClick={()=>setIndex(index-1)}>이전 출력</button>
      <button disabled={index===rows.length-1} onClick={()=>setIndex(index+1)}>다음 출력</button>
      <button onClick={()=>setIndex(0)}>출력 처음으로</button>
    </div>
    <details><summary>예상 결과와 실제 출력 비교</summary>
      <h4>예상 결과</h4><pre>{samples[sample].expected}</pre>
      <h4>실제 출력</h4><pre>{outputs[sample]}</pre>
      <p>처음 달라지는 값을 찾아 입력 조건과 계산식을 확인하세요. 디버깅 출력도 채점에 포함되므로 제출 전 제거하세요.</p>
    </details>
  </section>;
}
