import React,{useEffect,useState} from "react";
import {api} from "./api";
type Unit={id:string;title:string;whyLearn:string;whyUse:string;mechanism:string;code:string;application:string;aiEra:string;pitfall:string;exercise:string;starter:string;sourceUrl:string;verify:string;revision:string};
type View={unit:Unit;read:boolean;latest:{passed:number;total:number;attempts:number}|null;gradable:boolean};
type Catalog={enabled:boolean;units:View[]};
type Result={passed:number;total:number;saved:boolean;actual:(string|null)[][];expected:(string|null)[][];feedback:string};
export function MysqlCourse({unitId}:{unitId?:string}){
 const [data,setData]=useState<Catalog|null>(null),[error,setError]=useState(""),[sql,setSql]=useState(""),[busy,setBusy]=useState(false),[result,setResult]=useState<Result|null>(null);
 useEffect(()=>{let active=true;api<Catalog>("/mysql-course").then(v=>{if(active){setData(v);setSql(v.units.find(x=>x.unit.id===unitId)?.unit.starter||"");}}).catch(()=>{if(active)setError("MySQL 학습 자료 조회 실패");});return()=>{active=false;};},[unitId]);
 const view=data?.units.find(v=>v.unit.id===unitId),u=view?.unit;
 async function run(submit:boolean){
  if(!u||busy)return;setBusy(true);setError("");setResult(null);
  try{const r=await api<Result>("/mysql-course/"+u.id+"/run","POST",{sql,revision:u.revision,submit});setResult(r);
   if(r.saved)setData(old=>old?{...old,units:old.units.map(v=>v.unit.id===u.id?{...v,latest:{passed:r.passed,total:r.total,attempts:(v.latest?.attempts||0)+1}}:v)}:null);
  }catch(e){setError(e instanceof Error?e.message:"실행 실패");}finally{setBusy(false);}
 }
 async function read(){if(!u||busy)return;setBusy(true);setError("");try{await api("/mysql-course/"+u.id+"/read","PUT");setData(old=>old?{...old,units:old.units.map(v=>v.unit.id===u.id?{...v,read:true}:v)}:null);}catch{setError("읽기 표시 저장 실패");}finally{setBusy(false);}}
 return <div className="spring-course"><div className="page-heading"><p className="eyebrow">MySQL 8.4 · 실제 InnoDB · H2 기록 분리</p><h1>{u?u.title:"MySQL 전문 학습실"}</h1><p>왜 배우는지, 실무에서 왜 선택하는지, AI 생성 SQL을 어떻게 검증할지 이해하세요.</p></div>
 {error&&<p role="alert" className="notice error">{error}</p>}
 {!data&&!error&&<p role="status">학습 자료 조회 중…</p>}
 {data&&!unitId&&<><section className="card"><h2>실제 MySQL 실습 준비</h2><pre>docker compose -f labs/mysql-course/compose.yml up -d --wait</pre><pre>{'$env:MYSQL_COURSE_ENABLED="true"\nmvn spring-boot:run'}</pre><p>로컬 전용 실습 컨테이너입니다. 기존 H2 기록과 운영 DB에 연결하지 않습니다. 실습 종료 후 compose down -v로 실습 데이터만 삭제하세요. 실행 설정: {data.enabled?"ON (연결은 실행 시 확인)":"OFF"}</p><p>읽기 {data.units.filter(v=>v.read).length}/{data.units.length} · SQL 제출 {data.units.filter(v=>v.latest).length} 단원</p></section><div className="lesson-grid">{data.units.map(v=><a className="card lesson-card" key={v.unit.id} href={"#/mysql/"+v.unit.id}><h2>{v.unit.title}</h2><p>{v.unit.whyLearn}</p><small>{v.gradable?"실제 SQL 채점":"독립 DB 실험"} · {v.latest?v.latest.passed+"/"+v.latest.total:"미제출"} →</small></a>)}</div></>}
 {data&&unitId&&!u&&<p>단원을 찾을 수 없습니다. <a href="#/mysql">목록</a></p>}
 {u&&view&&<><a href="#/mysql">← 목록</a><article className="reader spring-reader">{([["왜 배우나요?",u.whyLearn],["왜 사용하나요? · 대안",u.whyUse],["동작 원리",u.mechanism],["실무 적용",u.application],["AI 시대의 검증",u.aiEra]]).map(([title,body])=><section key={title}><h2>{title}</h2><p>{body}</p></section>)}<h2>개념 예제</h2><pre>{u.code}</pre><div className="notice warm">{u.pitfall}</div><section className="card"><h2>직접 검증하기</h2><p>{u.exercise}</p>
 {view.gradable?<><p>테이블: products(id,name,stock), orders(id,product_id,quantity,status). 공개 데이터: products (1,Pen,5),(2,Bag,0),(3,Book,2); orders (10,1,2,PAID),(11,1,5,PENDING),(12,3,3,PAID). 순서까지 비교하며 NULL은 실제 NULL과 문자열을 구분합니다.</p>
 <label htmlFor="mysql-sql">SQL 작성</label><textarea id="mysql-sql" rows={7} maxLength={5000} value={sql} disabled={busy} onChange={e=>{setSql(e.target.value);setResult(null);}} style={{width:"100%",fontFamily:"monospace"}}/>
 <div className="actions"><button disabled={!data?.enabled||busy||!sql.trim()} onClick={()=>run(false)}>공개 데이터 실행</button><button disabled={!data?.enabled||busy||!sql.trim()} onClick={()=>run(true)}>전체 제출</button></div>
 {!data?.enabled&&<p>실행 설정 OFF. 개념 학습은 가능합니다.</p>}{busy&&<p role="status">MySQL 실행 중…</p>}
 {result&&<section aria-live="polite"><h3>{result.passed}/{result.total} · {result.feedback}</h3><p>{result.saved?"제출 기록 저장":"공개 실행 · 저장하지 않음"}</p><h4>실제 결과</h4><pre>{JSON.stringify(result.actual,null,2)}</pre><h4>공개 기대 결과</h4><pre>{JSON.stringify(result.expected,null,2)}</pre></section>}
 <p className="muted small">문법·권한·환경 오류는 미통과 점수로 저장하지 않습니다. SELECT/WITH 한 문장만 허용되며 추가 데이터셋의 결과는 표시하지 않습니다.</p>
 {view.latest&&<p>최근 제출 {view.latest.passed}/{view.latest.total} · {view.latest.attempts}회. 숙련도 판정이 아닙니다.</p>}</>:<><p>변경 SQL 및 다중 연결은 별도 실험에서만 실행합니다. IntelliJ에서 테스트를 열고 결과를 먼저 예측하세요.</p><pre>{"$env:MYSQL_SMOKE=\"true\"\nmvn -Dskip.frontend=true -Dtest=MysqlRealTest#"+({constraints:"constraintsAndPreparedStatements",index:"indexMetadataAndExplain",mvcc:"rollbackAndSnapshots",locking:"lockTimeoutAndDeadlock"}[u.verify as "constraints"|"index"|"mvcc"|"locking"]||"*")+" test"}</pre></>}
 </section><p><a href={u.sourceUrl} target="_blank" rel="noreferrer">MySQL 공식 문서 ↗</a></p><button disabled={busy||view.read} onClick={read}>{view.read?"읽기 표시 완료":"읽었다고 표시"}</button></article></>}
 </div>;
}
