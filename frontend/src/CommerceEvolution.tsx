import React,{useEffect,useState} from "react";
import {api} from "./api";
import CodeMirror from "@uiw/react-codemirror";
import {java} from "@codemirror/lang-java";
import {compareFiles,sourceSize,failureHint} from "./commerceFeedback";
const JAVA=[java()];
type Files=Record<string,string>;
type History={id:string;stage:number;revision:string;engine:string;status:string;passed:number;total:number;sourceHash:string;baselineId:string|null;createdAt:string};
type Case={id:string;status:string};
type Catalog={enabled:boolean;revision:string;starter:Files;history:History[]};
type Result={id:string|null;sourceHash:string;result:{status:string;passed:number;total:number;cases:Case[]}};
const ROOT="/commerce-evolution";
const DRAFT="commerce-evolution-draft-v3-r1";
const stages=["상품 조회","회원가입·로그인","JWT 인증·인가"];
const rules=[
 ["활성 상품만 ID 순서로 조회·페이징","상품 상세 DTO, 없는/비활성 상품 404","잘못된 페이징 400, 빈 페이지 []"],
 ["V1 계약 유지","이메일 정규화, BCrypt, 가입 201/중복 409","로그인 성공 204, 잘못된 자격증명 401","동시 가입 중 정확히 한 건만 성공"],
 ["V1·V2 계약 유지","POST /api/auth/token: Bearer JWT, no-store, 15분 유효","GET /api/auth/me: 유효 토큰만 허용, 만료·변조·잘못된 issuer 거부","GET /api/admin/health: USER 403, admin scope 필요 (테스트용 발급만)"]
];
function validFiles(v:unknown):v is Files{
 if(!v||typeof v!=="object"||Array.isArray(v))return false;
 const e=Object.entries(v);return e.length>0&&e.length<=30&&e.every(([k,s])=>/^[A-Za-z][A-Za-z0-9]{0,63}\.java$/.test(k)&&typeof s==="string");
}
export function CommerceEvolution(){
 const [catalog,setCatalog]=useState<Catalog|null>(null),[files,setFiles]=useState<Files>({}),[selected,setSelected]=useState(""),[stage,setStage]=useState(1),[engine,setEngine]=useState("H2"),[baseline,setBaseline]=useState(""),[name,setName]=useState(""),[error,setError]=useState(""),[notice,setNotice]=useState(""),[busy,setBusy]=useState(false),[result,setResult]=useState<Result|null>(null);
 const [plain,setPlain]=useState(false),[comparison,setComparison]=useState<{id:string;files:Files}|null>(null),[compareId,setCompareId]=useState(""),[compareFile,setCompareFile]=useState(""),[openHints,setOpenHints]=useState<string[]>([]);
 const [savedState,setSavedState]=useState("");
 const size=sourceSize(files);
 const dirty=!!catalog&&JSON.stringify({files,stage,baseline})!==savedState;
 useEffect(()=>{if(!dirty)return;const warn=(e:BeforeUnloadEvent)=>{e.preventDefault();e.returnValue="";};window.addEventListener("beforeunload",warn);return()=>window.removeEventListener("beforeunload",warn);},[dirty]);
 useEffect(()=>{let live=true;api<Catalog>(ROOT).then(x=>{if(!live)return;setCatalog(x);setFiles(x.starter);setSavedState(JSON.stringify({files:x.starter,stage:1,baseline:""}));setSelected(Object.keys(x.starter).sort()[0]);}).catch(e=>{if(live)setError(String(e.message));});return()=>{live=false;};},[]);
 const choices=catalog?.history.filter(h=>h.stage===stage-1&&h.revision===catalog.revision&&h.engine==="MYSQL"&&h.status==="PASS"&&h.passed===h.total)||[];
 function apply(next:Files){setFiles(next);setSelected(Object.keys(next).sort()[0]||"");setResult(null);}
 function save(){try{const value=JSON.stringify({files,stage,baseline});localStorage.setItem(DRAFT,value);setSavedState(value);setNotice("이 브라우저에 초안을 저장했습니다.");}catch{setError("초안을 저장할 수 없습니다. 코드를 별도로 복사하세요.");}}
 function restoreDraft(){try{const raw=localStorage.getItem(DRAFT);if(!raw)throw Error("저장된 초안이 없습니다.");const d=JSON.parse(raw);if(!validFiles(d.files)||![1,2,3].includes(d.stage)||typeof d.baseline!=="string")throw Error("초안 형식이 올바르지 않습니다.");if(!window.confirm("현재 편집 내용을 저장된 초안으로 바꿀까요?"))return;apply(d.files);setStage(d.stage);setBaseline(d.baseline);setSavedState(JSON.stringify({files:d.files,stage:d.stage,baseline:d.baseline}));setNotice("초안을 복원했습니다.");}catch(e){setError(e instanceof Error?e.message:"복원 실패");}}
 async function restore(id:string){if(!window.confirm("현재 편집 내용을 선택한 제출 코드로 바꿀까요? 필요한 코드는 먼저 초안으로 저장하세요."))return;setBusy(true);setError("");try{const d=await api<{files:Files;cases:Case[]}>(ROOT+"/history/"+encodeURIComponent(id));if(!validFiles(d.files))throw Error("잘못된 저장 코드");apply(d.files);setNotice("선택한 제출 코드를 복원했습니다.");}catch(e){setError(e instanceof Error?e.message:"복원 실패");}finally{setBusy(false);}}
 async function previewComparison(){if(!compareId||busy)return;setBusy(true);setError("");try{const d=await api<{files:Files}>(ROOT+"/history/"+encodeURIComponent(compareId));if(!validFiles(d.files))throw Error("잘못된 저장 코드");setComparison({id:compareId,files:d.files});const changes=compareFiles(d.files,files);setCompareFile(changes.find(c=>c.kind!=="unchanged")?.name||changes[0]?.name||"");}catch(e){setError(e instanceof Error?e.message:"비교 조회 실패");}finally{setBusy(false);}}
 function updateSource(code:string){if(!selected)return;setFiles(old=>({...old,[selected]:code}));setResult(null);setOpenHints([]);}
 async function submit(){if(!catalog||busy||!size.valid)return;setOpenHints([]);setBusy(true);setError("");setNotice("");setResult(null);try{
  const r=await api<Result>(ROOT+"/run","POST",{stage,engine,revision:catalog.revision,baselineId:stage===1?null:baseline,files});
  setResult(r);
  const history=await api<History[]>(ROOT+"/history");setCatalog(old=>old?{...old,history}:old);
 }catch(e){setError(e instanceof Error?e.message:"실행 실패");}finally{setBusy(false);}}
 if(!catalog)return <section className="card"><h2>Commerce Evolution 웹 학습실</h2>{error?<p role="alert">{error}</p>:<p role="status">학습 자료 조회 중…</p>}</section>;
 return <section className="card"><h2>Commerce Evolution 웹 학습실</h2><p>직접 작성한 Java 파일을 격리 Docker에서 테스트합니다. 자동 AI 호출 없음. 단계별로 H2 전체 통과 후 동일 코드 MySQL 전체 통과가 필요합니다.</p>
 {!catalog.enabled&&<p className="notice">채점 비활성: 먼저 전용 이미지 빌드 및 COMMERCE_EVOLUTION_ENABLED=true 설정 후 서버를 재시작하세요. 편집과 초안 저장은 가능합니다.</p>}
 <fieldset disabled={busy}><legend>요구사항 및 채점 설정</legend>
 <label>학습 단계 <select aria-label="연속 프로젝트 단계" value={stage} onChange={e=>{setStage(Number(e.target.value));setBaseline("");setEngine("H2");setResult(null);}}>{stages.map((s,i)=><option key={s} value={i+1}>V{i+1} · {s}</option>)}</select></label>
 <ul>{rules[stage-1].map(s=><li key={s}>{s}</li>)}</ul>
 {stage>1&&<><label>직전 단계 MySQL 통과 기록 <select aria-label="이전 단계 기준 제출" value={baseline} onChange={e=>{setBaseline(e.target.value);setResult(null);}}><option value="">선택</option>{choices.map(h=><option key={h.id} value={h.id}>{h.createdAt} · {h.sourceHash.slice(0,12)}</option>)}</select></label><button disabled={!baseline} onClick={()=>restore(baseline)}>기준 제출 코드 복원</button></>}
 <label>검증 DB <select aria-label="연속 프로젝트 DB" value={engine} onChange={e=>{setEngine(e.target.value);setResult(null);}}><option>H2</option><option>MYSQL</option></select></label>
 <div className="actions"><button onClick={save}>초안 저장</button><button onClick={restoreDraft}>초안 복원</button><button onClick={()=>setPlain(v=>!v)}>{plain?"문법 강조 편집기로 전환":"기본 편집기로 전환"}</button></div><p className="muted">{dirty?"저장하지 않은 변경 있음 · 이동 전에 초안을 저장하세요.":"현재 편집본에 저장되지 않은 변경 없음"} · {Object.keys(files).length}/30 파일 · {size.total}/120000 bytes</p>
 <label>편집 파일 <select aria-label="Java 파일 선택" value={selected} onChange={e=>setSelected(e.target.value)}>{Object.keys(files).sort().map(f=><option key={f}>{f}</option>)}</select></label>
 <p className="muted">{selected} · {size.sizes[selected]||0}/16000 bytes. 문법 강조·들여쓰기·기본 단어 완성 지원 (IDE 수준 타입 분석은 아님).</p>
 {plain?<textarea aria-label="Java 소스 편집" spellCheck={false} rows={20} value={files[selected]||""} onChange={e=>updateSource(e.target.value)} style={{width:"100%",fontFamily:"monospace"}}/>:<CodeMirror key={selected} aria-label="Java 소스 편집기" value={files[selected]||""} height="440px" extensions={JAVA} editable={!busy} onChange={updateSource}/>}
 {!size.valid&&<p role="alert">Java 파일 1~30개, 빈 파일 금지, 파일별 16KB 및 전체 120KB 한도를 확인하세요.</p>}
 <label>새 Java 파일 <input value={name} onChange={e=>setName(e.target.value)} placeholder="NewService.java"/></label>
 <button disabled={!/^[A-Za-z][A-Za-z0-9]{0,63}\.java$/.test(name)||Object.hasOwn(files,name)||Object.keys(files).length>=30} onClick={()=>{setFiles({...files,[name]:"package com.example.evolution;\n"});setSelected(name);setName("");setResult(null);}}>파일 추가</button>
 <button disabled={Object.keys(files).length<=1} onClick={()=>{if(window.confirm(selected+" 파일을 편집본에서 삭제할까요?")){const next={...files};delete next[selected];apply(next);}}}>선택 파일 삭제</button>
 <button disabled={!catalog.enabled||!size.valid||(stage>1&&!baseline)} onClick={submit}>전체 계약 제출</button>
 </fieldset>
 {busy&&<p role="status">격리 실행 또는 기록 조회 중…</p>}
 {notice&&<p role="status">{notice}</p>}{error&&<p role="alert">{error}</p>}
 {result&&<div aria-live="polite"><h3>{result.result.status} · {result.result.passed}/{result.result.total}</h3><p>소스 해시 {result.sourceHash.slice(0,12)} · {result.id?"서버 제출 기록 저장":"점수 기록 없음 (컴파일 또는 실행 환경 확인)"}</p><ul>{result.result.cases.map(c=>{const h=failureHint(c.id),opened=openHints.includes(c.id);return <li key={c.id}><strong>{c.status} · {h?.label||c.id}</strong>{h&&<small> · V{h.stage}{h.stage<stage?" 이전 기능 회귀 계약":""}</small>}{h&&c.status!=="PASS"&&<><button onClick={()=>setOpenHints(old=>opened?old.filter(k=>k!==c.id):[...old,c.id])} aria-expanded={opened}>{opened?"점검 안내 닫기":"실패 점검 안내"}</button>{opened&&<div className="notice"><p>가능한 점검 항목 (확정된 오류 원인은 아님): {h.question}</p><p>직접 재현: {h.check}</p><a href={h.href} onClick={e=>{if(dirty&&!window.confirm("현재 코드가 저장되지 않았습니다. 학습 화면으로 이동할까요?"))e.preventDefault();}}>{h.concept} 개념 복습 →</a></div>}</>}</li>;})}</ul></div>}
 <h3>파일별 코드 변경 비교</h3><p>선택한 서버 제출을 현재 편집 코드와 비교합니다. 조회만 하며 현재 코드를 바꾸지 않습니다.</p>
 <label>비교 기준 제출 <select aria-label="비교 기준 제출" value={compareId} disabled={busy} onChange={e=>{setCompareId(e.target.value);setComparison(null);}}><option value="">선택</option>{catalog.history.map(h=><option key={h.id} value={h.id}>V{h.stage} · {h.engine} · {h.createdAt}</option>)}</select></label>
 <button disabled={!compareId||busy} onClick={previewComparison}>파일 변경 비교</button>
 {comparison&&<div><ul>{compareFiles(comparison.files,files).map(c=><li key={c.name}><button aria-pressed={compareFile===c.name} onClick={()=>setCompareFile(c.name)}>{c.name}</button> · {{added:"추가",deleted:"삭제",modified:"수정",unchanged:"동일"}[c.kind]}</li>)}</ul>{compareFile&&<div style={{display:"grid",gridTemplateColumns:"repeat(auto-fit,minmax(min(100%,280px),1fr))",gap:12}}><div><h4>이전 · {compareFile}</h4><pre style={{overflow:"auto",maxHeight:360}}>{comparison.files[compareFile]??"(파일 없음)"}</pre></div><div><h4>현재 · {compareFile}</h4><pre style={{overflow:"auto",maxHeight:360}}>{files[compareFile]??"(파일 없음)"}</pre></div></div>}</div>}
 <h3>최근 서버 제출 기록</h3><p>독립 시험 점수와 구분하며 장기 성과 분석에서 DB별로 비교합니다. 코드 계보·독립 작성·모든 결함 부재를 보장하지 않습니다.</p>
 {catalog.history.map(h=><div key={h.id}><span>V{h.stage} · {h.engine} · {h.status} {h.passed}/{h.total} · {h.createdAt} </span><button disabled={busy} onClick={()=>restore(h.id)}>코드 복원</button></div>)}
 </section>;
}
