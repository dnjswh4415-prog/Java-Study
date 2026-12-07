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
