# Build plan: time deposit service

This is the implementer's specification and build order. The reasons behind each choice are in [`DESIGN.md`](DESIGN.md). Gaps in the brief are recorded only in [`../ASSUMPTIONS.md`](../ASSUMPTIONS.md).

The first version came from the `kata-architect` agent. It was then revised with the design committee's rulings. All slices are built. Each of slices 1 to 9 is one commit.

Apart from the status line above, this document is the specification as it stood before the build, kept for the record. A few details landed in a different commit than the slice list says; where the two differ, the commit history is right.

## 1. Package layout

```
org.ikigaidigital
  TimeDepositApplication            Spring Boot main class
  TimeDeposit                       domain, unchanged
  TimeDepositCalculator             domain, same public method
  domain.interest
    InterestRule, InterestInput, FlatRateInterestRule, StandardInterestRules
  application
    TimeDepositService              implements both input ports
    port.in   GetTimeDepositsUseCase, UpdateBalancesUseCase
    port.out  TimeDepositRepository
    model     TimeDepositView, WithdrawalView
  adapter.in.web
    TimeDepositController, TimeDepositResponse, WithdrawalResponse
  adapter.out.persistence
    TimeDepositEntity, WithdrawalEntity, TimeDepositJpaRepository,
    TimeDepositPersistenceAdapter, BalanceMapper
  config
    ApplicationConfig               Clock and TimeDepositCalculator beans
```

**Dependencies**
- `adapter.in.web` → `application.port.in` and `application.model`.
- `TimeDepositService` → `application.port.out`, `application.model` and the domain.
- `adapter.out.persistence` → `application.port.out`, `application.model` and `TimeDeposit`.
- Adapters never depend on each other. The web adapter uses neither `TimeDeposit` nor `TimeDepositCalculator`.
- The root package holds only the two original classes and the main class.

**Ports**
- `GetTimeDepositsUseCase`: `List<TimeDepositView> getAll()`
- `UpdateBalancesUseCase`: `void updateBalances(LocalDate asOfDate)`
- `TimeDepositRepository`:
  - `List<TimeDepositView> findAllWithWithdrawals()`
  - `List<TimeDeposit> findAllForUpdate()`
  - `void saveBalances(List<TimeDeposit>)`
- `findAllForUpdate` and `saveBalances` must run in the caller's transaction (`Propagation.MANDATORY`); say so in the port's Javadoc.

**Layer rules**
- `application` may use only `@Service` and `@Transactional` from Spring.
- Loggers live in adapters only.
- ArchUnit uses the core `archunit` artifact in plain `@Test` methods.

## 2. API contract

### `GET /time-deposits`
Returns `200` with an array ordered by `id`, or `[]`.

```json
{
  "id": 1, "planType": "basic", "balance": 10000.00,
  "openedDate": "2026-06-01", "lastInterestAppliedDate": null,
  "withdrawals": [{"id": 1, "amount": 500.00, "date": "2026-07-10"}]
}
```

- `lastInterestAppliedDate` is always present and nullable; `withdrawals` is never null.
- Money is a JSON number backed by `BigDecimal`, with two decimals.

### `POST /time-deposits/update-balances?date=2026-12-19`

| Item | Contract |
|---|---|
| `date` | Optional query parameter, `string`, `format: date`; defaults to today |
| `204` | All deposits processed, no body |
| `400` | Malformed date; Spring's default handling, no promised body |

- Declare the parameter as `@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate date`.
- The controller resolves the default with `LocalDate.now(clock)`.
- The operation description says that each call adds another month of interest.
- After the use case returns, the controller logs one `INFO` line:
  `Balance update completed: asOfDate=2026-12-19 dateDefaulted=true durationMs=41`

### Health and documentation
- `/actuator/health` is the only Actuator endpoint: `management.endpoints.web.exposure.include=health` and `management.endpoints.web.discovery.enabled=false`.
- Swagger UI is at `/swagger-ui.html` and the document at `/v3/api-docs`.

## 3. Schema and mapping

`V1__create_time_deposit_tables.sql`:

```sql
create table "timeDeposits" (
  "id" integer primary key,
  "planType" varchar(50) not null,
  "openedDate" date not null,
  "lastInterestAppliedDate" date,
  "balance" numeric(15,2) not null
);
create table "withdrawals" (
  "id" integer primary key,
  "timeDepositId" integer not null references "timeDeposits" ("id"),
  "amount" numeric(15,2) not null,
  "date" date not null
);
create index "withdrawals_timeDepositId_idx" on "withdrawals" ("timeDepositId");
```

**JPA mapping**
- Set `spring.jpa.hibernate.naming.physical-strategy` to `org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl`.
- Quote every name, for example `@Table(name = "\"timeDeposits\"")` and `@Column(name = "\"planType\"")`.
- Set `ddl-auto: validate`, `open-in-view: false` and `hibernate.jdbc.batch_size: 50`.
- Mark `planType` and `openedDate` `@Column(updatable = false)`, and `WithdrawalEntity` `@Immutable`.
- Do not use `@DynamicUpdate`. Leave the isolation level at its default.
- The withdrawals association is `LAZY`.

