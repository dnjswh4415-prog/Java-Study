const prompts={
  "deep-equality":"같은 객체를 넘겨도 조회가 실패했던 이유를 설명해 보세요.",
  "advanced-hashmap":"서로 다른 키의 해시가 같으면 어떤 비교가 필요할까요?",
  "advanced-functional":"지역 변수 재대입과 객체 필드 변경은 왜 다르게 처리될까요?",
  "advanced-stream":"첫 결과만 필요한 경우와 전부 필요한 경우의 호출 순서를 설명해 보세요.",
  "advanced-concurrency":"공유 값을 읽은 뒤 다른 작업이 값을 바꾸면 어떤 문제가 생길까요?",
  "s-ioc":"컨테이너 없이 주문 서비스에 테스트 대역을 전달해 보세요.",
  "s-boot":"시작 작업이 지연되면 준비 완료 시점이 어떻게 달라질까요?",
  "s-jpa":"관리 객체의 값과 JDBC 조회가 달랐던 시점을 설명해 보세요.",
  "s-transaction":"감사 기록에서 예외가 발생하면 어떤 변경이 남을까요?",
  "m-join":"결제 상태 조건을 ON과 WHERE에 두면 어떤 고객이 남을까요?",
  "m-aggregate":"COUNT(*)와 COUNT(p.id)가 다른 값을 내는 행을 설명해 보세요.",
  "m-index":"실행 계획에서 후보 인덱스와 선택한 인덱스를 구분해 보세요.",
  "m-transaction":"두 연결에서 같은 행의 수량이 달랐던 이유를 설명해 보세요.",
  "m-locking":"일반 조회가 성공해도 잠금 조회가 실패하는 조건을 떠올려 보세요."
};

export function TraceRecall({nodes}:{nodes:(keyof typeof prompts)[]}){
  return <aside className="trace-explanation" aria-label="실행 후 인출 연습">
    <h3>기록을 덮고 설명해 보기</h3>
    {nodes.map(node=><p key={node}>{prompts[node]}{" "}
      <a href={"#/retention/"+node}>관련 단원 인출 시험으로 이동</a></p>)}
    <small>시험에서 답안을 제출하고 자기평가하면 기존 복습 일정에 반영됩니다. 실행 기록을 보는 것만으로는 점수가 쌓이지 않습니다.</small>
  </aside>;
}
