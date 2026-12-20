# Roadmap: next features and enhancements

Nothing on this page is built, except the move from Java 17 to 21 in U1. It lists what would come next, in the order it would be done, and why.

The items come from two sources: the design committee's production path ([`DESIGN.md`](DESIGN.md), section 6), and a review after publishing by six reviewer agents (Java maintainer, database, API consumer, platform, banking product, and a grader reading the submission) followed by a manual test of the running application.

Sizes: **S** is under a day, **M** is a few days, **L** is a week or more. Each phase can ship alone.

## Phase 1: hardening, no change for callers

| # | Item | Why | Size |
|---|---|---|---|
| H1 | CI workflow on every push: checkout, JDK 21, `mvn -B -ntp test` in `java/` | The build has only run on one machine | S |
| H2 | `lock_timeout` and `idle_in_transaction_session_timeout` on the connection pool, and a lock timeout for Flyway | One stuck session holding a row lock makes every later update wait without limit | S |
| H3 | Narrow `TimeDepositJpaRepository` to the three methods in use | `save`, `delete` and a lazy `findAll` are inherited today and must never be called | S |
| H4 | Validate `FlatRateInterestRule`: plan name present, rate not negative, lower bound below upper bound | Swapped bounds compile today, and the plan then silently never earns | S |
| H5 | Test that the persistence adapter fails outside a transaction, and define what `saveBalances` does for a deposit that was not locked first | Both guards hold by convention only | S |
| H6 | A "started" log line before the update runs | A run waiting on a lock is invisible until it ends | S |
| H7 | Move the seed data to its own migration location, switched off by one property in production | Sample deposits must not reach a real database | S |
| H8 | One configured business time zone | "Today" follows the server's zone | S |
| H9 | Check constraints: withdrawal amount above zero; balance not negative once the product owner confirms | The database accepts both today | S |

## Phase 2: upgrades by recipe

