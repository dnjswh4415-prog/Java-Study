# Spring Boot course lab — Java 21 / Boot 3.5.12

This independent reference project uses in-memory H2, Spring MVC, Validation, Data JPA and Security. It does not share the study coach database. It is intentionally local-only, disposable, not production security, and does not implement JWT/OAuth2 or MySQL.

From repository root: `mvn -f labs/spring-boot-course/pom.xml test`. Open this pom in IntelliJ; copy the project before experiments. Tests should initially pass. Predict, introduce a small fault, run the relevant test to observe failure, repair, and explain why.

| Unit | Exercise / observation |
|---|---|
| IoC | PlainJavaLabTest: replace the Gateway |
| Boot | SpringLabTest#configurationIsBound: change external page limit |
| MVC / layers | SpringLabTest#httpReturnsJsonAndNotFound: inspect status and response DTO |
| JPA | SpringLabTest#renamePersistsAcrossTransactions: remove service transaction in a disposable copy |
| Transaction | RollbackLabTest: audit failure and independent DB read |
| Security | SpringLabTest#securityEnforcesRolesAndCsrf: test 401/403 and successful access |
| Validation | SpringLabTest#validationAndConflictAreDifferent: format vs business rule |
| Testing | Compare PlainJavaLabTest with RollbackLabTest |
| Performance | SpringLabTest#paginationIsBoundedAndOrdered: page bounds and stable sort |

The successful reservation test observes both stock and audit persistence. The rollback test mocks the audit failure while using real JPA. The two app contexts are separate; DB is disposable. The default CSRF protection is on. For optional local server run, set LAB_DEMO_PASSWORD to a temporary password (otherwise random), and run `mvn -f labs/spring-boot-course/pom.xml spring-boot:run`. GET http://127.0.0.1:8082/api/items is public; mutations require admin Basic credentials plus CSRF; automated MockMvc exercises handle the latter. Do not expose the server or reuse the password elsewhere. This is not a browser code execution system; CI runs only repository reference tests.

RollbackLabTest forces the JPA UPDATE with flush, observes it through JDBC within the same transaction, injects an exception, then verifies the restored quantity outside that transaction. A separate probe compares external proxy calls with self-invocation. The rollback context has an independent in-memory database.
