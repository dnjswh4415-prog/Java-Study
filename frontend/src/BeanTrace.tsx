import {TraceRecall} from "./TraceRecall";
import {useState} from "react";
import events from "./beanTrace.json";

const notes:Record<string,string>={
  "Gateway()":"컨테이너가 먼저 의존 객체를 만듭니다. 서비스 생성자가 이 객체를 요구합니다.",
  "OrderService(Gateway)":"Spring이 생성자에 Gateway를 전달합니다. 컨테이너에서 다시 조회한 Gateway와 주입된 객체가 동일함을 테스트로 확인했습니다.",
  "@PostConstruct":"주입 후 초기화 콜백입니다. 여기서 의존성을 사용해 초기 상태를 검사할 수 있습니다.",
  "ApplicationStartedEvent":"컨텍스트 갱신은 끝났지만 실행할 시작 작업이 남아 있습니다.",
  "ApplicationRunner.run":"시작 작업이 실행됩니다. 오래 걸리면 준비 완료 이벤트도 늦어집니다.",
  "ApplicationReadyEvent":"이 실험의 시작 작업이 끝났습니다. 이제 테스트가 컨텍스트를 닫습니다.",
  "ContextClosedEvent":"종료 이벤트가 발행됐습니다. 이 시점에는 서비스의 종료 콜백이 아직 실행되지 않았습니다.",
  "@PreDestroy":"컨테이너가 관리하던 서비스의 종료 콜백입니다. 여기서 소유한 리소스를 정리할 수 있습니다."
};

export function BeanTrace(){
  const [index,setIndex]=useState(0);
  const [choice,setChoice]=useState("");
  const current=events[index];
  const next=events[index+1];
  function go(n:number){ setChoice(""); setIndex(n); }
  return <section className="card execution-trace" aria-label="빈 생명주기 관찰">
    <p className="eyebrow">Spring Boot 3.5 · 실제 이벤트와 콜백 재생</p>
    <h2>주문 서비스는 언제 사용할 준비가 될까?</h2>
    <p>웹 서버 없이 시작한 실험에서 선택한 여덟 지점입니다. 다른 빈 사이의 전체 생성 순서는 이 실험으로 알 수 없습니다.</p>
    <ol>{events.slice(0,index+1).map(event=><li key={event} aria-current={current===event?"step":undefined}><code>{event}</code></li>)}</ol>
    <p aria-live="polite" className="trace-explanation">{notes[current]}</p>
    {next && <fieldset className="trace-prediction"><legend>다음 관찰 지점을 먼저 떠올려 보세요</legend>
      {[next,events[(index+3)%events.length]].sort().map(event=>
        <button key={event} aria-pressed={choice===event} onClick={()=>setChoice(event)}>{event}</button>)}
      {choice && <p role="status">{choice===next?"예측 일치":"다시 생각해 보세요"} · {notes[next]}</p>}
    </fieldset>}
    <div className="trace-controls">
      <button disabled={!index} onClick={()=>go(index-1)}>이전 빈 단계</button>
      <button disabled={!next} onClick={()=>go(index+1)}>다음 빈 단계</button>
      <button onClick={()=>go(0)}>빈 관찰 초기화</button>
    </div>
    <details><summary>적용 · 직접 new로 만들면?</summary>
      <p>생성자에 의존 객체를 직접 전달할 수 있습니다. 직접 만든 객체를 Spring에 등록하거나 초기화를 요청하지 않으면
      Spring이 그 객체의 초기화·종료 콜백을 자동 호출하지 않습니다. 단위 테스트에서는 대역을 생성자에 직접 넣을 수 있습니다.</p>
    </details>
    {!next && <TraceRecall nodes={['s-ioc', 's-boot']}/>}
  </section>;
}
