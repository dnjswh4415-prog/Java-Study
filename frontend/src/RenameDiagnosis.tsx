import {useState} from "react";
import evidence from "./renameEvidence.json";

const candidates={
  flushOnly:{
    label:"변경한 뒤 저장소에서 flush 호출",
    code:"public Result flushOnly(long id) {\n    Result result = outside(id);\n    repo.flush();\n    return result;\n}",
    why:"조회용 트랜잭션이 끝나면서 객체는 준영속 상태가 됐습니다. 새 트랜잭션에서 flush를 호출해도 이미 분리된 객체를 다시 관리하지 않습니다."
  },
  boundary:{
    label:"호출자가 트랜잭션 메서드를 직접 호출",
    code:"@Transactional\npublic Result boundary(long id) {\n    return outside(id);\n}",
    why:"외부 호출이 Spring 프록시를 지나면서 트랜잭션이 열립니다. 조회와 변경이 같은 영속성 컨텍스트에서 이뤄져 커밋 시 변경이 반영됩니다."
  },
  internal:{
    label:"같은 객체에서 트랜잭션 메서드 호출",
    code:"public Result internal(long id) {\n    return this.boundary(id);\n}\n@Transactional\npublic Result boundary(long id) {\n    return outside(id);\n}",
    why:"internal 진입 시 트랜잭션이 없고 this.boundary 호출은 프록시를 통과하지 않습니다. 이 설정에서는 메서드의 애너테이션만으로 새 트랜잭션이 열리지 않습니다."
  }
};
type Patch=keyof typeof candidates;

export function RenameDiagnosis(){
  const [patch,setPatch]=useState<Patch>();
  const [prediction,setPrediction]=useState("");
  const [shown,setShown]=useState(false);
  const observed=patch && evidence[patch];
  return <section className="card execution-trace" aria-label="상품명 변경 오류 실습">
    <p className="eyebrow">Spring Boot · Hibernate · H2 고정 테스트 결과</p>
    <h2>응답은 Book인데 다시 조회하면 Pen인 이유는?</h2>
    <p>초기 이름은 Pen입니다. 트랜잭션이 없는 호출자가 Spring 빈의 outside를 호출합니다.
      이 실험은 Open EntityManager in View를 끈 상태입니다.</p>
    <pre>{`public Result outside(long id) {
    Item item = repo.findById(id).orElseThrow();
    item.rename("Book");
    return new Result(item.getName(), em.contains(item));
}`}</pre>
    <p>반환값 {evidence.outside.returned} · 호출 종료 후 JDBC 조회 {evidence.outside.stored}</p>
    <fieldset className="trace-prediction">
      <legend>저장된 이름도 바꾸려면 어떤 수정을 적용할까요?</legend>
      {(Object.keys(candidates) as Patch[]).map(key=><button key={key} aria-pressed={key===patch}
        onClick={()=>{setPatch(key);setPrediction("");setShown(false);}}>{candidates[key].label}</button>)}
    </fieldset>
    {patch && <><pre>{candidates[patch].code}</pre>
      <p>호출자가 이제 <code>probe.{patch}(id)</code>를 호출합니다. 매번 새 상품으로 실험했습니다.</p>
      <label>JDBC 재조회 예측 <select value={prediction} onChange={e=>{setPrediction(e.target.value);setShown(false);}}>
        <option value="">선택하세요</option><option>Book</option><option>Pen</option>
      </select></label>
      <button disabled={!prediction} onClick={()=>setShown(true)}>실험 기록과 비교</button>
    </>}
    {shown && patch && observed && <div className="trace-explanation" role="status">
      <strong>{prediction===observed.stored?"예측 일치":"예측 불일치"} · {observed.stored==="Book"?"저장 성공":"변경 미반영"}</strong>
      <p>변경 직후 em.contains(item) = {String(observed.managed)} · 반환값 {observed.returned} · JDBC 재조회 {observed.stored}</p>
      <p>{candidates[patch].why}</p>
      <p>회귀 테스트에서는 반환값만 비교하면 세 경우가 모두 통과합니다. 서비스 호출이 끝난 뒤 별도 조회로 확인하세요.
        테스트 전체를 트랜잭션으로 감싸면 원래 없던 경계가 생길 수 있습니다.</p>
    </div>}
    <p className="muted">RenameDiagnosisTest에서 기록한 결과입니다. 화면에서 코드를 실행하거나 학습 점수를 저장하지 않습니다.</p>
  </section>;
}
