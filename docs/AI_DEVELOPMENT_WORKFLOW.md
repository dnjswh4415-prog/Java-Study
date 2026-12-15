# Java-Study AI engineering workflow

## Purpose
Build independent Java/Spring/MySQL backend competence, not feature or commit volume. The main Java 21/Maven/React app is local-only and stores learning evidence in H2; separate MySQL labs must be evaluated on their own engine. Confirm actual versions and state before each cycle. Read AGENTS.md first.

## Skill routing
- [development-orchestrator](../.agents/skills/development-orchestrator/SKILL.md): Execute a complete Java-Study development cycle, choose the next highest-value task, coordinate independent agents, verify and hand off changes.
- [project-analysis](../.agents/skills/project-analysis/SKILL.md): Inspect current Java-Study architecture, latest branch and CI, find missing features, regressions, dependencies and technical debt before implementation.
- [java-development](../.agents/skills/java-development/SKILL.md): Develop or review Java 21 exercises, JVM traces, grading, domain logic, and implementation tasks.
- [spring-development](../.agents/skills/spring-development/SKILL.md): Implement or review Spring Boot APIs, service logic, JPA integration, validation and backend practice labs.
- [mysql-analysis](../.agents/skills/mysql-analysis/SKILL.md): Review SQL, MySQL lab exercises, JPA mappings, transactions, isolation, locks, indexes and data correctness.
- [learning-design](../.agents/skills/learning-design/SKILL.md): Design Java, Spring and SQL learning paths, active recall, spaced review, hints, independent tests and transfer tasks.
- [test-engineering](../.agents/skills/test-engineering/SKILL.md): Create and run targeted unit, integration, frontend, browser, sandbox and grading tests with reproducible evidence.
- [regression-check](../.agents/skills/regression-check/SKILL.md): Protect existing functionality, learner records, API contracts and prior behavior after changes.
- [security-review](../.agents/skills/security-review/SKILL.md): Review permissions, secrets, code execution isolation, privacy, local-only exposure and external AI consent.
- [ai-optimization](../.agents/skills/ai-optimization/SKILL.md): Evaluate GPT, Claude and Ollama routing, context, evidence, caching, accuracy, latency and budget.
- [git-management](../.agents/skills/git-management/SKILL.md): Manage safe branch selection, small commits, pull requests and CI evidence for Java-Study.
- [productivity-analysis](../.agents/skills/productivity-analysis/SKILL.md): Measure development throughput, human intervention, rework, test coverage and AI cost to improve engineering workflow.
- [project-handoff](../.agents/skills/project-handoff/SKILL.md): Document completed work, decisions, test evidence, remaining blockers and the next safe development task.

## Cycle
Inspect current branch, latest relevant PR/CI and tests; establish baseline. Inventory existing features and docs. Rank candidate tasks on learning benefit 30%, backend relevance 25%, stability/security 20%, maintainability 15%, development efficiency/cost 10%, each rated 0–10 with evidence. Resolve critical security or service regressions first; consider dependencies and risk before selection. Define bounded scope, acceptance criteria and tests. Implement the smallest coherent change; coordinate isolated agents/worktrees only if tools support them; otherwise sequentially review. Validate, fix, review, commit, update existing documentation and hand off. Continue within actual execution budget only. Never repeat an identical failed fix indefinitely; after three attempts at the same reproducible issue, log and block it.

## Quality gates
1. Requirements and existing behavior preserved.
2. Build succeeds for affected modules.
3. Relevant normal, boundary, failure and integration tests pass.
4. Regression checks preserve learner data, snapshots, first submissions, answer visibility, schedules and prior questions.
5. Maintainability and independent review where available.
6. Local-only exposure, sandbox, secrets, consent and privacy checked.
7. Learning objective and observable evidence defined; longitudinal results require actual learner data.
8. Remote CI explicitly checked when available; pending, skipped, failed and passed are different.

A gate may be not applicable with a reason, blocked, or not run; never call unverified work fully verified. Do not weaken tests to pass. Existing baseline failures must be differentiated from introduced failures.

## Boundaries
No direct main modifications, unauthorized merge, destructive Git commands, deletion of existing features, real database schema migrations, production/server changes or paid model calls without explicit approval. No public exposure of unauthenticated local app. Preserve real data and use disposable fixtures. Do not copy secrets to logs/docs. No automatic paid provider fallback. Stop for approval, unavailable tools, unsafe changes, exhausted resources or no safe next task.

## Output
Record actual branch/SHA/PR and CI; selected task and acceptance criteria; changed paths, decisions, test commands and results including skips; regression/security/learning evidence; actual model calls/cost or not measured; remaining blockers and next task. Distinguish implemented, verified and unverified. Track comparable verified requirements, elapsed/human time, rework and cost, not LOC/commit counts. Use existing documentation where possible.

## Invocation
In a Codex session opened at the repository, select the development-orchestrator skill (e.g. `$development-orchestrator`) and provide task or cycle scope. Specialist skills may be selected directly. The files do not launch agents, install providers, schedule background work or enforce permissions mechanically. Actual tool and sandbox permissions still apply.