**Balance mapping (`BalanceMapper`)**
- Database to domain: `entity.getBalance().doubleValue()`.
- Domain to database: `BigDecimal.valueOf(balance).setScale(2, RoundingMode.HALF_UP)`.
- Add a comment that this `valueOf` is deliberate and is not the calculator's rounding.

**Loading for update**
- Use the five-argument `TimeDeposit` constructor so the stored `lastInterestAppliedDate` is carried.
- `saveBalances` looks up each loaded entity with `findById`, sets the two fields and relies on dirty checking. Never use `findAllById` or `saveAll`.

**Queries**
- List: `select d from TimeDepositEntity d left join fetch d.withdrawals w order by d.id, w.id`, in a read-only transaction.
- Update: `@Lock(PESSIMISTIC_WRITE)` on all deposits ordered by `id`, without withdrawals.

## 4. Interest rules

```java
interface InterestRule {
    String planType();
    double monthlyInterest(InterestInput input);
}
record InterestInput(double balance, LocalDate openedDate, LocalDate asOfDate) {
    long ageInDays();
}
```

`FlatRateInterestRule(planType, annualRate, earnsAfterDays, earnsBeforeDays)` returns `balance * annualRate / 12` inside its window and `0` outside it. Both bounds are exclusive.

| Plan | Rate | After | Before |
|---|---|---|---|
| `basic` | 0.01 | 30 | No upper bound |
| `student` | 0.03 | 30 | 366 |
| `premium` | 0.05 | 45 | No upper bound |

**Calculator**
- `new TimeDepositCalculator()` still works and uses `StandardInterestRules.all()`. A second constructor accepts `List<InterestRule>`.
- Index the rules by plan type with `Collectors.toMap`, which rejects duplicates. A missing rule means zero interest.
- Keep one pass per deposit, in list order: compute, round with `new BigDecimal(interest).setScale(2, HALF_UP)`, `setBalance`, then set the date when the unrounded interest is `> 0`.
- Compute `balance * annualRate / 12` in that order. Never store a monthly rate.
- Use a named constant or factory method for "no upper bound".

**Adding a rule:** for a flat-rate plan, add one entry to `StandardInterestRules`. For a new formula, add an `InterestRule` class and one entry.

## 5. Tests

- **Levels:** plain unit tests for the calculator, the rules and `BalanceMapper`. Everything else runs on the full stack with real PostgreSQL. No mocks.
- **Integration setup:** one composed `@IntegrationTest` annotation (`@SpringBootTest`, `@AutoConfigureMockMvc`, the container configuration, `@Tag("integration")`). The container is a Spring bean with `@ServiceConnection`, so all tests share one container and one context.
- **Data isolation:** tests are not `@Transactional`. Each starts with `@Sql` that truncates both tables and inserts its own rows.
- **Banned in tests:** `@MockitoBean`, `@TestPropertySource` and `@DirtiesContext` per class (they fork the context), and any expected value computed in test code.
- **Clock:** a `@Primary` `Clock.fixed(2031-01-14T17:00Z, Asia/Singapore)` in the shared test configuration; its local date is 2031-01-15.
- **Hibernate statistics:** `hibernate.generate_statistics` is a test-only property.
- **Image:** one PostgreSQL image tag constant, the same string as in `compose.yaml`.

## 6. Ordered slices

Each slice builds and passes the full suite.

1. **Pin the calculator.**
   - Replace `junit-jupiter-engine` with `junit-jupiter` 5.9.0. Leave production code alone.
   - Assert exact `double` literals in a `@CsvSource` table. This class is not edited after this slice.
   - Cover ages 30, 31, 45, 46, 365 and 366 for each plan, unknown plans, zero and negative balances, future opening dates, mixed lists and two consecutive runs.
   - Include these rows, all checked against the original code:
     - basic 1234567.00 → 1235595.81
     - basic 18.00 → 18.01 and premium 18.00 → 18.07
     - basic 30.00 → 30.02, student 10.00 → 10.02, premium 42.00 → 42.18
     - basic 150.00 → 150.13, and basic −150.00 → −150.13 with no date
     - basic 1.00 → 1.00 with the date set
     - basic 1000.10 → 1000.9300000000001
     - `BASIC` earns nothing; a stored date is kept when no interest is earned
   - Do not pin the behaviour of a null `planType`.

2. **Extract interest rules.**
   - Add `domain.interest` and delegate from the calculator.
   - Slice 1 tests pass unedited.
   - Add three tests: a custom rule through the public constructor, duplicate plan types rejected, unknown plan earns zero. Do not repeat the boundary grid.

