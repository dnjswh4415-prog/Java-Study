# V4–V6 Engineering Cycle

The tool coordinates local trusted workers; it does not create an AI provider, call a model, or auto-merge. It complements V3 and the existing learning app. Run from a clean non-main branch with Python 3.11 and Git. Keep manifests and reports outside the repo or in ignored local directories; do not commit learner data, private paths or secrets.

## V4: Plan and dispatch
A task manifest has a tasks array. Each task declares id, skill (one existing specialist skill), paths (explicit repository-relative paths or directory prefixes, no globs), depends_on, test (engineering/java/frontend), and acceptance (human-readable criteria). Example: docs/engineering-cycle.example.json.

```sh
python scripts/engineering/engineering_cycle.py plan docs/engineering-cycle.example.json --workers 3
```

Plan rejects duplicate IDs, unknown dependencies, cycles and unsafe paths, and schedules overlapping paths in separate waves. This is scheduling, not automatic semantic task decomposition; the orchestrator writes the manifest after inspecting project context. A task can depend on another even without path overlap.

The explicit `run-wave` command runs only the first independent wave, in separate local Git worktrees and branches, up to 8 concurrent workers (default 3). Provide an executable worker adapter you have independently reviewed, using absolute paths for its executable/script if necessary. The adapter reads one task JSON object from stdin, loads the specified SKILL.md, makes only approved changes, stages them, and exits nonzero on failure. An optional Codex CLI adapter is bundled (see below); a custom adapter may invoke an authorized local coding agent or implement a deterministic action. It must not commit, merge, deploy, call unapproved model APIs, or access real learner data.

```sh
python scripts/engineering/engineering_cycle.py run-wave docs/engineering-cycle.example.json --workers 2 --timeout 120 --out /absolute/private/run-1.json --worker python /absolute/reviewed/worker.py
```

Use an output file that does not exist. `--worker` must be last. Timeout is per worker/test/gate command, not total run time. The tool runs scope checks, original checkout V3 gate, a selected fixed test recipe, and repeats scope/gate checks. Only staged nonempty changes inside declared paths with unchanged worker HEAD/branch can become a candidate. Recipes use existing engineering unittest discovery, root Maven tests, or frontend npm test; dependencies and tools must already be available. Output omits raw subprocess stdout/stderr to avoid secret leakage. Reproduce failures locally using relevant test commands.

Worktrees are not sandboxes. The worker and test code run with local process permissions and inherited environment, may access network or files outside the worktree, and a timeout does not guarantee descendant process termination. Use only trusted reviewed adapters, a separate restricted environment without secrets, disposable data and no paid provider credentials. Path checks cannot prove absence of external side effects. Review changes to the gate/test code independently. Do not run against production.

Results are retained for review; candidate does not mean integrated, independently reviewed, or accepted. Do not auto-merge. Inspect each staged diff and complete existing Quality Gates, commit approved candidates on their worker branches, integrate only into an authorized feature branch, verify integrated tests, and remove worktrees after review using normal Git commands. Before running a dependent wave, update the manifest to remove only actually integrated tasks and their satisfied dependencies; run again from the new clean feature head. Do not mark a failed task complete. No automatic cleanup or subsequent wave execution.

## V5: Failure feedback
Each run writes a separate JSON report. Supply all previous reports via `--history` before `--out` on subsequent runs. Preserve stable task IDs; the runner blocks after 3 recorded failed attempts for the same ID. Duplicate run IDs are rejected. Reports distinguish worker exit, timeout, scope, gate, test, setup, retry-blocked and candidate. Report aggregates repeated categories (not proven root causes) and proposes focused reproduction/review. The owner must review and convert confirmed causes to regression tests, Skill or workflow changes through the existing quality gate. No automatic self-modification, no hidden retries, no auto-reset; history is user-provided and omitting it defeats the advisory limit.

## V6: Evidence
```sh
python scripts/engineering/engineering_cycle.py report /absolute/private/run-1.json /absolute/private/run-2.json
python scripts/engineering/engineering_cycle.py compare /absolute/private/comparison.json
```
Report gives actual per-wave elapsed time, summed worker time, attempts, failures, candidates and candidates/hour (not integrated throughput). Sum of worker durations is not wall time. Unknown verified integration, human time, cost and learning effect remain null. No automatic cost telemetry.

Compare takes a JSON object with baseline and current records. Each must declare identical scope, evidence references (actual local review/CI/measurement IDs), verified_tasks, elapsed_seconds; optional human_seconds, rework_seconds, model_cost with matching currency, and model_cases/model_correct, retention_cases/retention_correct, transfer_cases/transfer_correct. Example data is synthetic; never use it as a measured result. Same scope is an owner assertion, not independently authenticated. Only compare equivalent acceptance criteria, difficulty, test coverage, cohort and retention intervals; no causal claims. Reported verified throughput ratio is null if baseline is zero. Unknown values remain null. Model and learner metrics require actual evidence; never use fabricated counts.

## Verification
Run `python -m unittest discover -s scripts/engineering/tests -v`. The existing AI Engineering Gate workflow discovers the new tests without weakening existing CI. Fixture tests use actual temporary Git worktrees and local dummy workers; the fixture gate is a stub, and V3 has its own separate suite. Codex adapter tests mock the CLI and Git calls. Real GPT/Claude/Ollama/Codex cooperation, actual V3 gate inside a live worker run, integrated Java/Commerce tests, productivity improvement, and longitudinal learning outcomes remain separate validation tasks.

## Optional Codex adapter
Install and sign in to Codex CLI independently; check your installed version and available usage before running. The adapter uses noninteractive workspace-write mode with no approval escalation, as documented in [OpenAI's iterative repair example](https://developers.openai.com/cookbook/examples/codex/build_iterative_repair_loops_with_codex). It reads the task and specialist skill, refuses common provider API key environment variables, requires an engineering worker branch, checks scope, then stages the changes outside the agent. These checks are not an authentication/billing guarantee. Use an isolated trusted configuration without secrets. Explicitly opting in may consume your Codex plan quota or incur charges according to account configuration. No real model usage was performed for this implementation.

Example after reviewing the manifest, replacing all absolute paths (PowerShell users can use quoted Windows absolute paths):
```sh
python scripts/engineering/engineering_cycle.py run-wave docs/engineering-cycle.example.json --workers 2 --timeout 180 --out /absolute/private/run-1.json --worker python /absolute/repo/scripts/engineering/codex_worker.py --allow-codex-usage --timeout 120
```
Adapter timeout must be lower than outer timeout. Do not bypass the sandbox or allow automatic approval escalation. Inspect process cleanup if timeout occurs. The mocked test validates flags, opt-in, key refusal and allowed-path staging; real Codex login, CLI compatibility on Windows and model collaboration are not verified here.
