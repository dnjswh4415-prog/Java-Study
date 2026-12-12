# Visual learning feedback (#54)

Base #53 ff87fd8. #52 both workflows passed. #53 Commerce Evolution CI passed; last Docker regression still in progress when branching. This change prioritizes explanations over new project count.

## Learning experience
- Ten curated fixed scenarios: String equality, numeric overflow, atomic transaction rollback, concurrent stock updates, idempotency, authorization/ownership, DB uniqueness, filtered pagination, LEFT JOIN, and transaction isolation.
- Each has why/when, illustrative code snippets, a prediction with local explanation, two synchronized state columns, step controls, reset, an application question and an actual verification suggestion. Isolation uses neutral READ COMMITTED/REPEATABLE READ labels, not universally wrong/right.
- Linked to selected Java depth, Spring and MySQL lessons by explicit unit IDs. In Commerce Evolution, ten mapped failed/error contract IDs can open a related visual lesson through the existing failure hint. Repeated-failure recommendations also link to the same local visual explanation. Unmapped cases retain existing hints; no invented mapping.
- Actual recorded FAIL/ERROR is distinguished from a fixed conceptual illustration. The visual states are not actual traces of the submitted code, do not identify its faulty line, and do not show hidden inputs. No edits or AI calls. Prediction is transient and not a recorded mastery score.
- MySQL public SELECT result comparison uses existing actual/expected response rows, comparing by position exactly as the public contract does. Distinguishes SQL NULL from string "NULL", missing cells/rows, order and value differences; displays up to 100 rows with existing full public JSON retained. A public match is not a claim that private tests passed.
- Scoped responsive CSS, native details, labels, buttons, progress and text statuses. No new navigation items, dependencies, server API, or schema changes.

## Verification
React tests cover scene validity, known case mapping, prediction and reset, step transitions, failed-contract integration without extra API calls or code changes, isolation neutrality, SQL row comparison and missing data. Existing Java, MySQL, Docker, Chromium and Commerce CI are retained. Final CI required before considering #54 stable.

## Limits and next work
The ten scenarios cover selected high-value concepts, not all 49 units or 34 Commerce contracts. Examples are authored teaching simulations, not a dynamic Java debugger or SQL execution plan viewer. Java blank-exam failure traces, detailed code execution instrumentation, real JPA entity state timelines, and expanded topic coverage are subsequent work. Actual learning effectiveness and local model performance remain unmeasured. Main and existing learner data are untouched.
