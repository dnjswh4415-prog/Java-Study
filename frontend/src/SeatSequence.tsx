import {useState} from "react";
import rows from "./seatSequence.json";

const reasons=[
  "새 예약이 좌석 두 개를 사용했습니다.",
  "같은 키와 수량으로 재전송해 같은 예약 ID를 받았습니다. 추가 차감이 없습니다.",
  "기존 예약과 수량이 다릅니다. 같은 키로 기존 예약을 변경할 수 없습니다.",
  "새로운 키이지만 남은 한 좌석으로는 두 자리를 예약할 수 없습니다.",
  "취소한 예약의 두 좌석이 돌아왔습니다.",
  "이미 취소한 예약입니다. 다시 복원하면 처음보다 좌석이 많아집니다.",
  "취소된 키를 다시 쓰면 지연된 원래 요청과 구별할 수 없습니다."
];

export function SeatSequence(){
  const [step,setStep]=useState(0);
  const [guess,setGuess]=useState("");
  const row=rows[step];
  const before=step===0?3:rows[step-1].stock;
  const path="/api/seats/reservations";
  function move(n:number){setStep(n);setGuess("");}
  return <section className="card execution-trace" aria-label="좌석 취소 참조 구현 복습">
    <h2>같은 요청을 두 번 보내면 좌석 수는?</h2>
    <p>고정 참조 구현의 Spring MockMvc와 H2에서 검증한 순서입니다. 상품 ID는 1로 표시합니다.
      제출 코드의 실행 결과와 별개이며 선택한 DB와 관계없이 H2 기록을 보여 줍니다.</p>
    <p>요청 {step+1}/{rows.length} · 요청 전 남은 좌석 {before}</p>
    <pre>{row.method==="POST"?"POST "+path+"\n"+JSON.stringify({productId:1,quantity:row.quantity,requestKey:row.key},null,2)
      :"DELETE "+path+"/1/"+row.key}</pre>
    <fieldset className="trace-prediction"><legend>처리 후 남은 좌석을 예측하세요.</legend>
      {[0,1,2,3,5].map(n=><button key={n} aria-pressed={guess===String(n)} onClick={()=>setGuess(String(n))}>{n}석</button>)}
    </fieldset>
    {guess && <div role="status" className="trace-explanation">
      <strong>{Number(guess)===row.stock?"예측 일치":"예측 불일치"} · HTTP {row.status} {row.code} · {before} → {row.stock}석</strong>
      <p>{reasons[step]}</p>
      {step===rows.length-1&&<p>취소 직후 새 키로 한 자리를 예약하고 같은 요청을 재전송한다면 응답 ID와 남은 좌석은 어떻게 될까요? 두 값을 검증하는 테스트를 작성해 보세요.</p>}
    </div>}
    <div className="trace-controls">
      <button disabled={!step} onClick={()=>move(step-1)}>이전 좌석 요청</button>
      <button disabled={!guess||step===rows.length-1} onClick={()=>move(step+1)}>다음 좌석 요청</button>
      <button onClick={()=>move(0)}>좌석 복습 초기화</button>
    </div>
  </section>;
}
