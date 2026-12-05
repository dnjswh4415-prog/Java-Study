import React, { useEffect, useState } from "react";
import { api, Result } from "./api";

type Observation = { kind: string; passedTests: number; totalTests: number; feedback: string };
type Answer = {
  observation: string; reason: string; whyLearn: string; whyUse: string;
  backend: string; aiEra: string; nextStep: string; transferQuestion: string; limits: string;
};
type Reply = { model: string; serverObservation: Observation | null; sourceLabel: string; sourceUrl: string; answer: Answer };
const fields: [keyof Answer, string][] = [
  ["observation", "어디까지 확인됐나요?"],
  ["reason", "왜 이런 동작이나 오류가 발생하나요?"],
  ["whyLearn", "왜 이 개념을 배우나요?"],
  ["whyUse", "왜 이 방법을 사용하나요? · 다른 선택지"],
  ["backend", "실무 백엔드에서는 어떻게 쓰나요?"],
  ["aiEra", "AI 시대에는 어떻게 응용하고 검증하나요?"],
  ["nextStep", "내가 직접 해 볼 다음 한 단계"],
  ["transferQuestion", "다른 상황에도 적용해 보기"],
  ["limits", "확인하지 못한 것"],
];

export function CodeCoach({ taskId, code, result }: { taskId: number; code: string; result: Result | null }) {
  const [available, setAvailable] = useState<boolean | null>(null);
  const [consent, setConsent] = useState(false);
  const [mode, setMode] = useState("hint");
  const [question, setQuestion] = useState("");
  const [includeResult, setIncludeResult] = useState(!!result?.coachEvidence);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [reply, setReply] = useState<Reply | null>(null);
  useEffect(() => {
    let live = true;
    api<{ enabled: boolean }>("/coach/status")
      .then(s => { if (live) setAvailable(s.enabled === true); })
      .catch(() => { if (live) setAvailable(false); });
    return () => { live = false; };
  }, []);
  const size = new TextEncoder().encode(code).length;
  async function ask() {
    if (busy || !available || !consent || !code.trim() || size > 5000) return;
    setBusy(true); setError(""); setReply(null);
    try {
      const next = await api<Reply>("/coach/review", "POST", {
        taskId, code, mode, question, consentToLocalAI: true,
        evidenceToken: includeResult ? result?.coachEvidence : undefined,
      });
      setReply(next);
    } catch (e) {
      setError(e instanceof Error ? e.message : "AI 요청 실패");
    } finally { setBusy(false); }
  }
  return (
    <div className="code-coach">
      <h2>내 코드로 배우는 AI 코치</h2>
      <p>정답을 복사하는 대신 내 코드의 원리와 선택 이유를 생각해 보세요. 코드는 자동으로 변경되지 않습니다.</p>
      {available === null && <p role="status">로컬 AI 설정 확인 중…</p>}
      {available === false && <p className="notice">로컬 AI 설정이 꺼져 있거나 상태를 확인할 수 없습니다. 기존 개념서와 단계별 힌트는 계속 사용할 수 있습니다. Ollama 및 LOCAL_AI_ENABLED=true 설정을 확인하세요.</p>}
      <fieldset disabled={busy}>
        <legend>어떤 도움을 받을까요?</legend>
        <label><input type="radio" name="coach-mode" checked={mode === "hint"} onChange={() => setMode("hint")} /> 스스로 풀기 · 최소 힌트</label>
        <label><input type="radio" name="coach-mode" checked={mode === "review"} onChange={() => setMode("review")} /> 코드 리뷰 · 대안과 장단점</label>
      </fieldset>
      <label htmlFor="coach-question">추가 질문 (선택)</label>
      <textarea id="coach-question" rows={2} maxLength={400} value={question} disabled={busy} onChange={e => setQuestion(e.target.value)} placeholder="예: 이 코드를 왜 이렇게 작성하는지 궁금해요." />
      {result?.coachEvidence && <label><input type="checkbox" checked={includeResult} disabled={busy} onChange={e => setIncludeResult(e.target.checked)} /> 현재 코드의 서버 채점 결과 포함 (15분 유효)</label>}
      {(!result?.coachEvidence || !includeResult) && <p className="muted small">채점 결과 없이 정적 검토만 합니다. 실제 실행 결과를 추측하지 않습니다.</p>}
      <label><input type="checkbox" checked={consent} disabled={busy} onChange={e => setConsent(e.target.checked)} /> 현재 코드, 질문, 선택한 채점 요약 및 단원 자료를 내 PC의 Ollama로 보내는 데 동의합니다.</label>
      <p className="muted small">앱은 PC의 Ollama만 호출하며 외부 유료 API로 전환하지 않습니다. Ollama에서 로컬 전용 모델을 사용하세요. AI 분석 자체는 DB에 저장하지 않습니다. 비밀번호·개인정보를 입력하지 마세요. 코드 수정 또는 재실행 시 이 분석 화면이 닫힙니다.</p>
      {size > 5000 && <p role="alert">코드가 UTF-8 5000바이트 제한을 초과했습니다.</p>}
      <button className="primary" disabled={!available || !consent || busy || !code.trim() || size > 5000} onClick={ask}>{busy ? "로컬 AI 분석 중…" : "내 코드 분석 요청"}</button>
      {busy && <p role="status">한 번의 로컬 모델 호출로 학습 설명을 생성합니다.</p>}
      {error && <p className="notice error" role="alert">{error}</p>}
      {reply && <section className="coach-reply" aria-label="AI 학습 설명" aria-live="polite">
        <h3>AI 설명 · 검증이 필요한 가설</h3>
        <p className="muted small">모델: {reply.model} · 자동 채점 결과와 AI 해석은 다릅니다.</p>
        {reply.serverObservation ? <div className="notice"><strong>서버가 기록한 실제 채점 결과</strong><p>{reply.serverObservation.passedTests}/{reply.serverObservation.totalTests} · {reply.serverObservation.kind === "sample" ? "예제" : "전체 제출"}</p><pre className="output">{reply.serverObservation.feedback}</pre></div> : <p className="notice">실제 채점 관찰 없음 · 코드 정적 검토</p>}
        {fields.map(([key, title]) => <section key={key}><h4>{title}</h4>{key === "transferQuestion" ? <details><summary>직접 설명할 응용 질문 열기</summary><p>{reply.answer[key]}</p></details> : <p>{reply.answer[key]}</p>}</section>)}
        <a href={reply.sourceUrl} target="_blank" rel="noreferrer">{reply.sourceLabel} · 단원 참고 문서 ↗</a>
        <p className="muted small">참고 문서는 서버의 단원 자료이며 AI 설명의 모든 문장이 검증되었다는 뜻이 아닙니다.</p>
      </section>}
    </div>
  );
}
