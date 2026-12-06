# 49-unit lesson quality follow-up

Baseline: #40 commit 408241b (full CI successful before this change).

## Review findings and changes
- Existing depth units: 26 Java + 10 Spring + 11 MySQL + 2 H2 = 49. They already have mechanism, choice/alternatives and three editorial self-check prompts per unit.
- Added one distinct fixed backend transfer scenario per unit, with concrete input/conditions, expected outcome, and observable verification criteria. These 49 cases complement rather than replace the existing 147 questions.
- Learner writes a prediction before opening the explanation. Editing the prediction hides the explanation again. Session only, no grading, DB mastery updates, AI calls or automatic execution.
- Each case links to the existing RAG screen with its domain and query prefilled. Search is explicit. The linked evidence is related to the topic, not a certification of the entire scenario.
- Corrected the Java String literal explanation: equal string literals follow the language interning rules; runtime input and new String do not guarantee reference identity.
- H2 depth lessons now identify the official H2 SELECT documentation as the actual-engine reference and retain the existing PostgreSQL conceptual comparison link.

## Verification
- scripts/verification/check_java_depth.py still runs all 26 existing Java examples, checks the 23 backend depth unit mappings, and now verifies the 49 distinct transfer cases and matching source domains.
- LessonTransferEvidenceTest checks that all 49 case queries retrieve their designated evidence through the actual search implementation.
- React interaction test checks the prediction gate, explanation hiding after editing and RAG navigation target.
- The 17 previously implemented runtime evidence experiments and existing coding exercises remain separate. No claim is made that each of the 49 new cases is executed or automatically graded.
- Static cross-check during editing: 49 expected and 49 actual IDs, no missing IDs, no missing designated retrieval candidates under a reproduction of the keyword scorer. Actual Java retrieval and full regression CI are separate.

## Remaining limits
The new scenarios are editorial expectations. This change is a content improvement and structural/link audit, not independent verification of every factual statement against external primary documentation. Future content review should prioritize actual execution of backend cases, wrong-answer explanations, and delayed transfer performance. User-PC model quality and real learning gains have not been measured.
