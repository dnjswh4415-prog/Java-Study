# Guided learning and release hardening (priorities 7–8)

Baseline #42 65ff6a8, full CI success (47808132879). This stacked PR targets the #42 branch; no Main merge.

## UX
- Home puts the first unmarked activity and its existing route above the full four-step daily plan. Daily marks remain voluntary, not evidence of mastery.
- Long-term plans/history, outcomes/evidence, focus/recent activity, backup and previous home shortcuts are collapsible; all original menus/routes and functions remain available.
- Across learning routes, the optional daily companion explicitly reads today's saved plan. Exact route match is required to mark the current activity. The next unmarked activity is linked. No automatic completion, model call, or background plan writes. Returning home clears companion state; persisted marks allow resumption.
- Home and companion supply plan day on mark requests. The server rejects stale dates with 409, retains old clients without the optional date field, and keeps idempotent marks. Activity sampling interrupts on hash navigation to avoid crediting a cross-route interval.

## Verification
- React tests open new collapsed sections and check companion explicit read/write, progression, and date payload.
- Live Chromium test follows the persisted plan, marks an activity on a learning route, returns home, and checks persistence, in addition to existing long-term plan and report tests.
- File-backed legacy H2 fixture: create old blank-exam table and daily plans/marks, create real H2 backup, restore to separate directory, apply current four relevant schema scripts twice, verify answer/score/default metadata/marks and new observations survive and original DB remains unchanged.
- Daily integration test rejects stale-date writes and verifies no accidental marks.
- Existing Docker isolation (no network, read-only FS, dropped capabilities, unprivileged user, bounded processes/memory/time/output), AI budgets, test suites and backup consent are retained. Existing sandbox already propagates infrastructure launch failures rather than recording an incorrect submission. This PR does not claim comprehensive adversarial isolation testing.

## Limits / release gates
- Latest CI must pass separately. Synthetic legacy fixture is not a complete historical user database. Test a copy of the actual user DB, including all old tables and snapshots, before switching branches.
- No real user-PC Ollama/GPT/Claude or Multi AI verification, no real long-term learning gains, no actual user usability observation yet. No paid AI calls.
- Before Main merge: check stacked PR dependency order (#38→#39→#40→#41→#42→this PR), compare against Main, back up DB, verify restored copy, run latest local environment checks and browser flows. Explicit approval required for merge.
- Remaining improvements: richer integrated learning session with per-step evidence, actual infrastructure-versus-learner failure taxonomy across every grader, adversarial sandbox and concurrent cleanup checks, actual user backup recovery rehearsal, and iterative usability feedback. Do not add features merely to increase counts.
