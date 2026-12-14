import {useState} from "react";
import evidence from "./joinEvidence.json";
import {TraceRecall} from "./TraceRecall";

const variants=[
 {id:"where",label:"WHERE로 결제 필터",reason:"2번은 대기 결제와 연결된 뒤 WHERE에서 제외됩니다. 3번의 NULL과 'PAID'를 비교하면 UNKNOWN이라 이 행도 남지 않습니다."},
 {id:"null",label:"OR로 NULL 허용",reason:"3번은 연결 자체가 없어 p.id가 NULL입니다. 2번은 대기 결제 13과 이미 연결됐으므로 두 조건이 모두 거짓입니다. WHERE에서 제외된 뒤에 NULL 행을 다시 만들어 주지 않습니다."},
 {id:"star",label:"ON으로 옮기고 COUNT(*)",reason:"결제 완료 건만 연결하면 2번과 3번 모두 오른쪽 열이 NULL인 행이 하나씩 생깁니다. COUNT(*)는 그 행도 셉니다."},
 {id:"match",label:"ON으로 옮기고 COUNT(p.id)",reason:"ON에서 완료 건만 연결하고 COUNT(p.id)로 NULL을 제외합니다. 결제 ID가 있는 두 건은 1번에 집계되고 나머지는 0건으로 남습니다."}
];
const customers=["완료 2건","대기 1건","결제 기록 없음"];
const missing="행 없음";
const goal=["2건","0건","0건"];
const options=[missing,"0건","1건","2건"];

export function JoinTrace({exercise}:{exercise?:"join"|"aggregate"}){
 const [index,setIndex]=useState(0);
 const [guesses,setGuesses]=useState(["",""]);
 const [shown,setShown]=useState(false);
 const variant=variants[index];
 const query=evidence.cases.find(row=>row.id===variant.id)!;
 function choose(i:number){setIndex(i);setGuesses(["",""]);setShown(false);}
 function actual(id:number){
  const row=query.rows.find(r=>r[0]===id);
  return row?row[1]+"건":missing;
 }
 return <section className="card execution-trace" aria-label="결제 집계 오류 실험">
  <p className="eyebrow">MySQL 8.4.6 · 고정 SELECT 실제 결과</p>
  <h2>결제 0건인 고객이 보고서에서 사라졌어요</h2>
  <p>세 고객을 모두 표시하고 완료된 결제만 세어야 합니다. 1번은 완료 2건, 2번은 대기 1건, 3번은 결제 기록이 없습니다.</p>
  <details><summary>실험용 고객과 결제 데이터 보기</summary><pre>{evidence.seed}</pre></details>
  <div className="trace-controls">{variants.map((v,i)=>
   <button key={v.id} aria-pressed={i===index} onClick={()=>choose(i)}>{v.label}</button>)}</div>
  <pre>{query.sql}</pre>
  <fieldset className="trace-prediction"><legend>두 고객의 결과를 예측하세요</legend>
   {guesses.map((guess,i)=><label key={i}>{i+2}번 고객 · {customers[i+1]}
    <select disabled={shown} value={guess} onChange={e=>setGuesses(guesses.map((g,j)=>i===j?e.target.value:g))}>
     <option value="">선택</option>{options.map(o=><option key={o}>{o}</option>)}
    </select>
   </label>)}
   <button disabled={shown||guesses.includes("")} onClick={()=>setShown(true)}>조회 기록과 대조</button>
  </fieldset>
  {shown&&<>
   <p role="status">예측 일치 {guesses.filter((g,i)=>g===actual(i+2)).length}/2 · {goal.every((g,i)=>g===actual(i+1))?"요구사항 충족":"요구사항 미충족"}</p>
   <table className="sql-result-comparison">
    <caption>고객별 비교 · 행 없음은 SQL 결과에서 누락된 고객입니다.</caption>
    <thead><tr><th>고객</th><th>예측</th><th>조회</th><th>요구</th></tr></thead>
    <tbody>{customers.map((_,i)=><tr key={i}>
     <th scope="row">{i+1}번</th><td>{guesses[i-1]||"—"}</td>
     <td className={actual(i+1)!==goal[i]?"sql-cell-diff":""}>{actual(i+1)}</td><td>{goal[i]}</td>
    </tr>)}</tbody>
   </table>
   <p>{variant.reason}</p>
   {index<variants.length-1?<button onClick={()=>choose(index+1)}>다음 수정안 예측</button>:<>
    <p>2번에 대기 결제가 하나 더 생겨도 결과가 같을지 설명해 보세요. API 응답에서 고객 누락과 결제 0건은 어떤 차이가 있을까요?</p>
    {exercise&&<p>아래 과제에서는 상품과 주문을 사용합니다. 대기 주문까지 모두 포함할 때 어떤 조건을 빼야 할까요?{" "}
     <button onClick={()=>document.getElementById("mysql-sql")?.focus()}>
      {exercise==="join"?"상품별 주문 ID 직접 조회하기":"상품별 주문 수 직접 집계하기"}
     </button>
    </p>}
    <TraceRecall nodes={["m-join","m-aggregate"]}/>
   </>}
  </>}
  <p className="muted">표는 조회 결과를 고객 목록과 대조한 것입니다. 설명은 SQL의 논리적 처리 순서이며 물리적 실행 계획을 측정하지 않았습니다. 예측은 저장되지 않습니다.</p>
 </section>;
}
