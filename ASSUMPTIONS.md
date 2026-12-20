# Assumptions

Details the brief leaves open, and how this solution fills them.

| # | What was unclear | What I assumed | Why |
|---|---|---|---|
| 1 | Whether a second update call for the same date should add interest again | Every call adds one month of interest, including repeated calls for the same date | The calculator writes `lastInterestAppliedDate` and never reads it, and the code is the source of truth. The brief asks for no guard, and with one the endpoint would no longer simply run the calculator. |
| 2 | Whether past or future dates are allowed | Any date is accepted as given, and an earlier date can overwrite a later `lastInterestAppliedDate` | That is what the calculator does, and handling invalid input is not required. |
| 3 | What happens when months are missed | One call adds one month, however much time has passed | The calculator has no notion of catching up. |
| 4 | Which time zone "today" uses | The server's default time zone, through an injected `Clock` | The brief names no business time zone. |
| 5 | What withdrawals mean for the balance | They are informational: `balance` is already net of them, and the update does not read them | The calculator takes no withdrawals, and no endpoint creates them. |
| 6 | Which fields a withdrawal has in the response | `id`, `amount` and `date`, without `timeDepositId` | The parent deposit is the object that contains it. |
| 7 | Currency and precision | One unspecified currency with two decimal places, stored as `numeric(15,2)` | Interest is rounded to two decimals, and a `double` holds 15 significant digits exactly. |
| 8 | Whether a stored balance may carry the calculator's binary noise | The stored two-decimal value is the balance of record. A second API run can therefore differ by a cent from a second in-memory call: 3.59 becomes 3.60 and then 3.62, where two in-memory calls give 3.6099999999999994 | A money column should hold 3.60, not 3.5999999999999996. Each API run is still exactly one `updateBalance` over the stored values. |
| 9 | What the update endpoint returns | `204` with no body | The brief defines no response, and the list endpoint returns the new state. |
| 10 | Paths, HTTP methods and the parameter name | `GET /time-deposits` and `POST /time-deposits/update-balances`, with an ISO `date` query parameter | The brief names none. `POST` because the call is not idempotent. |
| 11 | Whether an update may be partly applied, and what concurrent calls do | An update is all-or-nothing, and concurrent calls run one after another | A month applied to only some deposits would be hard to detect and undo. |
| 12 | Order and paging of the list | Ordered by `id`, with no paging | The brief says to retrieve all time deposits. |
| 13 | How many deposits there are | The data fits one transaction and one response, in the order of 10,000 deposits | The brief gives no volume. The limits are in `docs/DESIGN.md`. |
| 14 | Whether unknown plan types can be stored | They are stored and returned, and earn nothing | The brief says unknown plan types earn nothing. |
| 15 | A deposit with no plan type | It cannot occur, because the column is required. The original calculator throws for one older than 30 days; after the rule extraction it would earn nothing | Handling invalid input is not required, so neither behaviour is tested. |
| 16 | Authentication | None | The brief does not mention it, and reviewers trigger the endpoints from Swagger. |
| 17 | How IDs are assigned | By the seed data | No endpoint creates deposits or withdrawals. |
| 18 | What counts as the exempt health endpoint | Spring Boot Actuator's `/actuator/health`, including its liveness and readiness sub-paths. No metrics or info endpoint is exposed | The brief exempts only documentation and health from the two-endpoint limit. |
| 19 | How the database is seeded | A database migration with fixed dates | The brief says seeding is not an endpoint, and fixed dates keep the walkthrough reproducible. |
| 20 | What a malformed date returns | Spring's default `400`. A well-formed date outside PostgreSQL's range, for example the year 9999999, returns `500` and changes nothing | Handling invalid input is not required. |
| 21 | Whether a balance can be negative | It does not occur in the data. Nothing prevents it, and the calculator would charge interest on it | The original calculator has no check, and handling invalid input is not required. |
| 22 | Who calls the update, and how often | A scheduler outside this service, once a month. The service does not check the interval | The calculator adds one month per call, and the brief asks for no scheduler. |
| 23 | Whether JDK 17 is required for the solution, or only listed for the starter | It is the starter's prerequisite. The solution needs JDK 21 or later, and JDK 17 cannot build it | The brief allows any suitable tools, frameworks or libraries. The move to 21 was made with an OpenRewrite recipe, as the first use of the upgrade path in `docs/ROADMAP.md`. |
