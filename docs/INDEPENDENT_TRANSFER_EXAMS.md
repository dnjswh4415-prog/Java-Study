# Independent transfer and counterexample exams (#53)

Base: #52 5f87aff. #51 both CI workflows passed; #52 Commerce Evolution CI passed including all new JDBC experiments. #52 Java CI is still in progress at the time of branching.

## Independent implementation
The existing Java blank exam catalog adds two new domain tasks (wallet-transfer-ledger and job-lease-state), with 6 fixed cases each. Earlier eight tasks, eight delayed variants, revisions, and stored results remain intact. No hints, starter code or model calls in the blank editor. Wallet task checks conservation, idempotency and changed payloads, failed requests not consuming keys, case sensitivity and boundaries. Job task checks ownership, replay, invalid transitions, release/reclaim, terminal completion and case-sensitive IDs. These are standalone Java input/output domain simulations, not actual Spring HTTP endpoints, MySQL transactions or multithreaded systems. Existing standalone Spring seat-cancellation remains available for actual backend integration. Existing blank-exam storage, assistance/time self-report and first-exam observation are reused; no schema modification. Existing grading stops at the first failure, so passed count is the verified prefix rather than an exhaustive count on failed attempts.

## Counterexample examination
Open the explicit 결함 탐색 문제 열기 panel in Java 백지 코딩 시험. Two deliberately mutated reference programs are presented (wallet key conflict and job terminal state). They are synthetic defective code, not actual AI outputs. The learner chooses an input within a bounded grammar and writes their predicted output according to requirements. The server runs a fixed reference and fixed mutant with the exact same learner input using the existing DockerSandbox. PASS needs both a correct predicted reference output and different mutant output. Nonzero process exit is UNSCORED; equal outputs or incorrect prediction are REVISIT. This is not a claim that a given reference is globally correct. Model/provider calls, auto-run, persisted defect exam score and new schema are absent. The panel shows outputs after execution; no reference source is sent in the catalog. A local learner can inspect repository files, so "unseen" and unaided work cannot be certified. No new delayed variants for the new exams in this PR.

## Actual measured #52 concurrency evidence
GitHub Actions run 48993785106, job 150694125364, isolated disposable DB probes, 4 workers and 80 successful increments:
| DB | Mode | elapsed ms | ops/s | retries |
| --- | --- | ---: | ---: | ---: |
| H2 | FOR UPDATE | 30.499 | 2623.058 | 0 |
| H2 | CAS | 35.593 | 2247.622 | 90 |
| MySQL | FOR UPDATE | 100.932 | 792.615 | 0 |
| MySQL | CAS | 128.394 | 623.083 | 83 |

Both engines detected one deadlock victim, retried and reached rows (2,2); READ COMMITTED observed 0→1; REPEATABLE READ observed 1→1 after another committed update. A single tiny high-contention run is not a general performance ranking, JPA @Version implementation or production load benchmark.

## Model terminology
Ollama is the local runtime/model manager, not itself an LLM. Existing benchmark arm IDs such as OLLAMA and ALL_REVIEW are provider/runtime routing identifiers, retained for compatibility. Compare the actual model names returned in each stage (e.g. Qwen3 4B served via Ollama, configured GPT and Claude). No actual model calls or RTX 4060 inference measurement in this PR. The public three-case benchmark remains insufficient for broad model ranking.

## Verification
New Java tests cover input validation, correct prediction and output-difference gates and disabled sandbox; GRADER_SMOKE runs both mutants/reference programs in real containers. Existing BlankExamTest verifies the new reference programs on every fixed case. New React tests check explicit user interaction, reset and disabled execution. Keep the PR draft until whole CI is verified; no Main change, user DB change or paid call. Future work: larger independent Spring integration requirements, new delayed variants, persisted counterexample evidence and larger actual model review cases.
