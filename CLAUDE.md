# Time deposit kata

Read `README.md` first: it is the brief. The solution lives in `java/` only; leave the other language starters untouched.

The agreed design and its reasons are in `docs/DESIGN.md`; the specification and build order are in `docs/PLAN.md`. Follow both. If either disagrees with `README.md`, the brief wins.

## Commands (run from `java/`)

- All tests: `mvn -B -ntp test`
- One class: `mvn -B -ntp test -Dtest=ClassName`
- Run the app: `mvn spring-boot:run` (it starts its own PostgreSQL). If port 8080 is taken, see `java/README.md`.
- Integration tests use Testcontainers, so Docker Desktop must be running (`docker desktop start`).

## Stack

Java 21 (`java.version` 21, moved from 17 by the OpenRewrite recipe `UpgradeToJava21`), Maven, Spring Boot 4.2.1, springdoc 3.3.0, PostgreSQL 17, Flyway, Testcontainers 2 (version managed by Boot), ArchUnit 1.5.1. The suite passes on JDK 21 and 24; JDK 17 cannot compile it. Run a command before writing it into a document.

Boot 4 and Testcontainers 2 renamed artifacts and packages (`spring-boot-starter-webmvc`, `testcontainers-postgresql`, `org.testcontainers.postgresql.PostgreSQLContainer`). Check Context7 before using library APIs.

## Architecture

Hexagonal. `domain` depends on nothing but the JDK; `application` holds use cases and ports; `adapter.in.web` and `adapter.out.persistence` depend inwards. Enforce this with ArchUnit. Keep web DTOs, domain objects and JPA entities separate.

## Rules that are easy to break

- `TimeDepositCalculator.updateBalance(List<TimeDeposit>, LocalDate)` must give identical results. Pin it with literal expected values, passing on the original code, before refactoring anything behind it.
- Preserve the arithmetic exactly: `balance * rate / 12` in `double`, in that order, then `new BigDecimal(interest)` (not `BigDecimal.valueOf`) with scale 2 `HALF_UP`.
- `lastInterestAppliedDate` is set when the unrounded interest is > 0, even if it rounds to 0.00. It is never read, so repeated runs add interest again.
- Exactly two API endpoints. Seed data goes through a migration, not an endpoint.
- Table and column names are camelCase in the brief (`timeDeposits`, `planType`). Spring's default naming strategy and unquoted PostgreSQL identifiers both change them.
- "Today" comes from an injected `Clock`.
- Assumptions go only in `ASSUMPTIONS.md`; agent setup, models and cost go in `AI_USAGE.md`. In every other file, state decisions and facts, never "we assume".
- Never log a balance, and never pass an entity, view or response record to a logger. Loggers live in adapters only.
- Actuator exposes `health` only. Any other Actuator endpoint counts as a third endpoint.

## Workflow

Slices 1 to 9 of `docs/PLAN.md` are built. For further changes: `kata-developer` implements, `kata-tester` extends the tests, and `kata-reviewer` checks the result. Do not edit `TimeDepositCalculatorTest`. Update `docs/DIAGRAMS.md` when a flow changes. Use `kata-architect` when a design question is open. Run `/acceptance-check` before submitting.

One logical change per commit, each one building and passing tests. Never push or create the GitHub repository without the user's approval.
