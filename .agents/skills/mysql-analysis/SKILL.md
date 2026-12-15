---
name: mysql-analysis
description: Review SQL, MySQL lab exercises, JPA mappings, transactions, isolation, locks, indexes and data correctness.
---

# mysql-analysis

Distinguish H2 learner records from separate MySQL 8.4 labs; verify actual engine/version from config. Never infer MySQL behavior from H2. Build representative boundary fixtures and expected results; test constraints, rollback, concurrent updates, idempotency and query plans when applicable. Use isolated disposable databases, not actual learner files. Do not modify schema or run migrations without approval; propose and test alternatives in disposable fixtures only where permitted. Report real MySQL execution separately from mocked or H2 tests; explain lock/transaction assumptions and limitations.

Always follow AGENTS.md and the user's authorization. Report evidence and limitations in Korean unless requested otherwise.
