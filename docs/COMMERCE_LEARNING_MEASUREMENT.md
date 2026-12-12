# Commerce learning measurement (#52)

Base: #51 stabilization commit 2279a1a. Separate branch; no main merge or learning DB schema changes.

## 1. Browser regression
The #51 real Chromium run failed because the reflection-save button stayed disabled after entering text. The test now waits for enabled session hydration, uses keyboard input, checks the actual text, and still requires save and the next persisted stage. This is a smoke-test change, not proof of the exact underlying UI race.

## 2. Model evaluation
The public fixture benchmark at /api/workbench/commerce-evolution/review-benchmark uses three excerpts: V5's reference key forwarding, the existing Docker-tested ignored-key mutation, and a truncated excerpt of the failing version. Expected labels are editorial classifications (FORWARDED/IGNORED/INSUFFICIENT), not model-generated ground truth. The first two full implementations were verified by #50 Docker CI; the third is deliberately missing context, not a third independent execution. NON_PASS does not assert a specific test exception.

The arms are OLLAMA, GPT, CLAUDE, OLLAMA_REVIEW, GPT_CLAUDE_REVIEW and ALL_REVIEW (Ollama→GPT→Claude). All use the same three excerpts, and each later provider independently reconsiders the prior unverified output. Strict JSON, all IDs exactly once, exact unique quotes; invalid output is UNSCORED, never auto-retried. Model/provider, latency, reported tokens, per-stage correct count, final correct count and completion are separate. No model sees private submission code or expected labels. The three cases are far too small to infer general coding-review quality, independent learning, or a statistically significant improvement. Model settings and call counts differ. Use the existing broader ModelBenchmarkController (editorial evidence claims) for additional comparisons.

### Windows PowerShell
Start the existing local learning server with Ollama configured (LOCAL_AI_ENABLED=true, OLLAMA_MODEL=qwen3:4b or installed local model); keep default loopback binding. From the repository root:
- Plan only: `python scripts/verification/commerce_review_benchmark.py`
- Actual local run: `python scripts/verification/commerce_review_benchmark.py --arms OLLAMA OLLAMA_REVIEW --repeat 2 --execute --output target/commerce-local.json` (max 6 local calls).
- Only if GPT/Claude API credentials and models are already configured and paid calls are explicitly desired: `python scripts/verification/commerce_review_benchmark.py --arms OLLAMA GPT CLAUDE GPT_CLAUDE_REVIEW ALL_REVIEW --execute --allow-cloud --output target/commerce-all.json` (max 2 local + 6 cloud calls).
- GPU inventory from nvidia-smi is recorded if available; this is not proof that Ollama used the GPU. Check actual Ollama processor allocation with `ollama ps` while the model is loaded. Model timing is server elapsed time, not GPU-only throughput. Cold/warm runs differ; preserve raw run reports and settings. No actual RTX 4060 or paid model measurements were performed here.

## 3. Database concurrency experiments
Separate opt-in ConcurrencyExperimentTest, not a learner contract; excluded from existing CLI contract hashes. Tests use disposable lab H2/MySQL only, create/drop a dedicated probe table, and never touch the learner DB.
- Stale version compare-and-swap: reject stale update and retry with a fresh version.
- READ COMMITTED vs REPEATABLE READ: read, commit another connection's change, re-read.
- Opposite lock order: require a detected SQLState 40001 victim, roll back and retry the entire transaction once with consistent row order, verify both final row values.
- Same 80 committed increments with four workers for CAS and SELECT FOR UPDATE: report elapsed ms, operations/sec and optimistic retries. Correctness assertion only, no performance threshold. Tiny single-process experiment, not production benchmark or JPA @Version exercise.
CI runs both engines and preserves raw experiment logs under target/evolution-ci/experiments-h2 and experiments-mysql. Local opt-in only with the disposable compose DB:
`$env:EVOLUTION_EXPERIMENTS="true"`
`$env:EVOLUTION_MYSQL="false"`
`mvn -f labs/commerce-evolution/pom.xml -Dtest=ConcurrencyExperimentTest test`
For MySQL start labs/commerce-evolution/compose.yml, set EVOLUTION_MYSQL=true, run the same command, then stop the disposable compose service. Never point the test at a production database.

## 4. Delayed learning observation
Commerce Evolution now offers a read-only follow-up panel anchored to a selected current V5 MySQL 34/34 PASS. Nonoverlapping elapsed windows [1,3), [3,7), [7,14), [14,28), [28,35) days. No early credit; first current-revision SELF rating per relevant retention card in each window (Spring transaction, MySQL isolation, Java concurrency). NOT_DUE/DUE/OBSERVED/MISSED are observations, never grades or inferred memory probabilities. Existing retention self-assessment is distinct from automatic contract results. Existing standalone seat-cancellation first-ever attempt per DB is shown separately even if before the anchor; progressive attempts excluded. Existing recall/blank exam/project links remain. No automatic schedule creation, new independent unseen exam, claim of independent authorship or causal improvement. Real long-term learning data requires elapsed time and actual learner activity.

## 5. Verification boundaries
CI tests use mocked model responses and real disposable DB probes. No model calls, no new dependencies, no learner schema changes, no main merge. Actual local inference quality, GPU allocation, cloud collaboration, real longitudinal results, independent novel implementation, production JPA locking/recovery and load performance remain separate validation tasks. Keep this PR draft until whole CI is verified.
