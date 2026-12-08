# Evidence-guided learning session

## Baseline and scope
Stacked on #43 fix 3714187 (mobile browser expected count after marking a second daily activity). #43 original Java/React/migration passed, live browser failed on the obsolete count; rerun 47963602446 was blocked before Maven tests by Maven Central HTTP 429. Latest CI remains a release gate. Main untouched.

First curated track: Spring transaction, eight stages. Not a generic session generator for all 49 lessons.

1. Two server-scored prerequisite multiple-choice questions.
2. Learner reflection (20–2000 characters, self-recorded, not scored).
3. Current-revision Spring transaction prediction record.
4. Full H2 reservation project contract result.
5. Full MySQL reservation project contract result (same task; source equality across engines is not verified).
6. Two fixed code/behavior judgment questions.
7. Full MySQL seat-cancellation transfer project result.
8. Saved transaction interview with self-assessment, not an objective mastery score.

Sessions and event summaries persist in additive local H2 tables. Explicit start resumes an active session; historical sessions retained and abandonment preserves events. User can leave and return; latest record is retrieved explicitly. Current step is checked under a row lock. Existing records from before step entry, mismatched assessment versions, wrong engines, partial contract counts, and failures cannot satisfy objective gates. Existing project/quiz scoring remains the source of evidence; no actual code executes from this new controller. No automatic AI calls, changes to daily plan or mastery score. Existing routes and feature flags remain unchanged.

Current evidence is read from existing server tables, not asserted by the browser. Historical event evidence retains record ID, evaluation time and counts where available; no full submission code is duplicated. Current-version identifiers/contract totals are read from the existing catalogs at startup. This track's revision must be bumped when assessment semantics or linked revision changes. The two quizzes are editorial fixed examples; repeat attempts can involve memorization. A completed session means the stated conditions were met, not independent expertise or verified unaided work. MySQL grading must be configured before stages 5/7; a disabled environment blocks progression rather than manufacturing a pass.

## Verification
- Java integration test exercises all eight steps using synthetic DB assessment fixtures, older/mismatched revision, different engine, partial counts, failure, no evidence, stale writes, resumption and abandonment.
- React regression checks explicit start and missing-evidence gate; existing navigation updated from 20 to 21 entries.
- Real browser smoke exercises initial quiz, reflection, reload/resumption and missing-evidence disabled submit; grading disabled in that browser scenario. Existing actual Docker/MySQL suites remain separate.
- No new full real learner run, actual user database migration, or AI model comparison performed here. Latest CI must pass before merging.

## Next
Broaden beyond transaction track only after verifying this vertical slice: Java concurrency, JPA query performance, security and payment workflows; richer code-review tasks with executable defects; evidence-linked remediation and unseen requirements. Preserve Main and prior feature branches until explicit integration approval.
