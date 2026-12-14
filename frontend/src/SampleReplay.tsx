import {useState} from "react";
import type {Sample,Result} from "./api";

type Difference=NonNullable<Result["sampleDifference"]>;

function describe(cp:number|null){
  if(cp==null)return "출력 끝";
  const code="U+"+cp.toString(16).toUpperCase().padStart(4,"0");
  const char=String.fromCodePoint(cp);
  const names:Record<number,string>={9:"탭",10:"줄바꿈",13:"캐리지 리턴",32:"공백",160:"줄바꿈 없는 공백",8203:"폭 없는 공백"};
  const display=names[cp]??(/[\p{C}\p{Z}]/u.test(char)?"특수 문자":char);
  return display+" ("+code+")";
}

function DifferenceHint({difference:d}:{difference:Difference}){
  const a=d.actualCodePoint,b=d.expectedCodePoint;
  const hint=a==null?"출력이 먼저 끝났습니다. 마지막 반복과 조기 반환 조건을 확인하세요.":
    b==null?"예상보다 더 출력했습니다. 반복 횟수와 디버깅 출력을 확인하세요.":
    [9,10,13,32,160,8203].some(cp=>cp===a||cp===b)?"구분자와 print, println의 차이를 확인하세요.":
    "이 문자를 만든 값은 어디서 바뀌었나요? 바로 앞의 조건식과 계산 결과를 확인하세요.";
  return <div className="trace-explanation" role="status">
    <strong>채점 기준 첫 차이 · {d.line}행 {d.column}열</strong>
    <p>예상 <code>{describe(b)}</code> · 실제 <code>{describe(a)}</code></p>
    <p>{hint}</p>
    <small>비교 전 실제 출력의 CRLF를 LF로 바꾸고 양쪽 출력의 앞뒤 공백을 제거합니다. 열은 유니코드 코드 포인트 단위입니다.</small>
  </div>;
}

export function SampleReplay({source,outputs,samples,difference}:{source:string;outputs:string[];samples:Sample[];difference?:Result["sampleDifference"]}){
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
    {difference&&<>
      <button onClick={()=>{setSample(difference.sample-1);setIndex(difference.line-1);}}>
        예제 {difference.sample} 첫 차이로 이동
      </button>
      {sample+1===difference.sample && index+1===difference.line && <DifferenceHint difference={difference}/>}
    </>}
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
