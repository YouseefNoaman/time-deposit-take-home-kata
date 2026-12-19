---
name: acceptance-check
description: Check the finished time deposit kata against every requirement in the brief, with evidence. Use before submission or when asked whether the kata is complete.
---

Go through `README.md` and report each item as pass, fail or not checked, with evidence. Do not fix anything unless asked.

1. From `java/`, run `mvn -B -ntp clean test` with Docker running. Record the test counts, and treat skipped tests as not checked.
2. Start the app against a disposable PostgreSQL container, using the project's documented instructions.
3. Fetch the OpenAPI document and count the operations: there must be exactly two. Cross-check the controllers for undocumented endpoints.
4. Call both endpoints as the instructions describe, with and without the date. Confirm the six response fields and that updates persist.
5. Compare the database's actual table names, column names, types and nullability with the brief.
6. Confirm the calculator tests use literal values and also pass against the original calculator.
7. Confirm `ASSUMPTIONS.md` exists and that no other file states an assumption (search for "assum"), and that `AI_USAGE.md` covers agent setup, models and cost with no placeholders left.
8. Confirm the Swagger instructions exist, the history is atomic, and no secrets or build output are tracked.
9. Stop only the app and container you started.
