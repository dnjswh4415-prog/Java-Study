import {useState} from "react";
import examples from "./httpJourney.json";
import "./httpJourney.css";

type Example=typeof examples[number];
type Frame={label:string;source:string;code:string;why:string};

function frames(row:Example):Frame[]{
  const q=row.quantity;
  const steps:Frame[]=[
    {label:"요청",source:"MockMvc → DispatcherServlet",
      code:`POST /api/reservations\n{"productId": 1, "quantity": ${q}, "requestKey": "order-1"}`,
      why:"Spring MVC가 주소와 HTTP 방식으로 create 메서드를 찾습니다. 메서드를 선택해도 아직 본문을 실행하지 않았습니다."},
    {label:"입력 검사",source:"ReservationController.Request",
      code:"@Valid @RequestBody Request r\n@Min(1) @Max(1000) Integer quantity",
      why:q===0?"0은 최솟값 1보다 작습니다. 요청 객체 검증에서 예외가 발생해 컨트롤러 본문에 진입하지 않습니다.":"JSON을 요청 객체로 바꿉니다. 수량은 1~1000 사이입니다. 실제 재고가 충분한지는 여기서 알 수 없습니다."}
  ];
  const methods:Record<string,Frame>={
    controller:{label:"컨트롤러",source:"ReservationController.create",
      code:"return service.reserve(r.productId(), r.quantity(), r.requestKey());",
      why:"HTTP 입력을 상품 ID, 수량, 요청 키로 나눠 서비스에 전달합니다."},
    service:{label:"서비스",source:"ReservationService.reserve",
      code:"@Transactional\npublic ReservationView reserve(long productId, int quantity, String requestKey)",
      why:"서비스 프록시를 통해 트랜잭션이 시작됩니다. 상품 조회와 예약 기록을 한 작업으로 묶습니다."},
    lock:{label:"상품 조회",source:"ProductRepository.lockById",
      code:"@Lock(LockModeType.PESSIMISTIC_WRITE)\nOptional<Product> lockById(@Param(\"id\") long id);",
      why:"상품 행을 변경할 목적으로 잠그고 재고 5개를 읽습니다. 이 실습은 동시 요청의 대기 시간까지 측정하지 않습니다."},
    lookup:{label:"중복 조회",source:"ReservationRepository",
      code:"reservations.findByProductIdAndRequestKey(productId, requestKey)",
      why:"같은 상품과 키로 만든 예약이 있는지 확인합니다. 매 실습은 예약 0건에서 출발하므로 새 예약을 시도합니다."},
    save:{label:"예약 저장",source:"ReservationRepository.saveAndFlush",
      code:"reservations.saveAndFlush(new Reservation(productId, requestKey, quantity));",
      why:"예약 저장과 변경 내용을 DB에 반영합니다. flush 뒤에도 예외가 발생하면 롤백할 수 있습니다. 이 경우 감사 기록도 성공해 서비스가 정상 종료됩니다."}
  };
  for(const call of row.calls){
    steps.push(methods[call]);
    if(call==="lookup")steps.push({label:"재고 확인",source:"Product.take",
      code:'if (amount > stock) throw new ReservationError(409, "STOCK_CONFLICT");\nstock -= amount;',
      why:q>5?"6개를 요청했지만 5개뿐입니다. 차감 전에 예외가 발생합니다. 트랜잭션이 롤백되고 예약 저장은 호출되지 않습니다.":"5개에서 2개를 뺍니다. 관리 중인 상품 객체의 재고는 3개입니다. 아직 커밋 전입니다."});
  }
  if(row.code)steps.push({label:"예외 처리",source:row.status===400?"ApiErrors.validation":"ApiErrors.domain",
    code:row.status===400?'@ExceptionHandler(MethodArgumentNotValidException.class)':'@ExceptionHandler(ReservationError.class)',
    why:row.status===400?"입력 형식과 범위가 잘못됐으므로 400으로 응답합니다. 수량을 1 이상으로 수정해 보세요.":"수량 자체는 유효하지만 현재 재고와 충돌해 409로 응답합니다. 재고를 확인하고 수량을 조정하세요."});
  steps.push({label:"응답",source:"HTTP 응답 · 처리 후 H2 조회",
    code:row.code?`HTTP ${row.status}\n{"code": "${row.code}"}`:
      `HTTP 201 Created\n{"id": 1, "productId": 1, "quantity": ${q}, "requestKey": "order-1"}`,
    why:row.code?"다시 조회해 보니 상품 재고와 예약 건수는 변하지 않았습니다.":"트랜잭션이 커밋된 뒤 생성 결과를 반환합니다. H2를 다시 조회해 재고와 예약 건수를 확인했습니다."});
  return steps;
}

