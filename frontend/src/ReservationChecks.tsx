import {useState} from "react";
import examples from "./reservationChecks.json";

const fields = ["status", "response", "stock", "rows"] as const;
type Field = typeof fields[number];
type Choices = Partial<Record<Field,string>>;
const labels = {status:"HTTP 상태", response:"응답 본문", stock:"남은 재고", rows:"예약 행 수"};
const options = {
  status:["200","201","400","409"],
  response:["SAME_ID","NEW_ID","STOCK_CONFLICT","KEY_CONFLICT"],
  stock:["0","2","3","5","7"],
  rows:["0","1","2"],
};
function describe(value:string){
  if(value==="SAME_ID")return "첫 예약과 같은 ID";
  if(value==="NEW_ID")return "새 예약 ID";
  return value;
}

export function ReservationChecks(){
  const [index,setIndex]=useState(0);
  const [choices,setChoices]=useState<Choices>({});
  const [revealed,setRevealed]=useState(false);
  const example=examples[index];
  const replay=example.quantity===2;
  const selected=fields.filter(field=>choices[field]);
  const wrong=selected.filter(field=>choices[field]!==String(example[field]));
  const faults={
    status:"상태만 200으로 응답",
    response:replay?"다른 예약 ID를 반환":"오류 코드를 STOCK_CONFLICT로 반환",
    stock:"재고를 한 번 더 차감해 "+(5-example.quantity)+"개가 남음",
    rows:"내부에서 다른 키로 잘못 저장해 예약이 2건이 됨"
  };
  return <details className="card">
    <summary>JUnit 검증 설계 연습 · HTTP 상태만 확인해도 될까요?</summary>
    <p>고정 참고 구현의 Spring MockMvc와 H2 결과를 사용합니다. 내 제출 코드나 선택한 DB를 다시 실행하지 않으며 점수와 복습 기록에 반영하지 않습니다.</p>
    <h3>{replay?"1. 동일한 요청 재전송":"2. 같은 키로 수량 변경"}</h3>
    <p>각 문제는 새 상품의 재고 7개로 시작합니다. POST /api/reservations로 키 order-1, 수량 2를 보내 예약 한 건이 생성됐습니다.</p>
    <p>같은 상품과 키로 수량 {example.quantity}를 다시 보냅니다. 두 번째 요청 뒤 무엇을 검사할지 고르고 기대값을 지정하세요.</p>
    <div className="lesson-grid">
      {fields.map(field=><label key={field}>{labels[field]}
        <select value={choices[field]??""} onChange={e=>{
          setChoices({...choices,[field]:e.target.value});
          setRevealed(false);
        }}>
          <option value="">검사하지 않음</option>
          {options[field].map(value=><option key={value} value={value}>{describe(value)}</option>)}
        </select>
      </label>)}
    </div>
    <button disabled={!selected.length} onClick={()=>setRevealed(true)}>검증 결과 비교</button>
    {revealed&&<div aria-live="polite">
      <h4>참고 구현에서 확인한 결과</h4>
      <ul>{fields.map(field=><li key={field}>{labels[field]} · {describe(String(example[field]))}
        {" · "}{!choices[field]?"검사 생략":wrong.includes(field)?"예상과 다름":"일치"}</li>)}</ul>
      {wrong.length?<p>현재 기대값은 정상 구현에서도 실패합니다. 요청 키와 수량이 각각 같은지 확인하고 기대값을 수정해 보세요.</p>:<>
        <h4>가상 결함별 검출 여부</h4>
        <p>한 항목만 바뀐다고 가정한 교육용 비교입니다. 결함 프로그램을 실행하지 않습니다.</p>
        <ul>{fields.map(field=><li key={field}>{faults[field]} · {choices[field]?"검출":"놓침"}</li>)}</ul>
        <p>HTTP 상태는 응답의 일부입니다. 응답이 맞아도 재고와 예약이 잘못 저장될 수 있어 요청 후 DB를 다시 조회합니다.</p>
      </>}
      <details>
        <summary>MockMvc와 JUnit 검증문 예시 보기</summary>
        <p>second는 두 번째 요청 결과, firstId는 첫 예약 ID, id는 상품 ID입니다. 아래는 네 항목을 모두 검사하는 예시입니다.</p>
        <pre style={{whiteSpace:"pre-wrap",overflowWrap:"anywhere"}}>{[
          "second.andExpect(status().is("+example.status+"));",
          replay?'second.andExpect(jsonPath("$.id").value(firstId));':'second.andExpect(jsonPath("$.code").value("KEY_CONFLICT"));',
          "assertEquals("+example.stock+", products.findById(id).orElseThrow().getStock());",
          "assertEquals("+example.rows+", reservations.count());"
        ].join("\n")}</pre>
      </details>
      <button onClick={()=>{setChoices({});setRevealed(false);setIndex(replay?1:0);}}>
        {replay?"수량 변경에 적용하기":"재전송 다시 연습하기"}
      </button>
    </div>}
  </details>;
}
