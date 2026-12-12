import React,{useState} from "react";
import {api} from "./api";
import {failureHint} from "./commerceFeedback";
type Attempt={id:string;stage:number;engine:string;status:string;createdAt:string};
type Detail={files:Record<string,string>;cases:{id:string;status:string}[]};
type Selection={attemptId:string;file:string;fromLine:number;toLine:number;caseId:string};
type Evidence=Selection&{stage:number;revision:string;engine:string;status:string;passed:number;total:number;sourceHash:string;baselineId:string|null;fileChange:string;caseStatus:string;excerpt:string};
type Preview={evidence:Evidence;evidenceHash:string;localReady:boolean};
type Review={evidenceHash:string;attemptId:string;sourceHash:string;file:string;caseId:string;model:string;finding:{quote:string;fromLine:number;toLine:number;observation:string;question:string;nextCheck:string};inputTokens:number|null;outputTokens:number|null;status:string};
const ROOT="/commerce-evolution";
export function CommerceCodeReview({history}:{history:Attempt[]}){
 const [id,setId]=useState(""),[detail,setDetail]=useState<Detail|null>(null),[file,setFile]=useState(""),[caseId,setCaseId]=useState(""),[from,setFrom]=useState(1),[to,setTo]=useState(1),[preview,setPreview]=useState<Preview|null>(null),[consent,setConsent]=useState(false),[review,setReview]=useState<Review|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 function invalidate(){setPreview(null);setConsent(false);setReview(null);setError("");}
 function selectFile(name:string,d:Detail){setFile(name);setFrom(1);setTo(Math.min(40,(d.files[name]||"").split(/\r\n|[\n\r\v\f\u0085\u2028\u2029]/).length));invalidate();}
 async function load(){
  if(!id||busy)return;setBusy(true);invalidate();setDetail(null);
  try{const d=await api<Detail>(ROOT+"/history/"+encodeURIComponent(id));setDetail(d);selectFile(Object.keys(d.files).sort()[0]||"",d);setCaseId(d.cases.find(c=>c.status==="FAIL")?.id||d.cases.find(c=>c.status==="ERROR")?.id||d.cases[0]?.id||"");}
  catch{setError("저장된 제출을 불러오지 못했습니다.");}finally{setBusy(false);}
 }
 const lineCount=detail&&file?(detail.files[file]||"").split(/\r\n|[\n\r\v\f\u0085\u2028\u2029]/).length:0;
 const selection={attemptId:id,file,fromLine:from,toLine:to,caseId};
 const valid=!!detail&&!!file&&!!caseId&&Number.isInteger(from)&&Number.isInteger(to)&&from>=1&&to>=from&&to<=lineCount&&to-from<80;
 async function prepare(){
  if(!valid||busy)return;setBusy(true);invalidate();
  try{setPreview(await api<Preview>(ROOT+"/code-review/preview","POST",selection));}
  catch{setError("제출 해시, 계약 기록 또는 선택 범위를 확인하세요. 최대 80줄·UTF-8 4000바이트입니다.");}finally{setBusy(false);}
 }
 async function request(){
  if(!preview?.localReady||!consent||busy)return;setBusy(true);setConsent(false);setReview(null);setError("");
  try{const v=await api<Review>(ROOT+"/code-review","POST",{selection,evidenceHash:preview.evidenceHash,consent:true});if(v.evidenceHash!==preview.evidenceHash||v.attemptId!==id||v.sourceHash!==preview.evidence.sourceHash||v.file!==file||v.caseId!==caseId||v.status!=="UNVERIFIED_LOCAL_MODEL_SUGGESTION")throw Error("Mismatched evidence");setReview(v);}
  catch{setError("로컬 모델 연결, 호출 예산 또는 근거 검증에 실패했습니다. 자동 재시도나 클라우드 호출은 하지 않습니다.");}finally{setBusy(false);}
 }
 return <section className="card"><h3>제출 기반 선택형 코드 리뷰</h3><p>현재 편집본이 아닌 저장된 실제 제출을 검토합니다. 근거 미리보기는 AI 호출 없이 진행되며, 모델은 선택한 코드 일부와 계약 결과만 받습니다. 점수나 코드를 변경하지 않습니다.</p>
 <fieldset disabled={busy}><legend>리뷰 근거 선택</legend>
 <label>리뷰 대상 제출 <select aria-label="리뷰 대상 제출" value={id} onChange={e=>{setId(e.target.value);setDetail(null);invalidate();}}><option value="">선택</option>{history.map(h=><option key={h.id} value={h.id}>V{h.stage} · {h.engine} · {h.status} · {h.createdAt}</option>)}</select></label>
 <button disabled={!id} onClick={load}>리뷰 제출 불러오기</button>
 {detail&&<><label>리뷰 파일 <select aria-label="리뷰 파일" value={file} onChange={e=>selectFile(e.target.value,detail)}>{Object.keys(detail.files).sort().map(name=><option key={name}>{name}</option>)}</select></label>
 <label>리뷰 계약 <select aria-label="리뷰 계약" value={caseId} onChange={e=>{setCaseId(e.target.value);invalidate();}}>{detail.cases.map(c=><option key={c.id} value={c.id}>{c.status} · {failureHint(c.id)?.label||c.id}</option>)}</select></label>
 <label>시작 줄 <input aria-label="리뷰 시작 줄" type="number" min={1} max={lineCount} value={from} onChange={e=>{setFrom(Number(e.target.value));invalidate();}}/></label>
 <label>끝 줄 <input aria-label="리뷰 끝 줄" type="number" min={1} max={lineCount} value={to} onChange={e=>{setTo(Number(e.target.value));invalidate();}}/></label>
 <p>전체 {lineCount}줄 · 최대 80줄, 4000바이트. 실패 계약이 있어도 선택한 파일이 원인이라고 단정할 수 없습니다.</p>
 <button disabled={!valid} onClick={prepare}>리뷰 근거 미리보기</button></>}
 {preview&&<div><h4>로컬 모델에 전달될 근거</h4><p>아래 전체 JSON이 전달됩니다. 비밀번호·API 키 등 민감한 내용이 있는지 직접 확인하세요.</p><pre style={{whiteSpace:"pre-wrap",overflowWrap:"anywhere",maxHeight:360,overflow:"auto"}}>{JSON.stringify(preview.evidence,null,2)}</pre>
 {!preview.localReady&&<p>로컬 AI 비활성 또는 모델 설정 오류. 미리보기는 계속 사용 가능합니다.</p>}
 <label><input type="checkbox" checked={consent} disabled={!preview.localReady} onChange={e=>setConsent(e.target.checked)}/>이 근거를 로컬 Ollama에 전달하고 통합 로컬 호출 예산 1회를 사용하는 데 동의합니다.</label>
 <button disabled={!preview.localReady||!consent} onClick={request}>로컬 AI 리뷰 1회 요청</button></div>}
 </fieldset>
 {busy&&<p role="status">근거 확인 또는 로컬 모델 처리 중…</p>}{error&&<p role="alert">{error}</p>}
 {review&&<div aria-live="polite"><h4>로컬 모델 제안 · 미검증</h4><p>{review.model} · {review.sourceHash.slice(0,12)} · {review.file} {review.finding.fromLine}~{review.finding.toLine}줄</p><pre style={{whiteSpace:"pre-wrap"}}>{review.finding.quote}</pre><p><strong>가능한 개선점:</strong> {review.finding.observation}</p><p><strong>인출 질문:</strong> {review.finding.question}</p><p><strong>직접 검증할 내용:</strong> {review.finding.nextCheck}</p><p>보고된 토큰: 입력 {review.inputTokens??"미보고"} / 출력 {review.outputTokens??"미보고"}. 제안은 실제 테스트 결과를 변경하지 않으며 정확성은 직접 재검증해야 합니다.</p></div>}
 </section>;
}
