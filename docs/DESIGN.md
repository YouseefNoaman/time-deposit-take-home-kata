# Design: time deposit service

**Status:** implemented in `java/`. Use cases and flows are drawn in [`DIAGRAMS.md`](DIAGRAMS.md); the build order is in [`PLAN.md`](PLAN.md). Where a decision fills a gap in the brief, the gap is recorded in [`../ASSUMPTIONS.md`](../ASSUMPTIONS.md) and nowhere else.

## 1. How this design was decided

A baseline plan from one architect agent was reviewed by a committee of six AI agents, each with a different point of view. The main session chaired and made the final rulings.

| Seat | Looked at |
|---|---|
| Coherence and flow | Request flow, layer boundaries, mappings, naming, the interest-rule design |
| Security | Threat model, the update endpoint as an abuse vector, secrets, exposure, audit |
| Logging and monitoring | What is logged and where, health, metrics, correlation |
| Scalability | Limits of the update and read paths, batching, locking, several instances |
| Quality | Test strategy, proof that tests are load-bearing, build and conventions |
| Brief guardian | Challenged every proposal against the brief and against over-engineering |

1. **Round one:** the five specialist seats each wrote a position paper: 58 proposals in total, each with the options considered and a status.
2. **Round two:** the brief guardian gave a verdict on every proposal marked for building, listed the conflicts between seats, and re-ran the numeric claims against the original calculator.
3. **Ruling:** the chair settled each conflict. Section 4 records them; section 5 lists what was cut.

Each decision below has one of three statuses:

- **Build:** part of this solution.
- **Document:** the production path, described in section 6 and not built.
- **Rejected:** considered and not wanted, even in production.

## 2. The design in one page

```mermaid
flowchart LR
  Client --> Web["TimeDepositController<br/>adapter.in.web"]
  Web --> In["GetTimeDepositsUseCase<br/>UpdateBalancesUseCase<br/>application.port.in"]
  In --> Svc["TimeDepositService<br/>application"]
  Svc --> Dom["TimeDepositCalculator<br/>InterestRule<br/>domain"]
  Svc --> Out["TimeDepositRepository<br/>application.port.out"]
  Out --> Jpa["TimeDepositPersistenceAdapter<br/>adapter.out.persistence"]
  Jpa --> Db[("PostgreSQL")]
```

**`GET /time-deposits`**
1. The controller calls `GetTimeDepositsUseCase.getAll()`.
2. The service opens a read-only transaction and calls `TimeDepositRepository.findAllWithWithdrawals()`.
3. The persistence adapter runs one `left join fetch` query and maps entities to immutable `TimeDepositView` records.
4. The controller maps views to `TimeDepositResponse` and returns `200`.

**`POST /time-deposits/update-balances?date=…`**
1. The controller takes the given date, or `LocalDate.now(clock)` when there is none.
2. It calls `UpdateBalancesUseCase.updateBalances(asOfDate)`.
3. The service, in one transaction, loads every deposit with a row lock, ordered by `id`.
4. It passes the whole list to the existing `TimeDepositCalculator.updateBalance` in one call.
5. The adapter copies `balance` and `lastInterestAppliedDate` back onto the loaded entities, and the changes are written at commit.
6. The controller logs one line and returns `204`.

## 3. Decisions

### 3.1 Architecture and flow (coherence seat)

