# AI usage

This file records how AI was used on this exercise: the approach, the agent setup, the models, the plan and the cost.

## Approach

1. **Understand before building.** The first step was to have the agent read the brief, the five starters and the machine, before any code. Java was chosen from that: the brief makes it the reference implementation, and the JDK, Maven, Docker and IntelliJ were already installed.
2. **Prove the tools before relying on them.** The proposed stack was run in a throwaway project before it went into any plan. The Java language server was tested with a real request before use: the first configuration failed on JDK 21, and it now runs on JDK 26 through a small local plugin.
3. **Separate the roles.** Planning, testing, implementing and reviewing are separate agents with separate instructions. The architect has no edit tools. The reviewer is instructed not to edit the project, and makes any experimental change in a scratch copy. A review is therefore not written by the author of the code.
4. **Plan before code.** One architect agent produced a baseline plan, cut into small slices that each build and pass their tests.
5. **Challenge the plan from several points of view.** A committee of six agents reviewed the baseline for coherence and flow, security, logging and monitoring, scalability and quality. A sixth seat judged every proposal against the brief, to stop over-engineering.
6. **Check AI output against the code.** Numbers and claims from agents are run against the original calculator before they are trusted. The section "How AI output was checked" lists what that caught.
7. **Let the brief be the judge.** A project skill, `/acceptance-check`, walks through every requirement in the brief with evidence before submission.

**Who decided what.** I set the direction at each stage: analysis and tool setup before any code, a design committee with the points of view I named (coherence, flow, security, logging and monitoring, scaling and quality), diagrams of the use cases and flows, and an acceptance check against the brief before publishing. After publishing I asked for a second review from points of view the committee lacked, a manual test of the running application, and the fix for the defect that test found. The AI proposed the stack, the design rulings and the code; I accepted or redirected them. One redirection: the build ran without Git at first, and was put into atomic commits afterwards.

## Agent setup

The harness is Claude Code. One main session directs the work and delegates to subagents.

### Project agents

Defined in `.claude/agents/`, used for the build.

| Agent | Role |
|---|---|
| `kata-architect` | Designs the architecture, API contract, schema and slice order. Has no edit tools. |
| `kata-tester` | Pins the existing calculator's behaviour with literal values, then writes integration and architecture tests. |
| `kata-developer` | Implements the planned slices in order, with their tests. One run built slices 2 to 9. |
| `kata-reviewer` | Reviews the result against the brief. Instructed not to edit the project. It reviewed the build once, as a whole. |

### Design committee

Six one-off agents, run in two rounds. The main session chaired and made the rulings. The result is `docs/DESIGN.md`.

| Seat | Point of view | Round |
|---|---|---|
| Coherence and flow | Request flow, layers, mappings, the interest-rule design | 1 |
| Security | Threat model, abuse of the update endpoint, secrets, exposure, audit | 1 |
| Logging and monitoring | Log events and placement, health, metrics, correlation | 1 |
| Scalability | Limits of the update and read paths, locking, batching | 1 |
| Quality | Test strategy, proof that tests are load-bearing, build | 1 |
| Brief guardian | Verdict on every proposal, conflicts between seats, fact checks | 2 |

- **Round one:** the five specialists worked in parallel from the brief, the baseline plan and the code, and wrote 58 proposals with the options considered.
- **Round two:** the brief guardian read all five papers, kept, trimmed or cut each proposal, and listed the conflicts between seats.
- **Ruling:** the main session settled the conflicts and wrote the design document. Section 4 of `docs/DESIGN.md` records the eight rulings.

### Supporting tools

- **Context7 MCP:** current library documentation. It has no index for Spring Boot 4.2.1, so agents also read the jars in the local Maven cache.
- **Eclipse JDT.LS:** Java code intelligence, through a local Claude Code plugin.
- **`commit-craft` plugin:** checks each commit for secrets and each message for clarity.
- **`/acceptance-check`:** the project skill described above.

## Models

| Model | Used for |
|---|---|
| Claude Opus 5.5 (`claude-opus-5-5`) | Project and machine analysis, tool setup, the stack smoke test, the `kata-architect` baseline plan, the whole build (tester, developer and reviewer agents) and the diagrams |
| Claude Fable 5.2 (`claude-fable-5-2`) | The six-seat design committee, the design document, the revised plan, this file, and the review, the fix and the Java 21 upgrade after publishing |
| Claude Haiku 5.5 (`claude-haiku-5-5`) | Two short checks that the setup loads in a fresh session, and Claude Code's own background calls |

The project agents inherit the model of the session that runs them.

## Plan

