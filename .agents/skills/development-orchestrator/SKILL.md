---
name: development-orchestrator
description: Execute a complete Java-Study development cycle, choose the next highest-value task, coordinate independent agents, verify and hand off changes.
---

# development-orchestrator

Read AGENTS.md and docs/AI_DEVELOPMENT_WORKFLOW.md. Establish branch/head, current CI, baseline failures, available tools and approvals. Use project-analysis to inventory actual code and evidence. Rank tasks with the documented rubric; select one bounded task with acceptance criteria, dependencies, tests and stop conditions. Invoke relevant skills only. If subagents are available, assign non-overlapping paths and isolated worktrees; otherwise work sequentially and disclose this. Review independently where possible, run test-engineering, regression-check and security-review as applicable. Never bypass a gate; record blocked gates. Retry a reproducible failure at most three times, then record it and consider another independent task. Use git-management and project-handoff to finish. Continue only within the current authorized execution budget; never claim background work or automatic agent execution. Stop at approval boundaries or when no safe work remains.

Always follow AGENTS.md and the user's authorization. Report evidence and limitations in Korean unless requested otherwise.

Run the executable change-policy gate described in docs/ENGINEERING_HARNESS.md before committing. Record its JSON status separately from application tests and CI; never bypass a blocked rule.

Use scripts/engineering/engineering_cycle.py and docs/ENGINEERING_CYCLE.md for manifest planning, opt-in local worker waves, failure history, and evidence reports. Candidate output requires independent review and integration tests; never auto-merge. No worker adapter or provider is implied. Retain all previous reports for retry limits and use measured evidence only.