| # | Decision | Status | Alternatives | Reasoning |
|---|---|---|---|---|
| A1 | Controller → input port → service → output port → adapter | Build | Controller straight to the repository; no input ports | Each hop has one job, and the service is the transaction boundary. With `open-in-view: false`, no entity leaves the adapter. |
| A2 | `TimeDeposit` and `TimeDepositCalculator` stay in `org.ikigaidigital` | Build | Move them to a `domain` package | The starter test uses both from that package, so a reviewer's own test still compiles. ArchUnit selects them by name, and allows only those two and the main class in the root package. |
| A3 | Interest rules behind an `InterestRule` interface, held in one explicit list | Build | A global `age > 30` guard in the calculator; rules discovered as Spring beans (Document) | A new plan is one list entry or one class, and nothing existing changes. An explicit list means `new TimeDepositCalculator()` and the running app always use the same rules. |
| A4 | The calculator keeps the rounding, the unconditional `setBalance` and the date update, in a single pass per deposit | Build | Compute everything first, then apply | This is the code path the brief says is correct. A rule returns `balance * annualRate / 12` verbatim and never stores a monthly rate. |
| A5 | A separate read model, `TimeDepositView`, beside the mutable `TimeDeposit` | Build | Add withdrawals to `TimeDeposit`; return the view straight from the controller | `TimeDeposit` has no withdrawals, and a `Double` of 12345678.0 prints as `1.2345678E7`. Only the persistence adapter builds views, and nothing converts between the two types, so there is one source of truth. |
| A6 | Deposits are loaded for update with the five-argument constructor | Build | The four-argument constructor | The write-back copies both fields for every deposit. Without the stored date, a deposit that earns nothing would have its `lastInterestAppliedDate` wiped. This was a defect in the baseline plan. |
| A7 | The stored two-decimal balance is the balance of record | Build | Unconstrained `numeric`; `double precision` | A money column should hold 3.60, not 3.5999999999999996. The cost is that two API runs can differ by a cent from two in-memory calls (3.59 → 3.60 → 3.62, against 3.6099999999999994), so API tests carry their own literals. |
| A8 | "Today" is resolved in the controller from an injected `Clock` | Build | A nullable date passed into the use case; `LocalDate.now()` | The use case keeps the calculator's shape, an explicit date, so it is deterministic. The default is an API concern. |
| A9 | Every call adds a month of interest | Build | Skip deposits already credited (Rejected); a run ledger (Document) | The calculator writes `lastInterestAppliedDate` and never reads it. A guard would make the endpoint disagree with `updateBalance`. |
| A10 | Spring's default error handling, with no advice class | Build | `ProblemDetail` advice (Document); Bean Validation (Rejected) | The brief does not require error handling. The only client error reachable is a malformed date, which already returns `400`. |

### 3.2 API contract

| # | Decision | Status | Alternatives | Reasoning |
|---|---|---|---|---|
| P1 | `GET /time-deposits` returns a plain array ordered by `id`, with money as a JSON number backed by `BigDecimal` | Build | A page envelope; `Double` in the response | The brief says "retrieve all", so an envelope or default page would change what is returned. `BigDecimal` keeps two decimals and avoids exponent notation. |
| P2 | `POST /time-deposits/update-balances` with an optional `date` query parameter in ISO format, returning `204` | Build | `PUT`; `GET`; `200` with the list | The call is not idempotent, which rules out `PUT`. A `GET` could be fired by a browser prefetch. The brief defines no response body, and `GET /time-deposits` already returns the state. |
| P3 | The `date` parameter carries `@DateTimeFormat(iso = DATE)` | Build | Rely on Spring's default binding | The seats disagreed on whether the default accepts `2026-12-19`. The annotation costs one line and removes the question. |
| P4 | The OpenAPI document is generated by springdoc from annotations | Build | A hand-written `openapi.yaml` with a code generator | springdoc was smoke-tested on Spring Boot 4.2.1 here; generator support for Boot 4 was not. A hand-written file can drift from the code. |
| P5 | "Exactly two endpoints" is pinned twice | Build | The OpenAPI test alone | One test counts operations in `/v3/api-docs`. A second counts handler methods under `org.ikigaidigital`, which catches an endpoint hidden from the documentation. |

### 3.3 Data and persistence