| Stage | What happens | Status |
|---|---|---|
| 1. Analysis and setup | Read the brief, audit the machine, install tools, define agents | Done |
| 2. Baseline plan | `kata-architect` writes the first plan; its figures are run against the original calculator | Done |
| 3. Design committee | Six seats review the plan; rulings recorded in `docs/DESIGN.md` | Done |
| 4. Build | `kata-tester` pinned the calculator, one `kata-developer` run built slices 2 to 9 in order with the full suite green after each, then `kata-reviewer` reviewed the result once as a whole | Done |
| 5. Acceptance | Full test run on JDK 17, then `/acceptance-check` against every requirement | Done |
| 6. Commits | The build was done without Git. Its slices were then split into atomic commits on top of the original repository, and the full test suite was run on each one | Done |
| 7. Review after publishing | Six read-only reviewer agents with points of view the committee did not have, then a manual test of a fresh clone. The test found that a failed write logged a balance: `kata-tester` wrote the failing test, `kata-developer` fixed it and `kata-reviewer` checked it. The wording inconsistencies the review found in the documents were corrected; the cost figures stay as Claude reported them | Done |
| 8. Java 21 upgrade | I asked for the roadmap's Java upgrade. An OpenRewrite recipe changed `java.version` to 21, the main session ran the suite on JDK 21 and 24, the documents were updated, and `kata-reviewer` checked the change | Done |

The build started with tests that pin the existing calculator, before any code behind it changed.

## How AI output was checked

- **Baseline plan:** nine example figures were run through the original calculator. One was wrong (a rounding example that would not have caught the mistake it was meant to catch) and was replaced.
- **Committee, coherence seat:** found a defect in the baseline plan. Loading deposits without their stored date would have wiped `lastInterestAppliedDate` for every deposit that earns nothing in a run.
- **Committee, quality seat:** showed that the planned concurrency test could pass without the lock it was meant to prove, and replaced it.
- **Committee, brief guardian:** re-ran every literal the other seats proposed against the original calculator, and corrected one seat's claim about what the HTTP tests can observe.
- **Build, tests:** each important test was shown to fail when the behaviour it protects was broken, for example by removing the row lock.
- **Build, review:** `kata-reviewer` compared 9.3 million results with the original calculator and found no difference. It reported no code defects, and three documentation fixes, which were applied.
- **Build, main session:** ran the suite on JDK 17, followed the README in Swagger UI in a real browser, and rendered every diagram.
- **After publishing, manual test:** the main session cloned the published repository and ran it end to end, and compared every update with the original calculator. It found one defect, a balance in the log of a failed write, which no reviewer agent had found.

## Cost

**Total: about $30.07**, the API-equivalent estimate reported by Claude. It covers every model used in stages 1 to 6. Stages 7 and 8 came after this figure was taken; their token counts are in the last table below, and their cost in dollars was not captured.

| Usage | Figure |
|---|---|
| Sessions | 4 |
| Turns | 133 |
| Input tokens | 6.7 thousand |
| Output tokens | 428.1 thousand |
| Cache write tokens | 1.4 million |
| Cache read tokens | 11.3 million |
| Cache reuse rate | 100% |
| Turns with no cache read | 3% |

### By model

Approximate tokens, summed separately from the local session transcripts at the end of the build. They differ slightly from the totals above.

| Model | New input, including cache writes | Cache read | Output |
|---|---|---|---|
| Opus 5.5 | 626,000 | 4,236,000 | 126,000 |
| Fable 5.2 | 817,000 | 6,243,000 | 311,000 |
| Haiku 5.5 | 64,000 | 233,000 | 2,000 |

### By activity

These are parts of the total, not additions to it.

| Activity | Model | Figure |
|---|---|---|
| Baseline planning run | Opus 5.5 | About $0.56 |
| Setup check in a fresh session | Haiku 5.5 | About $0.01 |
| Design committee, six agents | Fable 5.2 | About 732,000 tokens (107,000 to 139,000 per seat) |
| Build, three agents | Opus 5.5 | About 312,000 tokens (tester 63,000, developer 153,000, reviewer 96,000) |

### Stages 7 and 8, after the total above

These are additions to the total. They count the subagents only; the main session's share was not captured.

| Activity | Model | Figure |
|---|---|---|
| Review after publishing, six reviewer agents | Fable 5.2 | About 592,000 tokens (61,000 to 125,000 per reviewer) |
| Log fix, three agents | Fable 5.2 | About 235,000 tokens (tester 62,000, developer 66,000, reviewer 107,000) |
| Java 21 upgrade, one reviewer agent | Fable 5.2 | About 71,000 tokens |
