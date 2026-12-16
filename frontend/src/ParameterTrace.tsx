import {useTraceState} from "./TraceSession";
import React from "react";
import evidence from "./parameterTrace.json";
import {MemorySnapshot,memorySteps} from "./MemorySnapshot";

const calls={
 ignore:"replace(order);",
 assign:"order = replace(order);",
 update:"update(order);"
};
type Mode=keyof typeof calls;
const steps=(mode:Mode)=>memorySteps(evidence.scenarios[mode],"ParameterDemo");
const traces={ignore:steps("ignore"),assign:steps("assign"),update:steps("update")};
const reasons:Record<string,string>={
 create:"주문 수량 2로 새 객체를 만듭니다. 다음 중단점에서 order가 가리키는 객체를 확인하세요.",
 alias:"receipt에 order의 참조값을 복사합니다. 이 대입만으로 주문서 사본이 생길까요?",
 ignore:"replace의 매개변수 target으로 O1의 참조값이 복사됩니다. 호출자는 반환값을 사용하지 않습니다.",
 assign:"오른쪽 replace 호출이 끝나야 왼쪽 order에 대입됩니다. 호출 대기 중인 order의 값을 확인하세요.",
 update:"update로 넘어갑니다. 매개변수 target과 호출자의 order는 각각 어느 객체를 가리킬까요?",
 rebind:"지금은 target과 order가 모두 O1입니다. 새 주문을 대입하는 줄의 왼쪽이 어느 프레임에 있는지 확인하세요.",
 returnCopy:"target만 O2를 가리킵니다. O2의 참조값이 반환되면 대기 중인 호출자가 이 값을 어떻게 처리할까요?",
 mutate:"target.quantity는 O1의 필드입니다. 이 줄을 실행하고 main으로 돌아가서 두 변수가 읽는 값을 비교하세요.",
 print:"main으로 돌아왔습니다. 왼쪽은 order, 오른쪽은 receipt에서 읽습니다."
};
const findings={
 ignore:"새 주문을 반환했지만 호출자가 받지 않아 두 변수 모두 O1을 가리킵니다. O2가 화면에서 사라져도 GC 여부는 알 수 없습니다.",
 assign:"반환된 O2를 order에 대입했습니다. receipt는 계속 O1입니다. 원래 주문의 수량을 보존해야 할 때 두 객체가 필요한 이유입니다.",
 update:"O1의 필드가 바뀌어 receipt에서도 5가 보입니다. 발급 시점의 수량을 보존하려면 수량값을 따로 저장하거나 변경되지 않는 사본을 만드세요."
};
export function ParameterTrace(){
 const [mode,setMode]=useTraceState<Mode>("Parameter.mode", "ignore");
 const [index,setIndex]=useTraceState("Parameter.index", 0);
 const [guess,setGuess]=useTraceState("Parameter.guess", "");
 const rows=traces[mode],step=rows[index];
 const output=evidence.scenarios[mode].find(row=>row.startsWith("OUT\t"))!.slice(4);
 function restart(next:Mode){setMode(next);setIndex(0);setGuess("");}
 return <section className="card execution-trace" aria-label="주문 참조 전달 실험">
  <p className="eyebrow">Java 21 · 고정 예제의 실제 JDI 중단점 기록</p>
  <h2>주문 수량을 바꾸면 영수증도 바뀔까요?</h2>
  <p>주문 수량은 2개입니다. 주문을 5개로 바꾸되 영수증에는 2개를 유지하려고 합니다. 호출 한 줄을 선택하고 두 수량을 예측하세요.</p>
  <div className="trace-controls">{(Object.keys(calls) as Mode[]).map(key=>
   <button key={key} aria-pressed={mode===key} onClick={()=>restart(key)}>{calls[key]}</button>)}</div>
  <fieldset disabled={index>0} className="trace-prediction"><legend>order 수량과 receipt 수량 예측</legend>
   {["2:2","5:2","5:5","2:5"].map(pair=><button key={pair} aria-pressed={guess===pair} onClick={()=>setGuess(pair)}>{pair}</button>)}
  </fieldset>
  <div className="trace-controls">
   <button disabled={!index} onClick={()=>setIndex(index-1)}>이전 참조 상태</button>
   <span aria-live="polite">{step?"실행 직전 "+step.line+"줄 · "+(index+1)+"/"+rows.length:"호출 종료"}</span>
   <button disabled={!step} onClick={()=>setIndex(index+1)}>다음 참조 상태</button>
   <button onClick={()=>restart(mode)}>참조 실험 초기화</button>
  </div>
  {step&&<p>{reasons[step.mark]}</p>}
  <MemorySnapshot lines={evidence.source} step={step} previous={rows[index-1]} label="참조 전달"/>
  {!step&&<div className="trace-explanation" role="status">
   <h3>실제 표준 출력 · {output}</h3>
   <p>{guess?("예측 "+guess+(guess===output?"와 일치합니다.":"와 다릅니다.")):"예측을 건너뛰었습니다."} {findings[mode]}</p>
   <p>{output==="5:2"?"두 수량 조건을 모두 충족했습니다.":"조건을 만족하려면 호출 한 줄을 바꿔 다시 실행 기록을 확인하세요."}</p>
   <a href="#/retention/deep-references">영수증을 별도로 보존하는 이유를 설명하고 참조 복습하기</a>
  </div>}
  <p className="muted">Java는 참조값도 값으로 전달합니다. Stack과 Heap은 보이는 변수와 객체만 그린 개념도입니다. O1과 O2는 한 실행 안에서 붙인 이름이며 주소를 뜻하지 않습니다. 예측은 저장되지 않습니다.</p>
 </section>;
}
