import type {Result,Task} from "./api";
import {diagnosticAt} from "./JavaDiagnostic";

type SampleRun={source:string;revision:string;taskId:number;states:string[];outputs:string[]};
type History={previous?:SampleRun;latest:SampleRun}|null;

// Only keep the last two public runs in the mounted task. Never retain coach tokens,
// diagnostics, full submission feedback or results from a different task.
export function recordSample(history:History,task:Task,source:string,result:Result):History{
 const count=task.samples.length;
 const {passedTests:passed,sampleOutputs:outputs,sampleDiagnostic:diagnostic,sampleDifference:diff}=result;
 if(task.language!=="JAVA"||task.id!==result.taskId||result.saved||result.id!=null||
    result.totalTests!==count||!count||!Array.isArray(outputs)||!Number.isInteger(passed)||
    passed<0||passed>count||result.correct!==(passed===count))return null;
 const mismatch=diff?.sample===passed+1&&outputs.length===passed+1&&!diagnostic;
 const stopped=!!diagnostic&&outputs.length===passed&&!diff;
 if(result.correct?(outputs.length!==count||diagnostic||diff):(!mismatch&&!stopped))return null;
 const phase=diagnostic?diagnosticAt(source,diagnostic)?.phase:null;
 const states=task.samples.map((_,i)=>i<passed?"통과":i>passed?"미실행":
   mismatch?"출력 불일치":phase?phase+" 오류 추정":"실행 중단");
 const latest={taskId:task.id,revision:task.revision,source,states,outputs};
 const last=history?.latest;
 return last&&last.taskId===task.id&&last.revision===task.revision&&last.states.length===count
   ?{previous:last,latest}:{latest};
}

export function changedBlock(before:string,after:string){
 const a=before.split(/\r\n?|\n/),b=after.split(/\r\n?|\n/);
 let start=0,end=0;
 while(start<a.length&&start<b.length&&a[start]===b[start])start++;
 if(start===a.length&&start===b.length)return null;
 while(end<a.length-start&&end<b.length-start&&a[a.length-end-1]===b[b.length-end-1])end++;
 function excerpt(lines:string[]){
  return lines.slice(start,lines.length-end).map((line,i)=>(start+i+1)+"  "+line).join("\n");
 }
 return {before:excerpt(a),after:excerpt(b)};
}

export function SampleRepair({history,clear}:{history:History;clear:()=>void}){
 if(!history?.previous)return null;
 const {previous,latest}=history;
 const block=changedBlock(previous.source,latest.source);
 const changes=latest.states.map((now,i)=>{
  const was=previous.states[i];
  if(now==="미실행")return "이번 결과 미확인";
  if(was==="미실행")return "이번에 처음 확인";
  if(now===was)return "상태 유지";
  if(was==="통과")return "다시 실패";
  if(now==="통과")return block?"수정 후 통과":"재실행 통과";
  return "실패 유형 변경";
 });
 return <section className="card" aria-label="공개 예제 수정 비교">
  <h3>직전 실행과 비교</h3>
  <table className="sql-result-comparison">
   <thead><tr><th>예제</th><th>직전</th><th>이번</th><th>변화</th></tr></thead>
   <tbody>{changes.map((change,i)=><tr key={i}><th scope="row">{i+1}</th>
    <td>{previous.states[i]}</td><td>{latest.states[i]}</td><td>{change}</td></tr>)}</tbody>
  </table>
  {block?<details><summary>바꾼 코드 구간 보기</summary>
   <p>첫 차이부터 마지막 차이까지 표시합니다. 중간에 같은 줄이 포함될 수 있습니다.</p>
   <h4>직전 코드</h4><pre>{block.before||"해당 줄 없음"}</pre>
   <h4>이번 코드</h4><pre>{block.after||"해당 줄 없음"}</pre>
  </details>:<p>줄바꿈 형식을 제외하고 같은 코드입니다. 결과가 달라졌다면 실행 조건을 확인하세요.</p>}
  {latest.outputs.map((value,i)=>i<previous.outputs.length&&value!==previous.outputs[i]?
   <details key={i}><summary>예제 {i+1}의 출력 변화</summary>
    <h4>직전 출력</h4><pre>{previous.outputs[i]||"출력 없음"}</pre>
    <h4>이번 출력</h4><pre>{value||"출력 없음"}</pre>
   </details>:null)}
  <p>{changes.includes("다시 실패")?"이전에 통과했던 입력부터 다시 따라가세요. 바꾼 조건식이 그 입력에서도 참인가요?":
    latest.states.every(s=>s==="통과")&&!block?"공개 예제에서 확인하지 못한 경계값을 하나 만들어 보세요.":
    latest.states.every(s=>s==="통과")?"수정한 줄이 결과를 바꾼 이유를 말하고 공개 입력에 없는 경계값을 하나 만들어 보세요.":
    "처음 멈춘 예제에서 바꾼 줄 직전의 변수와 기대값을 적어 보세요."}</p>
  <p className="muted">첫 실패 뒤의 예제는 실행되지 않습니다. 비교 기록은 이 문제 화면의 메모리에만 남습니다.</p>
  <button onClick={clear}>비교 기록 지우기</button>
 </section>;
}
