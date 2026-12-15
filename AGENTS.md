# Java Study Coach
Local single-user study app. Do not expose it publicly; no main-app authentication. Maintain learner evidence, distinguish reading/self-rating from objective test results. Prefer deterministic learning paths and official sources before opt-in model calls. Keep real external requests separate from mocked CI. Never store credentials or backups in Git. Preserve DB records; validate migrations and recovery. Java 21 / Maven / React. New development should pass CI and be reviewed for learning value, not simply add features. Preview uses an in-memory DB and disables optional model and lab features; loopback by default.

## AI engineering workflow
Use repository skills under `.agents/skills/` for repeatable workflows; use `development-orchestrator` for broad development requests and only relevant specialist skills for bounded changes. Read `docs/AI_DEVELOPMENT_WORKFLOW.md` for ranking, gates and stop conditions. Preserve existing features and data; never modify main, merge without approval, run real DB migrations, deploy or call paid model APIs without explicit authorization. Do not weaken tests or expose the app. Use isolated test data. Report real evidence, skips and blockers. Skills are instructions, not an authorization or proof of execution.

## Executable engineering gate
Read docs/ENGINEERING_HARNESS.md. Before committing, stage intended changes and run the change-policy gate against the actual PR base. A blocked gate is not approval to bypass policy. Run existing relevant application tests separately. Review changes to the harness and workflows independently.

## Engineering cycle (V4–V6)
Read docs/ENGINEERING_CYCLE.md. Plan tasks and dependencies before parallel work. Run local workers only when explicitly authorized, with reviewed adapters and safe credentials/environment. Preserve full run history and stable IDs; require independent integration review and existing Quality Gates. Do not claim real agent execution, learning improvement or throughput beyond recorded evidence.
