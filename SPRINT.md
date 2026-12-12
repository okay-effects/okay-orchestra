# SPRINT - okay-orchestra

## Now: making the orchestrator better (opened 2026-12-12)

What the runs said (`RESULTS.md`): orchestration with Qwen4 gets 20/39 against plain CoT's 35/39; the executor's
model is not the lever (4B and Qwen4 executors both 20), the planner's is (4B planner: 4/39); the traced losses are
narrow nodes losing context (7 of 16), a misread plan (2) and a fragile assembly (4). In order, each with a traced
A/B on the same 39 tasks (`Trace.scala`) before the next:

- [ ] **Coarser, self-sufficient nodes**: at most 4, and the goal carries the numbers it needs. Done when: the
  traced wrong-value count falls.
- [ ] **Every computation exact**: arithmetic in `calc` nodes (promoted when the planner does not), simulations in
  `prog`. Done when: no Model node's goal is a pure expression in a traced run.
- [ ] **The plan as a proof**: the answer node rests on a check or a vote node (the answer's kind is checked
  already). Done when: the rule is in `Plan.check` and the runs are not worse.
- [ ] **The executor sees all results**, not only its direct deps. Done when: the lost tasks shrink with no token
  blow-up.
- [ ] **`Planner.Extend` after each level** (the engine has it; the harness pins `Planner.fixed`). Done when: a
  traced run shows extensions and the score holds or rises.
- [ ] **A failed node repaired by the planner**, not only a schema retry.
- [ ] **Redundancy and vote** for a hard quantity: two independent routes.
- [ ] **Subagents as context forks** (`okay-mlx/specs/context-log.md`): a node in a forked context, its blocks
  shared. A project, after the above.

Every item: a measurement before and after written into `RESULTS.md`, and the run files committed.