| # | Decision | Status | Alternatives | Reasoning |
|---|---|---|---|---|
| D1 | The brief's tables and columns exactly, as quoted camelCase identifiers, with `numeric(15,2)` for money | Build | Snake-case names; `numeric(19,2)` | The brief names them. A `double` round-trips 15 significant digits, so a wider column would admit values the calculator cannot represent. |
| D2 | Explicitly quoted names in the JPA mapping, with `ddl-auto: validate` | Build | `globally_quoted_identifiers` | Hibernate's documentation advises against global quoting. Validation fails the build if the mapping and the migration disagree. |
| D3 | One transaction per update, with a pessimistic row lock on every deposit in `id` order | Build | `@Version` (needs a column the brief does not list); an in-JVM lock; an advisory lock (Document) | Either every deposit is updated or none is. A second run waits, then works from the committed balances, so no month is lost. The lock lives in PostgreSQL, so it also holds across several instances. |
| D4 | Write-back through the already-loaded entities and dirty checking, with `hibernate.jdbc.batch_size: 50` | Build | `findAllById`; `saveAll`; `@DynamicUpdate`; `hibernate.order_updates` | Looking up a loaded entity costs no SQL. `findAllById` binds one parameter per deposit, `saveAll` selects per row, and `@DynamicUpdate` splits batches. `order_updates` adds nothing with one entity type. |
| D5 | One `left join fetch` query for the list | Build | Lazy loading per deposit | The statement count stays at one whatever the number of deposits, and a test asserts it. |
| D6 | Seed data in a Flyway migration with fixed dates | Build | A seeding endpoint; dates relative to today | The brief says seeding is not an endpoint. Fixed dates make the README walkthrough reproducible. |
| D7 | Local run through `compose.yaml` and Spring Boot's Docker Compose support | Build | A manually started database | One command starts the database, the schema, the seed data and the app. |

### 3.4 Security (security seat)

The main threat is tampering: the update endpoint compounds every balance on every call and needs no credential. SQL injection is not a realistic threat here, because the only input is a typed date that never reaches a query.

| # | Decision | Status | Alternatives | Reasoning |
|---|---|---|---|---|
| S1 | No authentication | Build nothing; Document a stateless JWT resource server | HTTP Basic or an API key; form login | The brief asks for none and has reviewers trigger the endpoints from Swagger. Form login or a token endpoint would also add endpoints beyond the two. |
| S2 | The update is `POST` only, with no CORS configuration | Build | Rate limiting, bounds on the date (Rejected) | A rate limit or date bound is input handling the brief excludes. Without CORS configuration, cross-origin scripts cannot read responses. A page on another origin can still send the `POST`; authentication (S1) is the documented way to close that. |
| S3 | Typed `LocalDate` binding and fixed JPQL only | Build | Parsing a string by hand | Typed binding is an allow-list by construction. No query is ever built by string concatenation, tests included. |
| S4 | Error bodies stay at Spring Boot's defaults | Build | A custom handler | The defaults omit the stack trace, message and exception. `spring-boot-devtools` switches them on, so it stays out of the build, and no `include-*` property is set. |
| S5 | Database credentials exist only in `compose.yaml`, labelled as throwaway | Build | Credentials in `application.yaml`; a `.env` file | Boot reads the connection from the Compose service, and tests get theirs from Testcontainers. The Compose module is optional, so a deployed jar needs real settings from the environment. |
| S6 | PostgreSQL is published on loopback only | Build | All interfaces, as in the baseline | A known password on `0.0.0.0` is avoidable, and Boot's service connection finds the loopback port. |
| S7 | The mapping can write only two columns | Build | Separate migration and runtime database roles (Document) | `planType` and `openedDate` are `updatable = false` and `WithdrawalEntity` is `@Immutable`. That is three annotations; two roles need two credential sets for a throwaway database. |
| S8 | One log line per run as the audit record, with no balances | Build | A ledger table (Document); per-deposit log lines (Rejected) | The brief fixes two tables, and a ledger is a third. Per-deposit lines would put balances in logs. |
| S9 | One PostgreSQL image tag, shared by `compose.yaml` and the tests | Build | Dependency scanning in the build (Document) | Tests and the local run then use the same engine. A scanner needs an API key and a long first download, which would hurt `mvn test` for a reviewer. |

