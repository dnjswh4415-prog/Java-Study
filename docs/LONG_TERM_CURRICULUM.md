# Long-term adaptive curriculum (priority 4)

## Scope
Builds on #40, including correction of the preceding TypeScript test build failure (8c35132). The new PR targets the #40 branch, not main.
- GET /api/workbench/long-term-curriculum?target=s-transaction&days=14&minutes=60&skipObserved=false
- 7/14/28 calendar days, 30–120 minutes/day in 15-minute increments. Automatic target reuses the existing evidence-based recommendation; explicit target is supported.
- Full prerequisite closure (existing BFS/topological implementation), not the interactive depth limit. Actual existing coding, course prediction/execution, retention, diagnostic and practice records drive the existing statuses and ordering.
- Existing unified reviews (including project and interview records) are allocated by due date. One review record is estimated at 10 minutes, max 1–3/day depending on time budget. Reviews with the same route can represent different records. New future review records cannot be predicted.
- One node/day, remaining time split between concept and exercise, then periodic target explanation and flexible buffers. These durations and pacing are planning heuristics, not measured completion times.
- User may optionally defer MULTIPLE_MODES prerequisites. Default includes all; deferred units remain visible separately. Target itself is not skipped. No mastery certification.
- Over-capacity nodes and existing due records are explicitly listed/counted; no extra time beyond daily budget.
- Preview is read-only and regenerated explicitly from current records. No AI calls, writes, notifications, persistent schedule or auto-completion. In the home screen selecting the first unit updates the existing daily goal selector only if no daily plan is saved; creation still requires explicit user action.

## Verification
Integration tests cover full closure, order, daily budget, no daily plan write, actual MySQL failure evidence, date boundaries, overflow, and deferred nodes. UI regression test covers no automatic preview, explicit goal selection without saving, and clearing stale plan on changed controls. Existing interactive path cap and daily plan API remain unchanged.

## Limits / next
This is a rolling planning MVP, not yet a persistent goal history, longitudinal adaptive scheduler, or measured learning effect. The fixed durations, review cap, and one-unit daily pacing are design choices and should be adjusted with actual study data. Existing status signals include self-assessment; no automatic mastery or proof of independent implementation. CI must pass before merge.


## Follow-up: persistent goal revisions and measured observations
- The earlier preview remains read-only. Explicit POST /api/workbench/curriculum-history saves a server-calculated snapshot from current records. A new goal gets a UUID and version 1; POST /{id}/replan writes a new version under the same goal. Prior snapshots and marks are kept. Only latest version can be changed; stale writes return 409. GET list exposes latest 30 versions. No existing daily-plan or assessment row is overwritten.
- PUT /{id}/days/{day} records or clears a self-reported whole-day activity mark; future or outside-plan dates are rejected. Historical elapsed dates stop at replacement. Unmarked is unknown, not verified absence.
- Replanning starts today, with the same goal and chosen horizon/time. Previously marked prerequisites with current ONE_MODE/MULTIPLE_MODES may be deferred; mark alone is insufficient. REVISIT/DUE and unobserved units remain eligible, the target is retained. The full prerequisite graph is still traversed. Existing review due dates are recalculated; no claim of automatically observing actual study time.
- REVISIT allocates roughly 2/3 of remaining daily time to practice; current weakness plus at least two retention lapses uses roughly 3/4. These are transparent heuristics, not learned optimal weights. Weekly checkpoints reserve up to 10 minutes within the budget for existing retention exercises; the existing blank and seat-cancellation exams are linked separately and need extra time. No new independent exam question bank or automatic examination.
- New GET /api/workbench/learning-outcomes?days=7 (7,14,28) compares two adjacent equal calendar windows including today (partial day). For each current-version item and mode, use last recorded outcome in each window, compare shared items only, and report attempts, distinct items, improvements/regressions, percentage-point change and unmeasured/no overlap. Objective execution, Spring prediction, self/AI-assisted retention and H2/MySQL project engines are distinct; first saved exam attempts for current revisions are separate from retakes. No inferred mastery, cross-mode composite or causal improvement claim. Project revision metadata follows the existing three curated challenge revisions and must be updated when those revisions change.
- The local H2 schema is additive and included in existing whole-database backup. No external transfer, AI invocation, automatic reminder or automatic plan mutation. UI requests are explicit.
- Tests: history and replan, stale versions, future marks, repeat-lapse allocation, weekly budget, paired-outcome math/current revision filter, first exam results, React and real browser interaction. The #41 initial CI passed Java/React but failed Playwright on overlapping implicit goal labels; exact selection alone also timed out, so the daily select now has an explicit accessible name. Full CI must still be checked for the new head.

This replaces the earlier preview-only limitation above for explicit history and initial outcome reporting. Future work: persisted per-activity detail, richer independent unseen tasks, measured study duration, longitudinal validation and tuning of schedule weights. The present system cannot establish that the new curriculum itself caused learning gains.
