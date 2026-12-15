import {useEffect,useState} from "react";
import {api} from "./api";

type Props={taskId:string;code:string;busy:boolean;enabled:boolean;setBusy:(busy:boolean)=>void};
type Comparison={completed:boolean;output:string;firstDifference:number|null};

export function ExamPractice({taskId,code,busy,enabled,setBusy}:Props){
 const [input,setInput]=useState(""),[expected,setExpected]=useState("");
 const [result,setResult]=useState<Comparison|null>(null),[error,setError]=useState(false);
 useEffect(()=>{setResult(null);setError(false);},[code]);
 const tooLong=[code,input,expected].some((s,i)=>new TextEncoder().encode(s).length>(i===0?5000:3000));
 async function run(){
  setBusy(true);setResult(null);setError(false);
  try{
   setResult(await api<Comparison>("/blank-exam/"+taskId+"/practice","POST",{code,input,expected}));
  }catch{setError(true);}finally{setBusy(false);}
 }
 return <details className="card">
  <summary>제출 전 직접 테스트하기</summary>
  <p>요구사항에서 허용되는 마지막 값과 거절되는 첫 값을 골라 보세요. 실패 뒤에도 유지돼야 하는 상태는 무엇인가요?</p>
  <p>입력과 예상 출력은 각각 UTF-8 3000바이트까지입니다. 빈칸은 빈 입력이나 출력으로 비교합니다. 전체 출력 양끝의 공백과 줄바꿈 형식 차이는 무시합니다.</p>
  <label>내 테스트 입력<textarea rows={4} value={input} disabled={busy} onChange={e=>{setInput(e.target.value);setResult(null);setError(false);}}/></label>
  <label>내 예상 출력<textarea rows={4} value={expected} disabled={busy} onChange={e=>{setExpected(e.target.value);setResult(null);setError(false);}}/></label>
  {tooLong&&<p role="alert">코드 5000바이트 또는 입력·예상 출력 각각 3000바이트 제한을 초과했습니다.</p>}
  <button disabled={!enabled||busy||!code.trim()||tooLong} onClick={run}>내 코드 격리 실행</button>
  <p>실제 Java 실행 결과를 내 예상과 비교합니다. 시험 기록과 7일·30일 일정에는 반영되지 않습니다.</p>
  {error&&<p role="alert">실행 요청에 실패했습니다. 입력과 격리 채점 환경을 확인하세요.</p>}
  {result&&<div role="status">
   <strong>{!result.completed?"실행 미완료 · 진단 확인":result.firstDifference
    ? "처음 다른 줄 · "+result.firstDifference+"번째 줄"
    : "내 예상과 일치 · 요구사항 충족 여부는 전체 시험에서 확인하세요."}</strong>
   {result.completed&&result.firstDifference&&<p>해당 줄을 만드는 요청 직전의 상태를 적고, 예상과 코드 중 어느 쪽이 요구사항과 다른지 확인하세요.</p>}
   <h4>{result.completed?"실제 출력":"실행 진단"}</h4>
   <pre style={{whiteSpace:"pre-wrap",overflowWrap:"anywhere"}}>{result.output||"(출력 없음)"}</pre>
  </div>}
 </details>;
}