### 3.5 Logging and monitoring (observability seat)

| # | Decision | Status | Alternatives | Reasoning |
|---|---|---|---|---|
| O1 | Health through Spring Boot Actuator at `/actuator/health`, including the database check | Build | No health endpoint; a hand-written controller | The brief exempts a health endpoint, and both real endpoints are useless without PostgreSQL. Actuator adds the database check with no code. |
| O2 | Actuator exposes health and nothing else, stated explicitly and tested | Build | Rely on the defaults | The brief exempts only documentation and health. The discovery page at `/actuator` is switched off, and a test expects `404` for `/actuator` and `/actuator/metrics`. |
| O3 | No metrics endpoint and no custom meters | Document push export over OTLP | `/actuator/prometheus`; a separate management port (Rejected) | A metrics endpoint is not exempt, and a second port is still a third route to a strict reader. Push export adds no endpoint. |
| O4 | One `INFO` line per update, written by the controller after the use case returns | Build | Logging inside the service; a returned run summary with counts | The service method is transactional and the updates are written at commit, so a "completed" line logged inside it could be false. The line carries `asOfDate`, `dateDefaulted` and `durationMs`. |
| O5 | Loggers live in adapters only | Build | SLF4J in the domain (Rejected) | The domain depends only on the JDK, which the ArchUnit rule already enforces. Logging in the calculator would mean a line per deposit with a balance in it. |
| O6 | Balances, withdrawals and request bodies are never logged, and no SQL statement is logged with its values | Build | A masking layer; a test that scans all log output | The response and view records print the balance in `toString`, so they are never passed to a logger. `show-sql` and bind tracing stay off. The PostgreSQL driver is set to `logServerErrorDetail=false`: without it the driver puts a failed statement's values into the error message, and Hibernate logs that message. `FailedWriteLoggingTest` fails a write and checks the log. The server's own message can still quote the value it rejected, such as an out-of-range date. |
| O7 | Plain text logs by default, with values written as `key=value` in the message | Build; Document the JSON switch | JSON always; a custom Logback file | A reviewer reads the console. Production sets `logging.structured.format.console=ecs`, which needs no dependency. Boot's text pattern drops structured key-value pairs, so they go in the message. |
| O8 | No correlation ID | Document Micrometer Tracing | A request-ID filter (Rejected) | There are no outbound calls and one log line per run. A filter adds a class, a test and a header to validate. |

### 3.6 Scalability (scalability seat)

| # | Decision | Status | Alternatives | Reasoning |
|---|---|---|---|---|
| C1 | Keep the single-transaction update and state its limits | Build | Engineer past the limits now | With the brief's two tables it is the only shape that is both atomic and correct. Section 7 gives the limits. |
| C2 | Chunked or background processing | Document | Build it | Resuming a failed chunked run needs a progress table, which is a third table. A background job needs a status endpoint, which is a third endpoint. |
| C3 | No set-based SQL update | Rejected, also for production | `update … set balance = balance + round(…)` | SQL rounds a decimal value where the calculator rounds the double's exact binary value. For a basic deposit of 18.00, Java adds 0.01 and SQL adds 0.02. |
| C4 | Default connection pool and no timeouts | Build; Document sizing and `lock_timeout` | Tuned values | A timeout needs a number, and without a known volume any number is a guess with an untested failure path. |
| C5 | No pagination on the list | Build; Document keyset paging | Optional page parameters; streaming (Rejected) | The brief asks for all deposits. Streaming holds a pooled connection open while a slow client reads. |
| C6 | No performance or load tests | Build one statement-count assertion only | JMH, load tests, volume tests | The brief gives no target, so timings from one laptop prove nothing. The property that decides how the read scales, one statement, is cheap to pin. |

