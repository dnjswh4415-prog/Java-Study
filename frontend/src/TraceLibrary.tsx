import {useLayoutEffect, useRef, useState} from "react";
import {useTraceState} from "./TraceSession";
import {ParameterTrace} from "./ParameterTrace";
import {OrderKeyTrace} from "./OrderKeyTrace";
import {CaptureTrace} from "./CaptureTrace";
import {CounterTrace} from "./CounterTrace";
import {StreamTrace} from "./StreamTrace";
import { JavaExecutionTrace } from "./JavaExecutionTrace";
import { ConstructorTrace } from "./ConstructorTrace";
import { ControlFlowTrace } from "./ControlFlowTrace";
import { CollectionTrace } from "./CollectionTrace";

const labs=[
  {id:"dispatch",label:"메서드 호출",view:JavaExecutionTrace},
  {id:"memory",label:"생성자와 참조",view:ConstructorTrace},
  {id:"parameters",label:"주문 참조 전달",view:ParameterTrace},
  {id:"control",label:"반복·재귀·예외",view:ControlFlowTrace},
  {id:"collections",label:"자료구조",view:CollectionTrace},
  {id:"order-key",label:"주문 조회 오류",view:OrderKeyTrace},
  {id:"capture",label:"람다 캡처",view:CaptureTrace},
  {id:"stream",label:"Stream과 반복문",view:StreamTrace},
  {id:"counter",label:"동시성",view:CounterTrace}
];

function jump(id:string){
  const target=document.getElementById("trace-"+id);
  target?.focus({preventScroll:true});
  target?.scrollIntoView?.({block:"start"});
}

export function TraceLibrary(){
  const [current,setCurrent]=useTraceState("library.current",0);
  const [all,setAll]=useTraceState("library.all",false);
  const [visit,setVisit]=useState(0);
  const moveFocus=useRef(false);
  useLayoutEffect(()=>{
    if(moveFocus.current) jump(labs[current].id);
    moveFocus.current=false;
  },[current,visit]);

  function select(index:number){
    setVisit(v=>v+1);
    moveFocus.current=true;
    setCurrent(index);
  }

  function backToIndex(index:number){
    setCurrent(index);
    setVisit(v=>v+1);
    jump("index");
  }

  return <>
    <section className="card trace-index" id="trace-index" tabIndex={-1}>
      <h1>코드 실행 흐름</h1>
      <p>다음에 실행될 줄과 변수 값을 먼저 예상해 보세요. 다른 단원을 보고 돌아와도 새로고침 전까지 이어서 볼 수 있어요.</p>
      <nav aria-label="Java 실습 바로가기" className="trace-topics">
        {labs.map((lab,i)=><button key={lab.id} aria-current={i===current?"step":undefined}
          onClick={()=>select(i)}>{lab.label}</button>)}
      </nav>
      <div className="trace-mode">
        <strong>{current+1} / {labs.length} · {labs[current].label}</strong>
        <button onClick={()=>setAll(!all)}>{all?"선택한 실습만 보기":"전체 보기"}</button>
      </div>
      <details>
      <summary>백엔드 실험으로 이어가기 · Spring / MySQL</summary>
      <ul>
        <li><a href="#/execution-trace/http">Spring 예약 요청과 응답을 단계별로 추적하기</a></li>
        <li><a href="#/spring/ioc">Spring이 주문 서비스에 의존 객체를 전달하는 순서</a></li>
        <li><a href="#/spring/transaction">재고 변경과 롤백을 JPA와 JDBC에서 비교하기</a></li>
        <li><a href="#/mysql/join">MySQL에서 결제 0건인 고객을 빠뜨리는 집계 오류 고치기</a></li>
        <li><a href="#/mysql/index">MySQL에서 분류와 수량 조건에 따라 달라지는 복합 인덱스 실행 계획</a></li>
        <li><a href="#/mysql/locking">MySQL에서 두 연결이 같은 행을 읽고 잠글 때</a></li>
      </ul>
      </details>
    </section>
    {labs.map(({id,label,view:View},i)=>(all||i===current)&&
      <div key={id} id={"trace-"+id} className="trace-chapter" tabIndex={-1} aria-label={label} role="group">
        {all&&<button aria-label={label+"에서 목차로"} onClick={()=>backToIndex(i)}>↑ 실행 흐름 목차</button>}
        {/* Remount on navigation to cancel pending playback timers, even in the full list. */}
        <View key={String(all)+"-"+visit}/>
        {!all&&<div className="trace-controls">
          {i>0&&<button onClick={()=>select(i-1)}>← 이전 실습 · {labs[i-1].label}</button>}
          <button onClick={()=>backToIndex(i)}>↑ 실행 흐름 목차</button>
          {i+1<labs.length&&<button onClick={()=>select(i+1)}>다음 실습 · {labs[i+1].label} →</button>}
        </div>}
      </div>)}
  </>;
}
