import {useState} from "react";
import plans from "./indexEvidence.json";
import {TraceRecall} from "./TraceRecall";

const notes=[
  "분류가 A인 첫 키 위치를 찾습니다. 같은 분류가 여러 건일 수 있어 ref로 표시됐습니다.",
  "분류가 A인 구간 안에서 수량 5 이상을 범위로 탐색합니다. 첫 열의 동등 조건과 다음 열의 범위 조건이 이어집니다.",
  "A와 B의 수량이 따로 정렬돼 있습니다. 이번 계획은 인덱스 전체를 훑으며 수량을 확인합니다. key에 인덱스 이름이 있어도 범위 조회라고 단정할 수 없습니다.",
  "같은 분류·수량 조건에 IGNORE INDEX를 명시했습니다. 이 계획은 테이블 전체를 스캔합니다. 인덱스 정의를 바꾸지 않고 비교한 예입니다."
];
const labels=["분류만","분류와 수량","수량만","인덱스 제외"];
const descriptions:Record<string,string>={ref:"동등 조건 조회",range:"범위 탐색",index:"전체 인덱스 스캔",ALL:"전체 테이블 스캔"};

export function IndexPlanTrace(){
  const [step,setStep]=useState(0);
  const [guess,setGuess]=useState("");
  const [revealed,setRevealed]=useState(false);
  const row=plans[step];
  function select(i:number){setStep(i);setGuess("");setRevealed(false);}
  return <section className="card execution-trace" aria-label="복합 인덱스 실행 계획 비교">
    <p className="eyebrow">MySQL 8.4.6 · InnoDB · 고정 실험 기록</p>
    <h2>인덱스를 사용하면 항상 일부만 읽을까?</h2>
    <p>idx_category_quantity는 category를 먼저 정렬하고 같은 분류 안에서 quantity를 정렬합니다.
      아래는 세 행의 논리적 키 순서입니다. 실제 디스크 페이지 배치를 재현한 그림은 아닙니다.</p>
    <div className="collection-slots">
      {["A · 5","A · 5","B · 2"].map((key,i)=><div key={i}><small>id {i+1}</small><strong>{key}</strong></div>)}
    </div>
    <div className="trace-controls">
      {labels.map((label,i)=><button key={label} aria-pressed={step===i} onClick={()=>select(i)}>{label}</button>)}
    </div>
    <pre>{"EXPLAIN "+row.sql}</pre>
    <fieldset className="trace-prediction"><legend>저장된 로컬 실험에서 MySQL이 선택한 접근 방식은?</legend>
      {Object.entries(descriptions).map(([type,label])=>
        <button key={type} aria-pressed={guess===type} onClick={()=>{setGuess(type);setRevealed(false);}}>{type} · {label}</button>)}
    </fieldset>
    {guess&&<div className="trace-explanation">
      <strong role="status">{guess===row.access?"예측 일치":guess===row.ciAccess?"CI 관찰과 일치 · 로컬 기록":"예측 불일치"} · type = {row.access}</strong>
      <p>후보 possible_keys = <code>{row.candidate??"NULL"}</code></p>
      <p>선택 key = <code>{row.chosen??"NULL"}</code></p>
      <p>{notes[step]}</p>
      {row.ciAccess&&<p>같은 세 행과 SQL로 실행한 CI에서는 type = {row.ciAccess}가 관찰됐습니다.
        범위 탐색이 가능한 조건이어도 옵티마이저가 전체 인덱스 스캔을 선택할 수 있습니다.
        두 환경의 비용 추정 차이를 만든 원인은 확인하지 못했습니다.</p>}
      <p>EXPLAIN은 계획을 보여 줍니다. 반환될 id를 먼저 예상하세요.</p>
      <button onClick={()=>setRevealed(true)} disabled={revealed}>별도로 실행한 SELECT 결과 보기</button>
      {revealed&&<>
        <pre>{row.sql}</pre>
        <p>반환 id = {row.ids.join(", ")} · 비교를 위해 id순으로 정리했습니다. ORDER BY가 없으면 반환 순서는 보장되지 않습니다.</p>
        <p>다른 조건에서도 같은 행이 나옵니다. B 분류에 수량 6인 상품을 추가하면 어느 조회의 결과가 달라질까요?</p>
        <details><summary>응용 문제 해설</summary>
          수량만 지정한 조회에 새 상품이 포함됩니다. 분류 A를 요구하는 조회에는 포함되지 않습니다.
          수량만 찾는 요청이 많다면 수량이 첫 열인 인덱스의 이득과 쓰기 비용을 실제 분포에서 비교하세요.
        </details>
        <TraceRecall nodes={["m-index"]}/>
      </>}
    </div>}
    <p className="muted">세 행을 사용한 관찰입니다. 데이터 분포, 통계, 버전에 따라 계획이 달라지며 실행 시간은 측정하지 않았습니다.</p>
  </section>;
}