### 3.7 Quality (quality seat)

| # | Decision | Status | Alternatives | Reasoning |
|---|---|---|---|---|
| Q1 | Plain unit tests for arithmetic; one full Spring context on real PostgreSQL for everything else; no mocks | Build | `@WebMvcTest` and `@DataJpaTest` slices with mocks | All the risky arithmetic is in the calculator and the balance mapper, and neither needs Spring. The rest is wiring, which only the real stack proves. |
| Q2 | Calculator tests assert exact `double` literals taken from the original code | Build | Tolerance asserts; a frozen copy of the original as an oracle | The calculator returns binary noise (basic 1000.10 → 1000.9300000000001), so only exact equality shows identical results. An oracle copy could be read as re-implementing the calculation. |
| Q3 | A manual mutation table shows the tests are load-bearing | Build | Mutation testing with PIT | See the table below. PIT was unproven on the JUnit version in use and would sit in a profile no reviewer runs. |
| Q4 | One shared PostgreSQL container and one Spring context for all integration tests | Build | A container per class; H2 | One start for the whole run. Tests are not transactional, because that would hide commit boundaries and locks; each test resets the two tables with SQL. |
| Q5 | The list response is compared with one strict JSON literal | Build | Field-by-field assertions; a snapshot of the OpenAPI document | One assertion pins the six fields, the order, the explicit `null` and the empty array. A snapshot breaks on every springdoc upgrade. |
| Q6 | The concurrency test holds the row lock itself | Build, with a time limit | Two simultaneous calls | Two calls pass whenever they happen not to overlap, so they cannot detect a missing lock. Holding the lock makes the outcome one literal, 20016.67, and a missing lock fails every time. |
| Q7 | The default date is tested with a clock fixed at 2031-01-14 17:00 UTC in `Asia/Singapore` | Build | Comparing with `LocalDate.now()` in the test | The local date is the 15th and the UTC date is the 14th, so a controller that ignores the clock, or reads it in UTC, fails on any day. |
| Q8 | A walkthrough test asserts the numbers printed in the README | Build | Trusting the README | A code or seed change that would make the README wrong fails a test. The test repeats the README's values, so the two are updated together. |
| Q9 | ArchUnit rules for the layer boundaries | Build | Convention only | The domain uses only itself and the JDK; the application layer uses no adapter, JPA or web type; the web adapter uses neither `TimeDeposit` nor the calculator. |
| Q10 | Records for DTOs, views and rule inputs; constructor injection; no Lombok or MapStruct | Build | Code generation | Six small types and two hand-written mappers do not justify an annotation processor. |
| Q11 | Java 21, with a full test run on JDK 21 and on a later JDK | Build | Staying on Java 17 bytecode, which was the build until after publishing | The first build was Java 17 bytecode and was run on JDK 17, because the brief's prerequisites list JDK 17 for `java/`. After publishing, the owner asked for the roadmap's upgrade, and the OpenRewrite recipe `UpgradeToJava21` moved `java.version` to 21. JDK 17 can no longer build the project. |

**Manual mutation table (Q3).** Each row is a mistake a refactoring could make, and the test row that fails if it happens.

| Mistake | Test row that fails | Wrong result |
|---|---|---|
| Monthly rate computed first (`rate / 12`, then `× balance`) | basic 30.00 → 30.02 | 30.03 |
| `BigDecimal.valueOf(interest)` in place of `new BigDecimal(interest)` | basic 18.00 → 18.01 | 18.02 |
| Half-even rounding | basic 150.00 → 150.13 | 150.12 |
| Date set only when the rounded interest is above zero | basic 1.00 → 1.00 with the date set | Date stays empty |

## 4. Where the seats disagreed

