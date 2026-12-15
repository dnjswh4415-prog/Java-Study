import {useState} from "react";
import {api} from "./api";

const signals={
 NULL_VALUE:["NullPointerException","참조를 읽기 직전의 값을 추적하세요. 조회 결과가 없을 때도 같은 줄을 실행하나요?"],
 INDEX:["인덱스 범위 오류","첫 반복과 마지막 반복에서 인덱스와 길이를 적어 보세요. 길이가 0일 때도 원소를 읽나요?"],
 PARSE:["NumberFormatException","변환 직전의 문자열을 확인하세요. 빈 값과 int 범위를 넘는 숫자를 어떻게 구분하나요?"],
 INPUT:["NoSuchElementException","다음 입력이나 원소가 없는 경우를 만들어 보세요. 값을 꺼내기 전에 무엇을 확인해야 할까요?"],
 ARITHMETIC:["ArithmeticException","연산 직전의 피연산자와 타입을 확인하세요. 0과 경계값에서 어느 연산이 실패할 수 있나요?"],
 CAPTURE:["람다 캡처 컴파일 오류","람다가 읽는 지역변수를 다시 대입한 줄을 찾으세요. 객체 필드만 바꾸면 결과가 어떻게 달라질까요?"],
 TYPES:["타입 불일치 컴파일 오류","대입할 변수와 오른쪽 식의 타입을 각각 적어 보세요. 값을 잃지 않고 변환할 수 있나요?"],
 SYMBOL:["이름을 찾지 못한 컴파일 오류","사용한 이름과 선언을 짝지어 보세요. 선언 범위, 대소문자, import를 확인하세요."],
 OUTPUT:["출력 불일치","가장 작은 입력부터 손으로 예상 출력을 적으세요. 공개 예제에서 값, 순서, 공백 중 처음 다른 지점을 찾아보세요."]
};
const states={RETURNED:"통과 후 같은 유형 재발",CURRENT:"최근 제출에서 관찰",OTHER_FAILURE:"최근 미통과 · 다른 유형 또는 미분류",PASSED:"최근 전체 통과"};
type Exercise={id:number;title:string;occurrences:number;state:keyof typeof states};
type Group={signal:keyof typeof signals;lesson:string;title:string;occurrences:number;days:number;lastSeen:string;exercises:Exercise[]};
type Report={submissions:number;unclassified:number;groups:Group[]};

function Review({group:g,taskId}:{group:Group;taskId?:number}){
 const [label,prompt]=signals[g.signal];
 const focus=g.exercises.find(e=>e.id===taskId)??g.exercises[0];
 return <article className="card">
  <h4>{label} · {g.occurrences}회</h4>
  <p>발생한 날짜 {g.days}일 · 문제 {g.exercises.length}개 · 마지막 관찰 {g.lastSeen}</p>
  <ul>{g.exercises.map(e=><li key={e.id}>
   <a href={"#/practice/"+e.id}>{e.title}</a> · {e.occurrences}회 · {states[e.state]}
  </li>)}</ul>
  <p><strong>확인할 개념 · {g.title}</strong></p>
  <p>{prompt}</p>
  <div className="actions">
   <a href={"#/books/"+g.lesson}>개념 다시 읽기</a>
   <a href={"#/retention/"+g.lesson}>인출·응용 문제 풀기</a>
   <a href={"#/interview/"+g.lesson}>면접 질문으로 설명하기</a>
   {focus.state!=="PASSED"&&<a href={"#/practice/"+focus.id}>코드 다시 점검하기</a>}
  </div>
 </article>;
}

export function JavaErrorPatterns({taskId}:{taskId?:number}){
 const [report,setReport]=useState<Report|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState(false);
 async function load(){
  if(busy)return;
  setBusy(true);setError(false);setReport(null);
  try{
   const data=await api<Report>("/insights/java-errors");
   if(!Array.isArray(data?.groups))throw Error();
   setReport(data);
  }catch{setError(true);}finally{setBusy(false);}
 }
 const relevant=report?.groups.filter(g=>taskId==null||g.exercises.some(e=>e.id===taskId))??[];
 const repeated=relevant.filter(g=>g.occurrences>=2);
 const single=relevant.filter(g=>g.occurrences===1);
 const card=(g:Group)=><Review key={g.signal+":"+g.lesson} group={g} taskId={taskId}/>;
 return <section className="card" aria-label="내 Java 오류 분석">
  <h3>{taskId?"이 문제와 연결된 오류":"반복되는 Java 오류"}</h3>
  <p>현재 버전의 전체 제출 기록만 봅니다. 같은 유형이 두 번 이상 관찰되면 반복으로 표시합니다.</p>
  <button disabled={busy} onClick={load}>{busy?"조회 중…":report?"오류 기록 다시 조회":"Java 오류 기록 분석"}</button>
  {error&&<p role="alert">오류 기록을 불러오지 못했습니다. 잠시 후 다시 조회하세요.</p>}
  {report&&<>
   <p>Java 전체 제출 {report.submissions}건 · 유형을 구분하지 못한 미통과 {report.unclassified}건</p>
   <p className="muted">진단 문구는 프로그램 출력의 영향을 받습니다. 같은 유형이어도 원인은 다를 수 있습니다. 최근 통과는 해당 문제의 테스트 범위에 한정됩니다.</p>
   {taskId&&<p>이 문제에서 관찰한 유형을 다른 문제의 기록과 함께 표시합니다.</p>}
   {!report.submissions?<p>아직 비교할 전체 제출 기록이 없습니다.</p>:!repeated.length&&<p>두 번 이상 확인된 유형이 없습니다.</p>}
   {repeated.slice(0,3).map(card)}
   {repeated.length>3&&<details><summary>다른 반복 유형 {repeated.length-3}개</summary>{repeated.slice(3).map(card)}</details>}
   {single.length>0&&<details><summary>한 번만 관찰된 유형 {single.length}개</summary>{single.map(card)}</details>}
   <button onClick={()=>setReport(null)}>오류 분석 접기</button>
  </>}
 </section>;
}
