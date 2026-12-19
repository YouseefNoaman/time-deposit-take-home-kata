# Diagrams: use cases and flows

These diagrams show how the service behaves. The reasons behind each choice are in [`DESIGN.md`](DESIGN.md).

## 1. Use cases

The service has two use cases, one per endpoint. Health and API documentation support them and are not part of the two-endpoint count.

```mermaid
flowchart LR
  client["API client"]
  operator["Operator"]

  subgraph service["Time deposit service"]
    direction TB
    uc1(["View all time deposits"])
    uc2(["Update all balances"])
    uc2a(["Calculate monthly interest"])
    uc2b(["Use today when no date is given"])
    s1(["Read the API documentation"])
    s2(["Check service health"])
  end

  client --> uc1
  client --> uc2
  client --> s1
  operator --> s2
  uc2 -. "always includes" .-> uc2a
  uc2b -. "extends" .-> uc2
```

| Use case | Triggered by | Result |
|---|---|---|
| View all time deposits | `GET /time-deposits` | Every deposit with its withdrawals, ordered by `id` |
| Update all balances | `POST /time-deposits/update-balances` | One month of interest added to every deposit that qualifies |

## 2. Components

Arrows show the direction of dependencies. Both adapters point inwards, and the domain depends on nothing but the JDK.

```mermaid
flowchart LR
  subgraph webin["adapter.in.web"]
    controller["TimeDepositController"]
  end
  subgraph app["application"]
    getport["GetTimeDepositsUseCase"]
    updport["UpdateBalancesUseCase"]
    svc["TimeDepositService"]
    repoport["TimeDepositRepository"]
  end
  subgraph dom["domain"]
    calc["TimeDepositCalculator"]
    deposit["TimeDeposit"]
    rule["InterestRule"]
    flat["FlatRateInterestRule"]
  end
  subgraph persist["adapter.out.persistence"]
    adapter["TimeDepositPersistenceAdapter"]
  end
  database[("PostgreSQL")]

  controller --> getport
  controller --> updport
  svc -. "implements" .-> getport
  svc -. "implements" .-> updport
  svc --> calc
  svc --> repoport
  adapter -. "implements" .-> repoport
  adapter --> deposit
  adapter --> database
  calc --> deposit
  calc --> rule
  flat -. "implements" .-> rule
```

## 3. Flow: view all time deposits

```mermaid
sequenceDiagram
  autonumber
  actor Client
  participant C as Controller
  participant S as Service
  participant A as Persistence adapter
  participant DB as PostgreSQL

  Client->>C: GET /time-deposits
  C->>S: getAll()
  rect rgba(128, 128, 128, 0.15)
    Note over S,DB: Read-only transaction
    S->>A: findAllWithWithdrawals()
    A->>DB: One select, deposits left join withdrawals
    DB-->>A: Rows ordered by deposit and withdrawal ID
    A-->>S: List of TimeDepositView
  end
  S-->>C: List of TimeDepositView
  C-->>Client: 200 with a JSON array
```

## 4. Flow: update all balances

```mermaid
sequenceDiagram
  autonumber
  actor Client
  participant C as Controller
  participant S as Service
  participant A as Persistence adapter
  participant K as Calculator
  participant DB as PostgreSQL

  Client->>C: POST /time-deposits/update-balances
  alt date is malformed
    C-->>Client: 400, nothing changes
  else date is valid or absent
    Note over C: Without a date, use today
    C->>S: updateBalances(asOfDate)
    rect rgba(128, 128, 128, 0.15)
      Note over S,DB: One transaction
      S->>A: findAllForUpdate()
      A->>DB: Select all deposits and lock the rows
      DB-->>A: Rows ordered by ID
      A-->>S: List of TimeDeposit
      S->>K: updateBalance(deposits, asOfDate)
      Note over K: Changes the deposits in place
      S->>A: saveBalances(deposits)
      A->>DB: Update the changed rows at commit
    end
    S-->>C: Done
    Note over C: Log date and duration
    C-->>Client: 204, no body
  end
```

Any failure inside the transaction rolls back every deposit. The log line never contains a balance.

## 5. Flow: interest for one deposit

The calculator runs this once per deposit, in list order.

```mermaid
flowchart TD
  start(["Deposit and as-of date"]) --> known{"Rule for this planType?"}
  known -- "No" --> zero["interest = 0"]
  known -- "Yes" --> age["age = days from openedDate to as-of date"]
  age --> window{"Age inside the plan's window?"}
  window -- "No" --> zero
  window -- "Yes" --> calculate["interest = balance × annual rate / 12"]
  zero --> round["Round interest half-up to 2 decimals"]
  calculate --> round
  round --> add["balance = balance + rounded interest"]
  add --> positive{"Unrounded interest > 0?"}
  positive -- "Yes" --> stamp["lastInterestAppliedDate = as-of date"]
  positive -- "No" --> keep["Keep the stored date"]
  stamp --> finish(["Next deposit"])
  keep --> finish
```

| Plan | Annual rate | Window, in days |
|---|---|---|
| `basic` | 1% | age > 30 |
| `student` | 3% | 30 < age < 366 |
| `premium` | 5% | age > 45 |
| Anything else | None | Never |

## 6. Flow: two updates at the same time

The second run waits for the first and then reads the committed balances, so no month of interest is lost. The lock is in the database, so this also holds across several instances of the service.

```mermaid
sequenceDiagram
  autonumber
  participant R1 as Run 1
  participant DB as PostgreSQL
  participant R2 as Run 2

  R1->>DB: Select and lock all deposits
  DB-->>R1: Balance 10000.00
  R2->>DB: Select and lock all deposits
  Note over R2,DB: Run 2 waits for the lock
  R1->>DB: Update to 10008.33 and commit
  DB-->>R2: Lock granted, balance 10008.33
  R2->>DB: Update to 10016.67 and commit
```

## 7. Data model

```mermaid
erDiagram
  timeDeposits ||--o{ withdrawals : "has"
  timeDeposits {
    integer id PK
    varchar planType "required"
    date openedDate "required"
    date lastInterestAppliedDate "nullable"
    numeric balance "required, 2 decimals"
  }
  withdrawals {
    integer id PK
    integer timeDepositId FK "required"
    numeric amount "required, 2 decimals"
    date date "required"
  }
```