| Conflict | Ruling | Reason |
|---|---|---|
| **Where the run is logged.** Coherence said the service, observability said the controller with a returned summary, security wanted one line and no test. | One line in the controller; the port stays `void`. | A line inside the transactional method precedes the commit. A port signature should not change to feed a log line. |
| **Health detail.** Observability wanted component details shown; security wanted status only. | Status only. | The database still drives the overall status, with one property fewer. |
| **Concurrency test.** Scalability wanted two simultaneous runs; quality wanted the lock-holding test. | The lock-holding test, with a time limit and the two-run test as fallback. | It is the only version that fails when the lock is missing. |
| **Rollback test.** Scalability kept it; quality dropped it. | Dropped. | It needs a contrived fault and only tests Spring's `@Transactional`. |
| **Error-body assertion.** Security wanted the `400` body checked for leaked fields. | Assert the status only. | The tests use MockMvc, which never reaches Boot's error page, so there is no body to inspect. |
| **Seed row 4.** Coherence added a stored date; security wanted no seed changes. | The date is added. | The list then shows both an empty and a filled `lastInterestAppliedDate`, and the balances do not change. |
| **Where production notes live.** Three seats each proposed a README section; quality proposed this document. | Section 6 of this document, once. | The run ledger alone appeared in five proposals. `java/README.md` holds only run instructions. |
| **Continuous integration.** Quality and the guardian wanted a workflow file written now. | Deferred by the chair. | The JDK 17 run it would have provided was done by hand (section 8). Q11 has since moved to Java 21. |

## 5. Proposed and cut

| Proposal | Seat | Why it was cut |
|---|---|---|
| Run summary with processed and credited counts, returned from the use case | Observability | Changes a port signature for a log line. |
| Liveness and readiness group settings | Observability | No deployment manifest uses them; the framework defaults stay. |
| `405` assertion for `GET` on the update path | Security | Tests Spring's routing; the handler count already pins the surface. |
| Update-path statement-count assertion | Scalability | The counter's behaviour was unverified and the brief sets no performance target. |
| Mutation testing with PIT | Quality | Replaced by the manual table in Q3. |
| Spotless and a `quality` build profile | Quality | Format once in the IDE; a gate can fail on a reviewer's machine. |
| Maven Wrapper, Enforcer, `.gitattributes` | Quality | The brief's command is `mvn test`; a wrapper written on Windows is a new way to fail on Linux. |
| ArchUnit rules against `LocalDate.now()` and field injection | Quality | The default-date test already fails on the only call site. |

## 6. Not built: the production path

- **Authentication:** a stateless JWT resource server, with one scope for reading and a separate scope for the update, granted only to the scheduler's identity. TLS ends at the gateway.
- **Run ledger:** an append-only table written in the update's transaction (run ID, as-of date, start, end, counts, caller). It is the audit record, the idempotency key that rejects a duplicate run, and the progress marker that makes chunked processing resumable.
- **Chunked updates:** keyset chunks of deposits, one transaction each, driven by the ledger.
- **Paging:** keyset paging on the list.
- **Database roles:** an owner role for migrations and a runtime role limited to `SELECT`, plus `UPDATE` on the two written columns. Seed data stays out of the production migration path.
- **Configuration:** credentials from the environment or a secret store; Swagger UI and the API document switched off by property.
- **Metrics:** push export over OTLP, with counters for deposits processed and credited per run, and connection-pool usage.
- **Logs:** JSON through `logging.structured.format.console=ecs`, and trace IDs through Micrometer Tracing.
- **Alerts:** a second completed run for the same period; a server error on the update; no run inside the scheduled window; run duration close to the caller's timeout.
- **Timeouts:** `lock_timeout` on the update transaction and `idle_in_transaction_session_timeout` on the database role.
- **Supply chain:** dependency scanning and update pull requests in CI; images pinned by digest.

## 7. Known limits

These are the scalability seat's estimates. Nothing was measured against a database.

