# Priority 5–6 follow-up and project readiness review

Baseline #42 a8ff16b: full Java CI success, run 47746847399. Follow-up stays on #42; no Main merge.

## Active time and schedule adjustment
- Opt-in per-goal tracking across the React learning workspace; explicit start supersedes the prior local session. Server timestamps, 15-second samples, maximum credited gap 35 seconds, same activity type and two active endpoints required. Visible focused tab and interaction within 60 seconds. Hidden/idle gaps and long network gaps are excluded conservatively. Only aggregated milliseconds by date, selected node and category plus one live session row; no captured keystrokes, raw URLs or external transfer. A selected goal is learner-attributed, not proof that the page teaches that node. Older standalone pages and offline study are not measured. Reading without recent input may be undercounted; browser signals are not proof of concentration.
- 28-day observations inform the long-term planner only for current REVISIT nodes and at least 1800 seconds and at least three observed days in one of concept/practice categories. Practice share below 40% allocates roughly 3/4 of remaining time to practice; concept share below 20% preserves roughly 1/3 for concept; otherwise existing rules remain. Weekly checkpoint and total budget remain intact. This is bounded evidence-informed allocation, not validated causal or mathematical optimization. No automatic writes to saved plans.

## Delayed transfer
- Original eight regular blank tasks remain; eight separate delayed Java forms, five fixed contracts each, for stock, sum, dedup and policy, at 7 and 30 calendar days after the first current-revision baseline submission timestamp.
- GET /blank-exam/followups exposes dates, state and baseline metadata, not future question text. Only available forms expose public problem/sample data. First follow-up submission is gated again under the existing grading semaphore; retakes are rejected. Actual first results and assistance self-reports are shown next to baseline results. Existing Docker judge and reference smoke test reused. These are different tasks, not psychometrically equated; repository source access and outside help cannot be ruled out. No actual 7/30-day learner results can exist without the learner studying and submitting over time.

## Same-fixture model benchmark
- GET /model-benchmark setup; explicit POST with group, arm, consent and separate cloudConsent. Fixed 12 groups x 3 editorial claims from the existing counterexample set. Identical ordered input, exact ID/label validation, hidden expected labels. Arms: Ollama, GPT, Claude, Ollama draft + same-model review, GPT draft + Claude review. The second stage receives prior output as untrusted data. This is a controlled two-stage claim-review comparison, not a full evaluation of all multi-domain expert meeting behavior.
- Existing gateway/global quota and model configuration respected, max 1–2 calls per arm, no auto-retry. Fixed data only; no personal records sent. Report per stage: configured model identity, score, false support, elapsed time and reported tokens; failed final stages are unscored, not replaced by draft scores. Actual independent model performance requires local server and configured providers. Model settings, output caps and sampling may differ; editorial fixed-set accuracy is not general model accuracy or learning impact.
- Local comparison: python scripts/verification/compare_model_arms.py --group J21-JMM --ack-local-transfer --out target/compare-local
- Local + cloud comparison: python scripts/verification/compare_model_arms.py --group J21-JMM --ack-local-transfer --cloud --ack-cloud-transfer-and-cost --out target/compare-all
- Up to three groups per command, 3 local calls + 4 cloud calls per complete group when all arms available. Cloud calls may incur cost. Report coverage, agreement, false support, matched-group and within-review deltas, reported latency/tokens. Stop on quota or uncertain connection. No real model calls in CI.
- Execution environment check: Ollama and Docker executables absent, local Ollama endpoint unreachable, OpenAI/Anthropic environment keys absent. No paid requests or actual model accuracy numbers were obtained here.

## Current project overview
- P1 practical coding: Java/H2 exercises, Spring multi-file projects and MySQL contract tests, independent Java/Spring tasks.
- P2 content: 49 lessons (Java 26, Spring 10, MySQL 11, H2 2), 147 depth self-checks and 49 applied cases. Editorial accuracy and transfer across unfamiliar domains still need independent review.
- P3 AI reliability: curated RAG, prerequisite graph/BFS, 17 runtime experiments, 36 counterexample claims, structured citation checks. Structural checks are not semantic verification.
- P4 planning: 7/14/28-day plans, saved history, reviews, versioned replanning, observed-time heuristic.
- P5 outcome: same-revision matched windows, delayed recall, first submissions, assistance self-report, gated delayed forms. Actual outcome and causal improvement remain unmeasured.
- P6 expert collaboration: domain-scoped evidence, bounded role review, optional revision, global budget, same-fixture benchmark. Actual user-machine comparison remains unmeasured.
- P7 next: simplify home/navigation and separate learn/practice/review/test/report/settings; avoid expanding features until usability is verified.
- P8 next: regression across latest chained branches, migration/backup/restore with old user DB copy, sandbox hardening, failed/partial/infrastructure result separation, performance and local AI environment checks, Main merge only with explicit approval.

## Verification and limitations
New tests cover opt-in activity and bounded allocation, delayed date/revision/first-result gates, model comparison consent/identical input/hidden labels/partial handling, UI interaction and Python aggregation. Existing real-container smoke now includes all 16 blank forms. Latest follow-up CI must be checked separately from baseline success. No longitudinal learning claim or real model performance claim is made.
