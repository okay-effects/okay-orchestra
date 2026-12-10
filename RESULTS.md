# Results and conclusions

2026-12-10. Qwen4-35B-A3B-oQ4e (gateway :8090) and Qwen3.5-4B-MLX-4bit (:8091); the orchestrator is okay-weft's
`weft.graph.orchestrate` (a planner writes a JSON plan, the engine runs it level by level with small executors, exact
`calc` nodes where the plan says so). The checker is `Tasks.scala`.

## Runs

| run | models (planner + executor) | correct | answered | tokens a task |
|---|---|---|---|---|
| plain CoT | Qwen3.5-4B | 23/39 | 39/39 | 1004 |
| plain CoT | Qwen4 | **35/39** | 39/39 | 886 |
| orchestrator | Qwen4 + 4B | 20/39 | 38/39 | 759 |
| orchestrator | Qwen4 + Qwen4 | 20/39 | 35/39 | 682 |
| orchestrator | 4B + 4B | 4/39 | 19/39 | 1919 |

Qwen4-CoT against the Qwen4-planner orchestrator, task by task: both 19, only the baseline 16, only the
orchestrator 1, neither 3.

## Where it loses (16 tasks the CoT baseline won, traced)

| cause | tasks | seen in the trace |
|---|---|---|
| the executor's arithmetic or simulation wrong | 7 | `25*sin(30°)` -> 2.0; `5^0 mod 11` -> 3; a wrong residue chain |
| the plan read the question wrong | 2 | genetics L1/L2: another probability's formula |
| the engine or the assembly | 4 | probing L1/L2: the node gave 8 and 5, the answer node (`pick`) Failed on a number written as text; stoich L1: `calc` Failed with `no value for $limiting` (a number that came as text); beam L1: an executor answered `I`, the chain failed |
| correct on the rerun | 3 | loops L1-L3: the same prompt, another batch - the runs are noisy |

## Conclusions

- **The orchestrator does not pay off on this task set.** With Qwen4 it gets 20/39 against plain CoT's 35/39; it never
  solved a task the baseline did not.
- **The executor's model is not the lever**: 4B and Qwen4 executors both gave 20/39. The loss is the decomposition
  itself - a narrow node loses the context the whole problem gives, and makes arithmetic mistakes the same model
  does not make in CoT.
- **A weak planner collapses everything**: 4B plans were 10 invalid JSONs, 2 rule rejections, 7 NoAnswer.
  The planner's strength gates the whole run; the grammar (a JSON plan) matters a lot for a weaker one.
- **The assembly is fragile**: a proved numeric node could not become a number-schema answer (a text "8"), and a
  `calc` node could not see a number that came as text. Both are fixed in okay-weft (see below).
- Orchestration is cheaper in tokens (682-759 against 886) - but that is not the goal here.

## Symbolic sub-systems (the direction)

Exact arithmetic as a tool already exists (`weft.graph.Calc`: numbers, `+ - * / ^ ( ) sqrt ln exp abs min max`, `$id`
of an earlier node), and the planner is told to use `calc` for all arithmetic - but it still sends arithmetic to model
nodes (`25*sin(30°)` was a model node). The direction: a planner that must route every computation to exact nodes,
and a `calc` that is actually a symbolic subsystem (units, `sin/cos`, rationals, maybe a CAS), instead of the model's
mental arithmetic. Components for this exist across the projects (okay-desk was named as one place to look) - to be
surveyed before writing another calculator by hand.

## The harness

okay-weft `weft.graph.orchestrate`, with `ORCH_TRACE=<file>`: a line a task with the plan and each node's result
(status, value, tokens, the executor's own text) - where a wrong answer came from.

## Fixed and verified (okay-weft)

- `Schema.coerce`: a number written as text becomes a number for a `number` schema; `Remote.nums` gives `calc` the
  text-written numbers too; `pick` coerces to its schema.
- Verified 2026-12-10 with the trace on the three tasks that failed from it: probing L1 -> 8, probing L2 -> 5,
  stoich L1 -> 4.863568215892054 - all correct, all Answered (before: two NoAnswer and a wrong answer).

## Next

1. The planner prompt: arithmetic only in `calc` nodes; `sin/cos` and units in `Calc`.
2. The answer node: never Failed while a dependency is Proved.
3. Survey the existing symbolic components (okay-desk, others) before extending `Calc`.
4. A clean A/B again after these, traced, on the same 39 tasks.
