# Solution overview

Start here. This page says what was built, why, what to watch out for, and where the detail is.

## Run it

From `java/`, with Maven, JDK 21 or later and Docker running (JDK 17 cannot build it):

```
mvn test
mvn spring-boot:run
```

Then open http://localhost:8080/swagger-ui.html. The steps and the expected values are in [`java/README.md`](java/README.md).

## What was built

| The brief asks for | What exists | Where |
|---|---|---|
| Two endpoints | `GET /time-deposits` and `POST /time-deposits/update-balances?date=` | `adapter/in/web/TimeDepositController.java` |
| An optional date that defaults to today | An ISO `date` query parameter; today comes from an injected `Clock` | Same file, `config/ApplicationConfig.java` |
| Persistence | PostgreSQL, with tables `timeDeposits` and `withdrawals` named as in the brief | `db/migration/V1__create_time_deposit_tables.sql` |
| Seed data that is not an endpoint | A database migration with six deposits and three withdrawals | `db/migration/V2__seed_time_deposits.sql` |
| The calculator unchanged | Same signature and same results; the plan rules moved behind an interface | `TimeDepositCalculator.java`, `domain/interest/` |
| Tests with literal values | 35 calculator cases, 67 tests in all | `java/src/test` |
| OpenAPI, hexagonal architecture, Testcontainers | All three | `docs/DESIGN.md`, section 2 |

## Why it is built this way

- **Tests before refactoring.** The 35 calculator cases were written against the original code and passed there before anything behind the calculator moved. They are the second commit of the solution, ahead of any change to the calculator.
- **One interest rule per plan.** `InterestRule` is the extension point the brief asks for. A new flat-rate plan is one line in `StandardInterestRules`; a different kind of rule is a new class. The calculator keeps the rounding and the date stamp, because they apply to every plan.
- **Hexagonal layers, enforced.** The domain depends only on the JDK. The application layer holds the two use cases and the repository port. Five ArchUnit rules fail the build when a layer reaches the wrong way.
- **One transaction and a row lock for the update.** A month of interest is applied to every deposit or to none, and two updates at the same time run one after the other, so no update is lost.
- **Two decimals in the database.** The calculator works in `double`; the column is `numeric(15,2)`. The stored value is the balance of record.
- **Health is the only Actuator endpoint.** Anything else would be a third endpoint.
- **Balances are kept out of the log.** That includes the log of a failed write, which needed a driver setting and its own test.

Each decision, the options weighed and the reason are in [`docs/DESIGN.md`](docs/DESIGN.md), section 3.

## Concerns a reader should know

These are behaviours of the solution as it stands. Most follow from the brief's limits: handling invalid input is not required, there are exactly two endpoints, and there are two tables.

| Concern | What happens today |
|---|---|
| Repeated or retried update | Every call adds another month, also for the same date. Nothing detects a duplicate. |
| The date decides who earns | Any well-formed date is accepted. An old date can make an expired student deposit earn again; a future date pays a deposit still in its waiting period. |
| Misspelt parameter | `?asOfDate=...` is ignored, so the update runs with today's date and returns `204`. |
| A date the database cannot store | A year beyond PostgreSQL's range, for example 9999999, returns `500`. Nothing is changed. |
| No authentication | Anyone who can reach the service can run the update. |
| No record of a run | The balance is overwritten. What each deposit earned is not stored, so a wrong run can only be undone from a backup. |
| Volume | The list is one response and the update is one transaction. That suits about 10,000 deposits; the figure is an estimate, not a measurement. |
| JDK version | The solution needs JDK 21 or later. The brief's prerequisites list JDK 17 for `java/`, and JDK 17 stops at `release version 21 not supported`. |
| "Today" | It is the server's time zone. A server in UTC and a bank in another zone disagree for part of each day. |

The points the brief leaves open, and how each one is filled, are in [`ASSUMPTIONS.md`](ASSUMPTIONS.md) and only there.

## How it was checked

- **The calculator:** the 35 literal cases pass on the original code and on the refactored code.
- **The build:** 67 tests pass on JDK 21 and JDK 24, against a real PostgreSQL in Testcontainers.
- **By hand, from a fresh clone:** the README steps in Swagger UI, the database schema against the brief, and 34 updates compared with the original calculator, 20 of them in parallel. All matched. This run found one defect, a balance in the log of a failed write, which is fixed.

The evidence is listed in [`docs/DESIGN.md`](docs/DESIGN.md), section 8.

## What comes next

In order of value. None of it is built, except the Java 21 move in item 2:

1. A CI workflow, so the build runs on a clean machine on every push.
2. Further Java and dependency upgrades by OpenRewrite recipe, run as a dry run in CI. The move from Java 17 to 21 was applied by recipe on one machine; no CI exists yet.
3. A run ledger and a posting per deposit, which make a duplicate run refusable and a wrong run reversible. This adds tables, so it needs the product owner.
4. Authentication for the update, and rules for which dates are allowed.
5. A wider input for interest rules (withdrawals, tiers, the last interest date), for the future complexity the brief mentions.
6. Paging for the list and chunked updates, once a volume figure exists.

The full list, with a reason and a size for each item, is in [`docs/ROADMAP.md`](docs/ROADMAP.md).

## The documents

| File | What it holds |
|---|---|
| [`java/README.md`](java/README.md) | How to run it and trigger the endpoints from Swagger UI |
| [`ASSUMPTIONS.md`](ASSUMPTIONS.md) | What the brief leaves open and how it was filled |
| [`AI_USAGE.md`](AI_USAGE.md) | The agent setup, the models and the cost |
| [`docs/DESIGN.md`](docs/DESIGN.md) | Every decision with its reason, the limits and the evidence |
| [`docs/DIAGRAMS.md`](docs/DIAGRAMS.md) | Use cases, components and the two request flows |
| [`docs/ROADMAP.md`](docs/ROADMAP.md) | Next features and enhancements, in order, with reasons |
| [`docs/PLAN.md`](docs/PLAN.md) | The specification the build followed, kept for the record |
