import {JavaErrorPatterns} from "./JavaErrorPatterns";
import React, { useEffect, useState } from "react";
import { api } from "./api";

type Next = { label: string; href: string; reason: string };
type Mode = { mode: string; label: string; events: number; distinctItems: number; unresolvedItems: number; unknownItems: number; due: boolean; latestOutcome: string | null; latestAt: string | null };
type Concept = { key: string; domain: string; title: string; read: boolean; olderSubmissions: number; modes: Mode[]; status: string; priority: number; next: Next; whyLearn: string; application: string; aiEra: string };
type Counts = { practiceAttempts: number; diagnosticItems: number; recallAssessments: number; codingSubmissions: number; readingMarks: number; conceptAiQuestions: number; courseAiQuestions: number; attemptAiExplanations: number; legacyCodingSubmissions: number };
export type Insights = { asOf: string; counts: Counts; concepts: Concept[]; recommendations: Pick<Concept,"key"|"title"|"domain"|"status"|"next">[] };
const statuses: Record<string,string> = { REVISIT:"다시 확인할 근거 있음", DUE:"복습할 시간", ONE_MODE:"다른 방식으로 확인 권장", UNOBSERVED:"아직 평가 기록 없음", MULTIPLE_MODES:"여러 방식에서 확인됨" };
const outcomes: Record<string,string> = {CORRECT:"정답",INCORRECT:"오답",PASS:"테스트 통과",NOT_PASS:"미통과",AGAIN:"다시 학습",HARD:"어려움",GOOD:"스스로 잘 설명했다고 평가"};
const domains: Record<string,string> = {JAVA:"Java",SPRING:"Spring Boot",DB:"DB · H2/MySQL",OTHER:"기타"};
const courseIds=["references","numbers","flow","invariants","dispatch","equality","collections","generics","iteration","checked","resources","exception-boundaries"];
function courseReadingCount(): number | null {
  try {return courseIds.filter(id=>localStorage.getItem("study-coach.java-course.v1.done."+id)==="1").length;}
  catch {return null;}
}
export function LearningInsights() {
  const [data,setData]=useState<Insights|null>(null), [error,setError]=useState(""), [loading,setLoading]=useState(true);
  const [domain,setDomain]=useState("ALL"), [filter,setFilter]=useState("ALL");
  const [reload,setReload]=useState(0);
  useEffect(()=>{
    let active=true;setLoading(true);setError("");setData(null);
    api<Insights>("/insights").then(value=>{if(active)setData(value);})
      .catch(()=>{if(active)setError("학습 기록을 불러오지 못했습니다. 기록이 없다고 판단하지 않습니다.");})
      .finally(()=>{if(active)setLoading(false);});
    return ()=>{active=false;};
  },[reload]);
  return <div className="insights">
    <div className="page-heading"><p className="eyebrow">학습 근거에서 다음 행동으로</p><h1>내 학습 분석</h1>
      <p>정답률을 합친 실력 점수가 아니라, 내가 설명하고 구현하고 검증한 기록을 나란히 확인합니다.</p>
      <button disabled={loading} onClick={()=>setReload(x=>x+1)}>기록 다시 조회</button>
    </div>
    {loading&&<p role="status">학습 기록을 불러오는 중…</p>}
    {error&&<p className="notice error" role="alert">{error}</p>}
    {data&&<>
      <p className="muted small">조회 시각 · 서버 PC {data.asOf.replace("T"," ").slice(0,16)}</p>
      <h2>다음에 공부할 내용</h2><p><a className="button" href="#/adaptive-path">BFS로 나에게 필요한 선수 개념 찾기 →</a></p>
      <p>다시 확인할 근거 → 복습 기한 → 다른 방식의 검증 → 미학습 순으로 최대 세 가지를 제안합니다. 같은 문제를 여러 번 풀었다고 실력으로 환산하지 않습니다.</p>
      <div className="insight-recommendations">
        {data.recommendations.length===0&&<p>현재 추가로 우선 추천할 항목이 없습니다. 새 응용 문제를 만들어 검증해 보세요.</p>}
        {data.recommendations.map(rec=><section className="card" key={rec.key}>
          <span className="eyebrow">{domains[rec.domain]||rec.domain} · {statuses[rec.status]}</span>
          <h3>{rec.title}</h3><p>{rec.next.reason}</p><a className="button" href={rec.next.href}>{rec.next.label} →</a>
        </section>)}
      </div>
      <JavaErrorPatterns key={reload}/>
      <h2>학습 활동 기록</h2>
      <div className="insight-counts">
        {([["객관식 풀이",data.counts.practiceAttempts],["완료 진단 문항",data.counts.diagnosticItems],["인출 자기평가",data.counts.recallAssessments],["워크벤치 전체 제출",data.counts.codingSubmissions],["개념서 읽기 표시",data.counts.readingMarks],["기존 격리 채점 제출",data.counts.legacyCodingSubmissions],["저장된 개념 AI 질문·해설",data.counts.conceptAiQuestions+data.counts.courseAiQuestions+data.counts.attemptAiExplanations],["이 브라우저 심화 읽기 표시",courseReadingCount()]] as [string,number|null][]).map(([label,n])=><div className="card" key={label}><span>{label}</span><strong>{n===null?"조회 불가":n}</strong></div>)}
      </div>
      <p className="notice">읽기 표시·AI 질문은 활동 기록일 뿐 이해도를 뜻하지 않습니다. 4차 코드 코치 분석, 힌트 사용 횟수, 브라우저 초안, 미완료 진단과 미평가 인출은 이해도 분석에 포함하지 않습니다. 기존 격리 채점 제출은 명확한 단원 대응이 없어 활동 수만 보여줍니다.</p>
      <section className="card insight-home"><h3>Spring Boot 전문 과정</h3><p>Spring 예측 문제와 읽기 기록을 개념별 근거에 별도 방식으로 표시합니다.</p><a className="button" href="#/spring">Spring Boot 학습실 열기 →</a></section>
      <section className="card insight-home"><h3>MySQL 전문 과정</h3><p>실제 MySQL 채점 및 읽기 기록은 별도 근거로 표시하며 H2 결과와 합산하지 않습니다.</p><a className="button" href="#/mysql">MySQL 학습실 열기 →</a></section>
      <p><a className="button" href="#/reviews-all">통합 복습 기록 →</a></p>
      <h2>개념별 학습 근거</h2>
      <div className="insight-filters">
        <label>학습 분야 <select value={domain} onChange={e=>setDomain(e.target.value)}><option value="ALL">전체</option>{Object.entries(domains).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></label>
        <label>기록 상태 <select value={filter} onChange={e=>setFilter(e.target.value)}><option value="ALL">전체</option>{Object.entries(statuses).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></label>
      </div>
      {data.concepts.filter(c=>(domain==="ALL"||c.domain===domain)&&(filter==="ALL"||c.status===filter)).length===0&&<p role="status">선택한 조건에 해당하는 개념이 없습니다.</p>}
      <div className="insight-concepts">
        {data.concepts.filter(c=>(domain==="ALL"||c.domain===domain)&&(filter==="ALL"||c.status===filter)).map(c=><details className="card" key={c.key}>
          <summary><span><small>{domains[c.domain]||c.domain} · {statuses[c.status]}</small><strong>{c.title}</strong></span><span>근거 보기</span></summary>
          <p>{c.next.reason}</p>
          {c.read&&<p className="muted small">워크벤치 읽기 표시 있음 · 평가 아님</p>}
          {c.olderSubmissions>0&&<p className="muted small">이전/확인 불가 버전 제출 {c.olderSubmissions}건 · 현재 문제 평가에서 제외</p>}
          {c.modes.length===0?<p>채점·진단·인출·연습 근거 없음</p>:<div className="insight-modes">{c.modes.map(m=><section key={m.mode}><h4>{m.label}</h4><p>기록 {m.events}건 · 최근 항목 {m.distinctItems}개 · 다시 볼 항목 {m.unresolvedItems}개</p>
            <p>{m.latestOutcome?outcomes[m.latestOutcome]||m.latestOutcome:"완료 기록 없음"}{m.due?" · 복습 기한 도래":""}</p>
            {m.unknownItems>0&&<small>이전 인출 유형 미확인 묶음 {m.unknownItems}개 포함</small>}
            {m.latestAt&&<small>{m.latestAt.replace("T"," ").slice(0,16)}</small>}
          </section>)}</div>}
          <h4>왜 배우고 사용하나요?</h4><p>{c.whyLearn}</p>
          <h4>실무에서는?</h4><p>{c.application}</p>
          <h4>AI 시대에는 어떻게 검증하나요?</h4><p>{c.aiEra}</p>
          <a className="button" href={c.next.href}>{c.next.label} →</a>
        </details>)}
      </div>
      <p className="muted small">최근 결과는 동일한 문항/변형/코딩 문제 버전 안에서만 갱신됩니다. 인출은 자기평가이며, 여러 방식이 확인돼도 숙련도나 학습 효과가 입증된 것은 아닙니다. 개념 연결은 제한된 편집 매핑이며 전체 커리큘럼 평가가 아닙니다.</p>
    </>}
  </div>;
}
