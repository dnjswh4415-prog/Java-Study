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
  target?.scrollIntoView({block:"start"});
}

export function TraceLibrary(){
  return <>
    <section className="card trace-index" id="trace-index" tabIndex={-1}>
      <h1>코드 실행 흐름</h1>
      <p>먼저 다음 호출이나 변수 값을 예측하고 실제 관찰 기록과 비교하세요. 목차로 돌아와도 같은 화면에서 진행한 단계는 유지됩니다.</p>
      <nav aria-label="Java 실습 바로가기" className="trace-controls">
        {labs.map(lab=><button key={lab.id} onClick={()=>jump(lab.id)}>{lab.label}</button>)}
      </nav>
      <h2>백엔드 실험으로 이어가기</h2>
      <ul>
        <li><a href="#/execution-trace/http">Spring 예약 요청과 응답을 단계별로 추적하기</a></li>
        <li><a href="#/spring/ioc">Spring이 주문 서비스에 의존 객체를 전달하는 순서</a></li>
        <li><a href="#/spring/transaction">재고 변경과 롤백을 JPA와 JDBC에서 비교하기</a></li>
        <li><a href="#/mysql/join">MySQL에서 결제 0건인 고객을 빠뜨리는 집계 오류 고치기</a></li>
        <li><a href="#/mysql/index">MySQL에서 분류와 수량 조건에 따라 달라지는 복합 인덱스 실행 계획</a></li>
        <li><a href="#/mysql/locking">MySQL에서 두 연결이 같은 행을 읽고 잠글 때</a></li>
      </ul>
    </section>
    {labs.map(({id,label,view:View})=><div key={id} id={"trace-"+id} className="trace-chapter" tabIndex={-1}>
      <button aria-label={label+"에서 목차로"} onClick={()=>jump("index")}>↑ 실행 흐름 목차</button>
      <View/>
    </div>)}
  </>;
}