Use [OpenRewrite](https://docs.openrewrite.org/) recipes for Java version and dependency upgrades. A recipe changes the build file and the source code together, so an upgrade that renames a package or removes an API is applied as one reviewable patch. A version-bump tool changes the version number only.

| # | Item | Why | Size |
|---|---|---|---|
| U1 | Java version upgrades with `org.openrewrite.java.migrate.UpgradeToJava21`, and its successor for the next long-term release. The move from 17 to 21 is done; the next one is not | Moves `java.version` and rewrites code that uses removed or replaced APIs | S |
| U2 | Spring Boot and other dependency upgrades with `org.openrewrite.maven.UpgradeParentVersion`, `org.openrewrite.maven.UpgradeDependencyVersion` and the Spring Boot migration recipes in `rewrite-spring` | Boot 4 and Testcontainers 2 both renamed artifacts and packages; the next major versions will too | S |
| U3 | Run the recipes as a dry run on a schedule in CI, and open a pull request when the patch is not empty | Upgrades arrive as small patches instead of one large migration | M |
| U4 | Dependabot or Renovate for plain version bumps and security alerts | Covers libraries that have no recipe | S |

Both commands below were run against this project while it was on Java 17. They are dry runs: they write a patch to `target/rewrite/rewrite.patch` and change nothing. Replace `dryRun` with `run` to apply.

```
mvn -U org.openrewrite.maven:rewrite-maven-plugin:dryRun -Drewrite.recipeArtifactCoordinates=org.openrewrite.recipe:rewrite-migrate-java:RELEASE -Drewrite.activeRecipes=org.openrewrite.java.migrate.UpgradeToJava21
```

Result: one change, `<java.version>17</java.version>` becomes `21` in `pom.xml`. No source file needs rewriting.

```
mvn org.openrewrite.maven:rewrite-maven-plugin:dryRun -Drewrite.activeRecipes=org.openrewrite.maven.UpgradeParentVersion "-Drewrite.options=groupId=org.springframework.boot,artifactId=spring-boot-starter-parent,newVersion=4.x"
```

Result: no changes; 4.2.1 is the newest 4.x.

- **Versions used:** `rewrite-maven-plugin` 6.46.1 and `rewrite-migrate-java` 3.42.1, resolved from Maven Central.
- **The safety net:** the 35 literal calculator cases and the ArchUnit rules. An upgrade that changes a result or a layer boundary fails the build.
- **Applied:** the Java 21 recipe was then run with `run` in place of `dryRun`. The suite passes on JDK 21 and JDK 24. JDK 17 can no longer build the project: it stops at `release version 21 not supported`.

## Phase 3: a contract another team can use

| # | Item | Why | Size |
|---|---|---|---|
| C1 | Title, version and description on the OpenAPI document | It shows "OpenAPI definition" and "v0" today | S |
| C2 | Descriptions and examples on every response field, and all fields marked required | No field is marked required, so generated clients treat every field as optional | S |
| C3 | RFC 9457 error bodies through `spring.mvc.problemdetails.enabled`, documented as the `400` schema | Error bodies are Spring's defaults and are not in the contract | S |
| C4 | Retry guidance in the operation description | An error response means nothing changed; a timeout means unknown. The contract says neither | S |
| C5 | Reject a date the database cannot store with `400` | It returns `500` today | S |
| C6 | Response compression, and `Cache-Control: no-store` on the list | The list is large, repetitive JSON, and balances can be cached | S |
| C7 | Return the applied date from the update | A misspelt parameter runs with today's date and the caller cannot tell. This changes the contract | M |

## Phase 4: runs that can be trusted with money

This is the largest gap. It needs the product owner, because the brief names two tables and these items add more.

| # | Item | Why | Size |
|---|---|---|---|
| M1 | Run ledger: one row per run with date, caller, counts and outcome | Makes a repeated run for the same period detectable and refusable | M |
| M2 | Interest postings: one row per deposit per run, with amount and rate | Answers "what did this deposit earn, and when?" | M |
| M3 | Reversal of a run, built on M2 | A wrong run can only be undone from a backup today | M |
| M4 | Authentication for the update (a bearer token with its own scope) | Anyone who can reach the service can run it, including a page on another origin | M |
| M5 | Date rules: reject a date after today, or before the latest date already applied | The plan windows hold only for an honest date | S |
| M6 | A scheduler that owns the monthly run, passes the date explicitly and alerts on a missed run | Nothing defines the cadence today | M |
| M7 | Report deposits whose plan type has no rule | A misspelt plan earns nothing and nobody is told | S |
| M8 | Backup and point-in-time recovery procedure, with the ledger as the record of which runs to replay | After a restore, the data cannot show whether the month's run is included | S |

## Phase 5: shipping and running it

| # | Item | Why | Size |
|---|---|---|---|
| O1 | Document the packaged jar: the three `SPRING_DATASOURCE_*` settings | `java -jar` fails without them; only `mvn spring-boot:run` is documented | S |
| O2 | Container image through `mvn spring-boot:build-image` | No image exists | S |
| O3 | Probe guidance: liveness and readiness on their own sub-paths | `/actuator/health` as a liveness probe restarts every instance during a database outage | S |
| O4 | Migration rules: expand, deploy, contract; concurrent index builds outside a transaction | A rename of a column breaks old instances during a rolling deploy | S |
| O5 | Metrics and tracing for run duration, deposits changed and lock wait | One log line per run is the only signal | M |
| O6 | A healthcheck in `compose.yaml` | The first start can race the database's own start | S |

## Phase 6: product growth

| # | Item | Why | Size |
|---|---|---|---|
| P1 | Wider `InterestInput`: withdrawals, last interest date, balance tiers | A rule can see only the balance and two dates today | M |
| P2 | Rates by effective date, held in data | A rate change is a deployment today, and it reprices existing deposits | M |
| P3 | Maturity, term and account status | A closed deposit keeps earning; a student deposit has no defined end | L |
| P4 | Withdrawals that reduce the balance, with an early-withdrawal penalty | Withdrawals are display-only | L |
| P5 | Customer, currency and tax, or a statement of which other system owns them | The model has none | L |
| P6 | Identity-generated ids, starting above the seed range | Needed by the first endpoint that creates a deposit | S |

## Phase 7: volume

Only when a volume figure exists.

| # | Item | Why | Size |
|---|---|---|---|
| V1 | Keyset paging on the list, keeping the array body and adding a `Link` header | The list is one response | M |
| V2 | An advisory lock for the run in place of locking every row, if nothing else writes `balance` | A row lock rewrites every row, including those that earn nothing | M |
| V3 | Chunked updates recorded in the ledger | One long transaction holds back cleanup and one connection | L |
| V4 | Lower fill factor on `timeDeposits`, and monitoring of dead rows | Every run writes a new version of each earning row | S |
| V5 | Index on `("timeDepositId", "id")`, measured with `EXPLAIN` first | It matches the list's sort order | S |

## Questions for the product owner

In order of how much depends on the answer:

1. Is the update "apply the calculator once" or "post interest for a period, once"? (M1, M5)
2. Do the two tables in the brief forbid a third? (M1, M2)
3. Is the run monthly, on which day, and what happens to a missed month? (M6)
4. May a time deposit be partly withdrawn, and with what penalty? (P4)
5. Can a balance be negative? (H9)
6. Who owns the list of valid plan types? (M7)
7. What happens to a student deposit at 366 days, and when does any deposit end? (P3)
8. Which time zone is the business date in? (H8)
9. Are rates locked when a deposit is opened? (P2)
