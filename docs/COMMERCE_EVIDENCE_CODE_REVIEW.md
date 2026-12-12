# Evidence-bound local code review (#51)

Base: #50 b8c8999, both GitHub CI workflows passed. No changes to the contract suites or database schema.

## Use
1. Open the Commerce Evolution web workspace, then 제출 기반 선택형 코드 리뷰.
2. Select and load an actual saved submission (not the current editor draft).
3. Choose one file, one recorded case and a line range (1–80 lines, max 4000 UTF-8 bytes, newline-normalized excerpt).
4. Request the evidence preview. It validates the source hash, revision, complete case IDs and counts, and the recorded prior-stage MySQL PASS when applicable. File change classification is relative to the recorded baseline only; it is not a line diff or causal finding.
5. Check the exact evidence JSON, including the selected excerpt, case status, overall counts, source hash and baseline metadata. No other source file contents are sent. Avoid selecting credentials, secrets or personal data. The fixed coaching system instruction is additional to the displayed evidence JSON.
6. Optional: enable the existing local Ollama configuration (LOCAL_AI_ENABLED=true, OLLAMA_MODEL=qwen3:4b or a locally installed non-cloud model), with Ollama running on 127.0.0.1:11434. Preview works even with the model disabled. Confirm the consent checkbox and click 로컬 AI 리뷰 1회 요청.
7. Review the quoted source lines, hypothesis, active recall question and reproduction check. Modify your code yourself and rerun the actual contracts.

## Implementation and guardrails
- POST /api/workbench/commerce-evolution/code-review/preview is read-only and does not call a model.
- POST /api/workbench/commerce-evolution/code-review requires explicit consent, exact evidence hash and valid saved selection; rebuilds evidence from the server. Uses existing OllamaClient and GlobalAiBudget (LOCAL pool), loopback only, no paid gateway, no automatic retry, no cloud fallback, no answer/score mutation.
- Structured JSON output must have exactly four text fields (quote, observation, question, nextCheck). Duplicate fields, extra fields, trailing JSON, invented or ambiguous quotes are rejected. Server calculates source line numbers, never trusts a model-provided location. Reported usage only; absent token counts stay unknown.
- The model is told to treat source contents as untrusted, avoid full solutions and offer hypotheses instead. Exact quotation is a structural grounding check, NOT validation of the model's diagnosis, reasoning or code advice. Prompt injection and accidental sensitive content cannot be completely prevented. No guarantees of answer-free output, correctness, authorship or mastery.
- Model suggestions are ephemeral UI state, not persisted as a grade or a learning outcome. Existing global budget records model call counts/tokens only. Preview hash binds evidence, not an expiring or single-use authorization token; repeated explicit submissions may spend budget again. No automatic invocation from editing, grading, navigation or history fetch.
- CI tests use mocked model replies; no Ollama daemon, external model or paid provider required. Real Windows/Ollama quality, latency, token counts, model comparisons and learning impact remain unverified. The existing local-only learning app must not be exposed as a multi-user service.

## Next
Connect active-recall questions to separately evaluated delayed practice, design independent requirements and defect-finding exams, and measure genuine learning outcomes. V5 optimistic locking, deadlock recovery, isolation comparisons and throughput experiments are still separate work.