export function HttpJourney(){
  const [row,setRow]=useState(examples[0]);
  const [guess,setGuess]=useState<number>();
  const [index,setIndex]=useState(0);
  const steps=frames(row),frame=steps[index],last=index===steps.length-1;
  function start(example:Example){setRow(example);setGuess(undefined);setIndex(0);}
  return <section className="http-journey" aria-label="Spring 예약 요청 추적">
    <a href="#/execution-trace">← 실행 흐름 목차</a>
    <h1>예약 요청은 어디까지 갈까요?</h1>
    <p>항상 재고 5개, 예약 0건에서 시작합니다. 요청할 수량을 고르세요.</p>
    <div className="http-buttons">
      {examples.map(item=><button key={item.quantity} aria-pressed={row===item} onClick={()=>{if(row!==item)start(item);}}>{item.quantity}개 요청</button>)}
    </div>
    <div className="card http-card">
      {guess===undefined?<fieldset>
        <legend>수량 {row.quantity}개로 요청을 보내면 어떤 응답이 올까요?</legend>
        <div className="http-buttons">{["201 생성 성공","400 잘못된 요청","409 상태 충돌"].map(answer=>
          <button key={answer} onClick={()=>setGuess(parseInt(answer))}>{answer}</button>)}</div>
        <p>먼저 예상하면 실제 호출 순서를 한 단계씩 볼 수 있습니다.</p>
      </fieldset>:<>
        <div className="http-rail" aria-label="요청 진행 순서">
          {steps.map((s,i)=><button key={s.label} disabled={i>index+1} aria-current={index===i?"step":undefined}
            onClick={()=>setIndex(i)}>{i+1} {s.label}</button>)}
        </div>
        <div className="http-buttons">
          <button disabled={!index} onClick={()=>setIndex(index-1)}>이전 단계</button>
          {!last?<button className="primary" onClick={()=>setIndex(index+1)}>다음 단계 →</button>:
            <button className="primary" onClick={()=>start(examples[(examples.indexOf(row)+1)%examples.length])}>다른 수량으로 예측</button>}
          <button onClick={()=>start(row)}>처음부터</button>
        </div>
        <div aria-live="polite" className="http-frame">
          <small>{index+1} / {steps.length} 단계 · {frame.label}</small>
          <h2>{frame.source}</h2><pre>{frame.code}</pre>
          <p>{frame.why}</p>
          {last?<div className="http-result">
            <strong>{guess===row.status?"예측 일치":"예측과 다릅니다"} · 예상 {guess} / 실제 {row.status}</strong>
            <div>재고 5 → {row.stock}개 · 예약 0 → {row.rows}건</div>
          </div>:<p className="muted">다음 위치 → {steps[index+1].label}</p>}
        </div>
        {last&&<div className="http-links"><a href="#/spring/mvc">Spring MVC 복습</a>
          <a href="#/spring-project/reservation-api/H2">예약 API 직접 구현 →</a></div>}
      </>}
    </div>
    <p className="muted">고정 Spring 참고 구현의 MockMvc와 H2로 확인한 호출 순서와 결과입니다. 코드 발췌와 단계 설명은 학습용이며 ID는 예시로 1을 사용합니다. 실제 서버에 요청을 보내거나 학습 기록을 변경하지 않습니다.</p>
  </section>;
}
