# Time deposit service

Run all commands from this folder (`java/`).

**You need:** Maven, JDK 21 or later, and a running Docker with the Compose plugin (Docker Desktop includes it). The tests pass on JDK 21 and 24. JDK 17 cannot build this project.

## Run it

```
mvn spring-boot:run
```

This starts PostgreSQL in Docker, creates the tables, loads six sample deposits and serves the API on port 8080.

If port 8080 is taken, choose another one and use it in the addresses below:

```
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8090"
```

| What | Address |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI document | http://localhost:8080/v3/api-docs |
| Health | http://localhost:8080/actuator/health |

## Trigger the endpoints from Swagger UI

Open the Swagger UI address and expand **time-deposit-controller**.

1. **List the deposits.** Open `GET /time-deposits`, select **Try it out**, then **Execute**. The response is `200` with six deposits.
2. **Update the balances.** Open `POST /time-deposits/update-balances`, select **Try it out**, enter `2026-12-19` in `date`, then **Execute**. The response is `204` with no body. Leave `date` empty to use today.
3. **List the deposits again.** After one update of the sample data with `2026-12-19`, the balances are:

| ID | Plan | Opened | Balance before | Balance after | `lastInterestAppliedDate` after | Why |
|---|---|---|---|---|---|---|
| 1 | basic | 2026-06-01 | 10000.00 | 10008.33 | 2026-12-19 | 1% a year |
| 2 | student | 2026-10-01 | 5000.00 | 5012.50 | 2026-12-19 | 3% a year |
| 3 | premium | 2026-09-01 | 20000.00 | 20083.33 | 2026-12-19 | 5% a year |
| 4 | student | 2025-01-15 | 3000.00 | 3000.00 | 2026-01-15 | Student interest stops at 366 days |
| 5 | premium | 2026-11-14 | 8000.00 | 8000.00 | `null` | 35 days old; premium starts after 45 |
| 6 | gold | 2026-06-01 | 1000.00 | 1000.00 | `null` | No interest rule for this plan |

Swagger UI drops trailing zeros, so it shows `5012.5`; the raw response has `5012.50`.

Every update adds another month of interest, even for the same date. To get this table again, reset the data first.

## Reset the data

Stop the application, then remove the database:

```
docker compose down -v
```

The next start creates and fills it again.

## Run the tests

```
mvn test
```

Docker must be running: the integration tests start their own PostgreSQL container and do not touch the one above.
