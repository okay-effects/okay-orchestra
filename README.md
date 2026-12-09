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

## Growing it

New generators go in `Gen.all`, by direction (programming: debug/spec-to-code with hidden tests; engineering: units,
estimation; science: multi-step derivations; research-style tasks with several routes). A task needs an exact check.
Where the answer is a program, the check is its tests, run in a sandbox.