3. **Add the Spring Boot base.**
   - Use the Boot 4.2.1 parent with `java.version` 17 and the main class. Remove the old JUnit, AssertJ and plugin pins.
   - Add no JPA or Flyway yet, so the context starts without a database.
   - Test context startup. Add the ArchUnit rules for the domain and the root package.

4. **Add schema and reads.**
   - Add JPA, Flyway, PostgreSQL, Testcontainers, `V1`, the entities, the view records, `BalanceMapper`, the output port with its read method, and the read adapter.
   - Add the shared integration test setup.
   - Test exact names, types, nullability and the one index through `information_schema`.
   - Test deposits with zero, one and several withdrawals, and assert one SQL statement.
   - Unit-test the mapper with literals: 1000.9300000000001 → 1000.93 and 20167.010000000002 → 20167.01.

5. **Add `GET /time-deposits`.**
   - Add the input port, service, controller, DTOs, springdoc and the MockMvc test starter.
   - Compare the whole body with one strict JSON literal, and check in the raw text that money keeps two decimals.
   - Test that `/v3/api-docs` lists the operation, and add the remaining ArchUnit rules.

6. **Add balance persistence.**
   - Add the calculator bean, the locked load, `saveBalances` and `updateBalances`.
   - Test literal persisted values, untouched withdrawals, and that a deposit earning nothing keeps its stored date.
   - Concurrency test: the test locks a basic deposit of 10000.00 on its own connection, starts `updateBalances` on another thread, waits until `pg_stat_activity` shows it blocked, sets the balance to 20000.00, commits and joins. Expect 20016.67. Give it a JUnit `@Timeout`, and close the lock connection in `finally`.
   - If that test is not stable, fall back to two simultaneous runs asserting two months of interest.

7. **Add `POST /time-deposits/update-balances`.**
   - Add the `Clock` bean and the log line.
   - Test an explicit ISO date, the default date (stored as 2031-01-15), and that an explicit date wins over the clock.
   - Test a malformed date returns `400`.
   - Test two API runs with their own literal: premium 3.59 → 3.60 → 3.62.
   - Test that `/v3/api-docs` has exactly two operations, and that exactly two handler methods exist under `org.ikigaidigital`.

8. **Add the health endpoint.**
   - Add `spring-boot-starter-actuator`, the two `management.*` properties and `spring.application.name=time-deposit-service`.
   - One test: `/actuator/health` returns `200`; `/actuator` and `/actuator/metrics` return `404`.

9. **Add seed data and local run.**
   - Add `V2__seed_time_deposits.sql` as plain inserts with explicit IDs, `compose.yaml`, the optional `spring-boot-docker-compose` module and `java/README.md`.
   - Keep database credentials only in `compose.yaml`, labelled as throwaway. Never add `spring-boot-devtools`.
   - Publish PostgreSQL on loopback with a random host port. If Boot's service connection does not resolve it, use `ports: ["5432"]`.
   - Walkthrough test: re-run the real `V2` file, `POST ?date=2026-12-19`, then `GET` equals the table in the README.
   - Run every README command before writing it down.

10. **Finish the documents.**
    - Complete `ASSUMPTIONS.md` and `AI_USAGE.md`, and update the evidence section of `docs/DESIGN.md`.
    - Run the full suite once on JDK 17.
    - Run `/acceptance-check`.

### Seed data

Expected balances are for one run with `date=2026-12-19`, checked against the original calculator.

| ID | Plan | Opened | Last interest | Balance | After | Shows |
|---|---|---|---|---|---|---|
| 1 | basic | 2026-06-01 | — | 10000.00 | 10008.33 | Two withdrawals |
| 2 | student | 2026-10-01 | — | 5000.00 | 5012.50 | One withdrawal |
| 3 | premium | 2026-09-01 | — | 20000.00 | 20083.33 | No withdrawals |
| 4 | student | 2025-01-15 | 2026-01-15 | 3000.00 | 3000.00 | Past the student window; keeps its date |
| 5 | premium | 2026-11-14 | — | 8000.00 | 8000.00 | Age 35 days |
| 6 | gold | 2026-06-01 | — | 1000.00 | 1000.00 | Unknown plan |

- **Withdrawals:** `(1, deposit 1, 500.00, 2026-07-10)`, `(2, deposit 1, 250.50, 2026-09-05)` and `(3, deposit 2, 100.00, 2026-11-20)`.
- **With the default date:** deposit 2 earns through 2027-10-01, and deposit 5 starts earning once it is over 45 days old.

### How a reviewer runs it

1. Start Docker.
2. From `java/`, run `mvn spring-boot:run`. Boot starts PostgreSQL, and Flyway creates and seeds the tables.
3. Open `http://localhost:8080/swagger-ui.html` and use **Try it out**.
4. Check `http://localhost:8080/actuator/health`.
5. To reset the data, stop the app and run `docker compose down -v`.