| Deposits | Update run | Memory held until commit | List response (five withdrawals each) | Verdict |
|---|---|---|---|---|
| Up to 10,000 | 1 to 2 s | 10 to 20 MB | About 3.5 MB | Fine |
| 100,000 | 10 to 20 s | About 100 MB | About 35 MB | Marginal |
| 1,000,000 | Minutes | About 1 GB | About 350 MB | Not acceptable |

- **First limit reached:** the caller's HTTP timeout, not memory. A timed-out `POST` that is retried adds a second month.
- **Queued runs:** each run holds one connection while it waits for the lock, so ten queued runs on one instance use the whole default pool and reads then wait.
- **Isolation level:** the locking relies on PostgreSQL's default, Read Committed, and must not be raised.
- **The calculator itself** is never the bottleneck: it processed 1,000,000 deposits in about 0.3 s in the seat's measurement.

## 8. Evidence and open checks

**Run against the original calculator**
- The baseline plan's nine figures, by the chair. One was wrong and was corrected.
- Every literal in Q2, Q3 and Q6, the A7 example and all six seed rows, re-run by the brief guardian.

**Reported by one seat and not re-run**
- The planned rule design matched the original bit for bit over 400,000 cases.
- SQL-style rounding differed from Java by a cent for 3,019 to 17,069 of 10,000,000 balances per plan.
- Storing two decimals changed the second run for 1,732 of 9,000,000 cases.

**Run on this machine**
- A throwaway project on Spring Boot 4.2.1 with JDK 21: web, Flyway, PostgreSQL through Testcontainers 2.0.5, Swagger UI, `/v3/api-docs` and ArchUnit; 4 of 4 tests passed.

**Library documentation**
- Context7 has no index for Spring Boot 4.2.1 or springdoc 3.3.0, so the seats read the current documentation and the jars in the local Maven cache.

**Settled during the build**

| Question left open by the design | Result |
|---|---|
| Quoted camelCase JPA mapping with `ddl-auto: validate` | Works |
| Whether springdoc lists Boot's `/error` handler | It does not |
| Two-decimal JSON output for `BigDecimal` | Kept, including `12345678.00` |
| The lock SQL, and the stability of the lock-holding test | Hibernate emits `for no key update`; the test passed 50 repeats |
| The MockMvc test starter and Actuator on 4.2.1 | Both work |
| Actuator's default sub-paths | `/actuator/health/liveness` and `/readiness` respond; `/actuator` and `/actuator/metrics` return `404` |
| `mvn spring-boot:run` with Compose, and the loopback port | Works |
| A full test run on JDK 17 | 67 of 67 passed on Temurin 17 and on JDK 21, before the move to Java 21 |

**Independent review of the build**
- The reviewer agent compared the new calculator with the original bit for bit over 9,306,594 results and found no difference.
- It introduced ten faults one at a time in a scratch copy, including a missing lock, a missing transaction and each mistake in the Q3 table. Tests failed for all ten.
- It sent 20 parallel updates to the running app; no update was lost.
- The README steps were followed in Swagger UI in a real browser, and gave the values in its table.

**Manual test after publishing**
- The main session cloned the published repository and ran it end to end on JDK 17: the README steps in Swagger UI, the database schema, and 34 updates compared with the original calculator, 20 of them in parallel. All matched.
- It found one defect: a failed write logged a balance through the PostgreSQL driver's error message. O6 records the fix. The failing request was repeated against the running application after the fix, and the log held no balance.

**Java 21 upgrade after publishing**
- The OpenRewrite recipe `UpgradeToJava21` made one change: `java.version` 17 became 21 in `pom.xml`. No source file changed.
- 67 of 67 tests pass on JDK 21 and on JDK 24. On JDK 17 the build stops at `release version 21 not supported`.

**Calculator tests on the original code**
- All 35 pass on the original calculator. To repeat this, check out the commit "test: pin the existing calculator results" and run `mvn test` in `java/`: that commit changes no production code.
