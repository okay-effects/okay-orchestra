# okay-orchestra

A task set and a harness for testing ORCHESTRATED reasoning against plain chain of thought (idea: LOrE, arXiv 2612.13552 —
an orchestrator proposes directions, executors with small contexts work on them in parallel and return short summaries).

## The task set (`Tasks.scala`)

Generated, not collected: each task has a prompt and an answer computed by the generator itself (simulation, closed form,
exhaustive search). Fresh variants for any seed — no memorized benchmark. A level (1..3) raises the work a task needs.
22 generators, 8 areas:

| area | generators |
|---|---|
| code | trace a loop's value, count loop iterations, hash table with linear probing |
| engineering | series/parallel resistors, beam deflection, memory-hierarchy AMAT, subnet broadcast |
| science | projectile, stoichiometry (limiting reagent), genetics (binomial over a dihybrid cross) |
| math | modular power, constrained sequence counting |
| logic | assignment puzzle (clues until the solution is unique) |
| business | break-even (with tax), NPV, economic order quantity |
| data | group-by totals over a table in the prompt, mean/median/standard deviation, growth rates |
| economics | supply-demand equilibrium with a tax, real return after inflation, price elasticity and revenue |

    scala-cli run Tasks.scala --server=false -- gen --seed 1 --per 2 > tasks.jsonl      (the key is in the file)
    scala-cli run Tasks.scala --server=false -- prompts tasks.jsonl                      (what a model may see)
    scala-cli run Tasks.scala --server=false -- check tasks.jsonl answers.jsonl          (per area and level)
    scala-cli run Tasks.scala --server=false -- oracle tasks.jsonl                       (the key as answers: checker self-test)

## Baseline (`Run.scala`): one request per task, plain chain of thought, against okay-mlx or `weft serve`.

## The orchestrator (the LOrE idea)

The harness is okay-weft's: `weft/graph/src/main/scala/weft/graph/Orchestrate.scala` (`Planning`, the command
`weft.graph.orchestrate`) — a planner writes a JSON plan (grammar-decoded for the planner model: nodes of kind
derive/check/merge/answer, how model/calc/vote/pick, with deps), the engine runs it level by level with small
executors, and the answers are written in this project's checker format with the planner's and the executors' tokens
counted apart (the `orch-*.jsonl` runs):

    sbt "graph/runMain weft.graph.orchestrate <planner-url> <planner-model> <executor-url> <executor-model> \
      tasks1.jsonl answers.jsonl [limit]"

The answers file starts with a header line (both models and the limit; its shape is in RESULTS.md), so a run says what
it is; a resumed run skips it. The trace is written beside the answers as `<answers>.trace.jsonl` (`ORCH_TRACE=<file>`
moves it, `-` writes none). `ORCH_EXTEND=0` keeps the plan as it was planned: by default the planner is asked after each
level whether the plan should change (an extension that breaks the rules is dropped and counted; `Run.execute` takes
the host). `ORCH_MAX_NODES=4` caps the plan's size (8 by default) - the granularity A/B is the same run at 4 and at 8.
The planner asks the plan grammar of every endpoint (the gateway applies it; `ORCH_PLANNER_WEFT=1` runs it as
`weft/<model>` where the gateway lists that alias); a second role on the same endpoint takes the first's model
(`Chat.oneModel`), so one gateway holds one big model.

## One run against another (`Analyze.scala`)

    scala-cli run Tasks.scala Analyze.scala --server=false --main-class analyze -- \
      tasks1.jsonl base-4b.jsonl orch-q4-grammar.jsonl

Per task: the baseline right, the orchestrator right, its tokens and plan nodes. Then the counts (both, only one of
them, neither) and the tokens of right against wrong orchestrator answers.

## Growing it

New generators go in `Gen.all`, by direction (programming: debug/spec-to-code with hidden tests; engineering: units,
estimation; science: multi-step derivations; research-style tasks with several routes). A task needs an exact check.
Where the answer is a program, the check is its tests, run in a sandbox.
