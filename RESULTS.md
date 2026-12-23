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

Exact arithmetic as a tool already exists (`weft.graph.Calc` behind `Exact`'s `calc` subsystem), and the planner is
told to use it for all arithmetic — yet it still sends arithmetic to model nodes (`25*sin(30°)` was one). Since
2026-12-10 the engine also **promotes** a model node whose goal is an expression the exact subsystems accept into a
`calc` node (`Planning.promote`, a derive node only: a check's "no" is the model's judgement), so the routing does
not depend on the planner obeying the prompt. It leans on `Calc.eval`, so a better calculator (another agent's, in
progress) is picked up as it grows.

A survey of the projects (2026-12-10) for components to reuse instead of writing another calculator:
- **okay-teach/equations** (the most reusable): `Rational` exact fractions, `Dim`/`SiUnit`/`Units`/`Quantity` (SI
  dimensions, parsing "100 km/h"), `Expr` (parse + exact eval with an inexact flag, dimension check, `isolate`), and
  `Theory` (laws as data, a solver with derivation steps). Tested; used by its Kinematics domain.
- **okay-desk**: `know/Arithmetic` (an exact Ratio calculator) and `know/Formal` (an exact constraint solver).
- **okay-inlay**: `Units` (points, calendar). **okay-invest**: `irr`, volatility. **scalascript**: `Money`.
  **okay-tax**: BigDecimal payroll.
- **No CAS, no polynomial algebra, no general equation solver** anywhere else.

Gaps to fill: transcendentals (`sin`, `cos`, `ln`, `exp`) and non-integer powers in exact form, a units-aware
tokenizer matching `$id`, `min`/`max`, statistics.

## Handoff: the `calc` subsystem onto okay-teach (for the calculator agent)

The interface stays `Subsystem` (Exact.scala): `language: Language(name, use, writing, device)`,
`check(source, inputs): Either[Refusal, Unit]`, `run(Request): Either[Refusal, Answer]`; inputs are `Datum`s
(Int/Num/Rat/Bool/Str/Seq) by node id. `Exact.standard` is the only extension point: one class and one line.

Reuse from `okay-teach/equations`:
- `Rational` for exact fractions (not Double) and `Quantity`/`Units` for SI dimensions ("100 km/h");
- `Expr.parse`/`eval` as the expression core (it reports exactness), `Expr.isolate` and `Theory.solve` for a goal
  that is an equation for one unknown;
- its tests as the starting point.

Keep: `$id` (an input by a node's id), `min`/`max` and the functions `Calc` has today, and a `Refusal.Syntax` that
names the position (the planner repairs from it). `Datum.Rat` already crosses the line.
New code needed: transcendentals (`sin`, `cos`, `ln`, `exp`) in exact form, non-integer powers, statistics.

Acceptance: ExactSuite green (the registry, check/run, the promotion test), the current calc tests still pass (or
the old `CalcSystem` stays registered beside the new one), then a traced A/B on the 39 tasks.

## The harness

okay-weft `weft.graph.orchestrate`, with `ORCH_TRACE=<file>`: a line a task with the plan and each node's result
(status, value, tokens, the executor's own text)
- where a wrong answer came from. The trace is written by default beside the answers (`<answers>.trace.jsonl`; `ORCH_TRACE=-` writes none).

Planning is repaired before it is refused (a missing answer node, an unknown dependency), and a planning that still
fails runs a two-node fallback (the problem in one executor node, picked) with the ending marked `fallback (...)` - a
weak planner is a weak run, not no run.

### A run file's header (agreed 2026-12-11)

The first line of every run file says what made it, so a run is reproducible from itself:

```json
{"run":"orchestrator","planner":"mlx-community/Qwen4-35B-A3B-oQ4e-mtp","executor":"mlx-community/Qwen3.5-4B-MLX-4bit","limit":39,"at":"2026-12-11T09:40:00Z","version":1}
```

Readers (`Analyze.scala`, `Trace.scala`, orchestrate's own resume) skip a line without `"id"`; the older files have
none and are read as they are.

## Fixed and verified (okay-weft)

- `Schema.coerce`: a number written as text becomes a number for a `number` schema; `Remote.nums` gives `calc` the
  text-written numbers too; `pick` coerces to its schema.
- Verified 2026-12-10 with the trace on the three tasks that failed from it: probing L1 -> 8, probing L2 -> 5,
  stoich L1 -> 4.863568215892054 - all correct, all Answered (before: two NoAnswer and a wrong answer).
- `Planning.promote`: a model derive node whose goal is an exact expression runs as `calc` (ExactSuite).

## Next

1. DONE (2026-12-11, another agent's cb2c8fa): `calc` runs on okay-teach's equations (exact fractions, SI units,
   dimension checks, "in unit", equations inverted) and `Prog` has f-strings, format specs and printf.
2. A traced A/B after the promotion: does the arithmetic-failure count fall? (needs the machine quiet)
3. DONE (2026-12-11): the answer node: never Failed while a dependency is Proved - `Engine.rescue` answers with the
   last proved dependency, coerced (the trace says so; EngineSuite).
4. Plan granularity: 4 nodes against 8 on the same tasks (needs the machine) - the knob is `ORCH_MAX_NODES` (in the
   planner's prompt and a refused plan); a 4B plan-phase smoke ran both caps on 3 tasks.
5. DONE (2026-12-11): Attribution tooling: `Trace.scala` finds the answer node by its kind (extensions do not confuse
   it) and prints the ids per cause: ok, plan, assembly, wrong final step, node failed, wrong value, no trace.

## calc is on okay-teach now (2026-12-10, okay-weft cb2c8fa+, okay-teach equations)

`CalcSystem` (Exact.scala) runs on `okay-teach-equations` (JVM + Scala.js + now Native; published to ivy-local 0.1.0):
- exact `Rational` (1/3 + 1/6 = 1/2; 0.1 + 0.2 = 3/10), a decimal only when a step must be one (sqrt of a non-square,
  `sin`, `ln`, `exp`, a non-integer power — 15 significant digits, flagged inexact);
- `Expr` reads `$id`, `1.5e3`, `min max abs floor ceil round`, `pi`, `30°`, any power, `5[V] / 100[ohm]`;
- SI dimensions checked at run (`5[V] + 2[A]` is refused with "adds V to A"); an input may be text with a unit
  ("10 m/s"); `... in mA` answers in a unit;
- an equation for one unknown (`$total = $price * x + 5`) is inverted with `Expr.isolate` and solved;
- `check` refuses an unknown id before the plan runs (names the ids known).
The interface is unchanged (`Subsystem`, `Language`, `Request`, `Datum`); `Calc.scala` is gone. Prog got f-strings,
format specs (`.2f ,.1f .3g e 03d`) and `%` formatting — the 4B writes them in nearly every physics program.
Open: the traced A/B on the 39 (running, /tmp/ab-trace.jsonl); the resistors case where the planner scopes a `prog`
node to a sub-step and the program computes the whole thing (value 0.0 passed on).

## Since the calc move (2026-12-11, okay-weft main)

- `Write` effect + `Written` loop: the engine runs prog's write-run-repair itself; `Run.under` is the one handler chain;
  `Bridge` the one Value<->Datum seam; `Value.Rat` keeps fractions and big integers exact across nodes (tests: 0.1+0.2-0.3
  = 0, 2^100+1).
- New subsystems: `net` (IPv4: network/broadcast/netmask/first/last/hosts/prefix/contains/subnets; a model writes the call),
  `rules` (Datalog on okay-datalog: facts, rules, `?- q.` / `?# q.`), calc functions fact/comb/perm/gcd/lcm/mod and
  pv/fv/pmt/npv/irr.
- Planner: prog goals that are plain formulas are promoted to calc; the prog writer has recipes (parallel resistors, AMAT).
- The failing engineering cases (subnet x3, amat x2, resistors x2) now have an exact route each; the A/B on the fresh build
  runs in ~/work/my/okay-weft-bench -> /tmp/ab2-trace.jsonl (gateway shared, slow).
- Not done: releasing okay-teach-equations to Pages (okay-weft builds only with ~/.ivy2/local until then); a two-route
  `Hybrid` choice in the planner.

## The self-choosing controller with voted programs (2026-12-11)

Seed 7, 39 tasks. Qwen4 monolith with chain of thought 35/39; the planner orchestrator 20/39 (24/39 with Prog);
the self-choosing controller (`Solver`, controller and programs on Qwen3.5-4B, thinker on Qwen4) 34/39 (agentic3), and with
**compute = three independently written programs, their values voted, the best-agreed value as the fallback** 35/39
(agentic4): code 9/9, science 9/9, logic 3/3, math 4/6, engineering 10/12. Parity with the monolith, each area
decided by its instrument. What was wrong in agentic3 (read from `agentic3-trace.jsonl`): an exact value (276) was
computed, then a thinker's "verify" disagreed and the run ran out of steps with the thinker's prose as the answer; one
program is one chance for a slip (counting DPs gave 22212 and 12836). The first run of agentic4 was cut four times by
model-service updates: clients now wait out restarts (Post retries, tasks that ended in an error are redone).
Left: math (counting, 2 wrong), engineering (rounding: answers 40 for 40.2, 18 for 18.2: the task wants more digits).

**agentic5 (2026-12-11): 37/39**, above the monolith's 35/39: code 9/9, engineering 12/12, logic 3/3, science 9/9, math 4/6.
Two causes found by reading traces and fixed in the Solver/Prog: (1) the controller dictated the formula in the compute
goal and all three programs copied its slip (amat: 2.91 "3 of 3 agree" against the right 3.2): a goal now says WHAT is
asked, never the method, and a compute that differs from a think is computed again without a method; (2) `itertools.product(
..., repeat=n)` was unsupported in Prog, so every brute-force count was refused. Left: counting L2, L3 (constrained
sequence counts, the programs disagree).

**agentic6 (2026-12-11): 38/39** (monolith 35/39): the coder's recipe now says a counting program checks its DP against a
brute force on a small instance first; counting-L2 became right (1451). Left: counting-L3 (22212 against 12836: two
DP slips that agree with each other's neighbours, not with each other). Everything but that task is decided by the right
instrument: code, science, logic, engineering all complete.

## Running without model switching (2026-12-11)

One gateway holds one current model; a small model beside the big one is only a "guest" and is refused under memory
pressure, so controller + coder on :8090 made the gateway swap models and everything stalled. Each role now has its
own always-loaded gateway: `okay-mlx/scripts/channels.sh small` installs a service on :8092 (Qwen3.5-4B, guests off).

    ORCH_CODER="http://localhost:8092 mlx-community/Qwen3.5-4B-MLX-4bit" ORCH_PAR=4 \
      agentic http://localhost:8092 mlx-community/Qwen3.5-4B-MLX-4bit \
              http://localhost:8090 <Qwen4 model> tasks.jsonl out.jsonl

Controller and coder share the one 4B (batched together); the thinker stays on :8090.

### Forked gateways (ORCH_SPAWN=1, 2026-12-11)
The stable gateway forks a child per extra model (`POST /admin/spawn`), shared by the roles that name the same model,
stopped on release / idle (600 s) / parent death. With `ORCH_SPAWN=1` the orchestra leases the controller's and coder's
model and releases it at the end; the thinker stays on :8090 and never swaps. First live run: 2 tasks answered, child on its
own port, `GET /admin/spawn` empty afterwards. A refusal (no room, older gateway) falls back to the shared endpoint.

## agentic7 — a new seed, forked 4B roles (2026-12-12)
`tasks.jsonl` (78 tasks, seed s1, two instances of each of 39 kinds; never tuned on), controller + coder = Qwen3.5-4B on a
forked gateway (`ORCH_SPAWN=1`), thinker Qwen4-35B-A3B on :8090: **65 of 78 right (83%)**; the tuned seed's set scored 38/39.
Wrong: counting 5 of 6 (L2/L3 — the DP slips again), beam-L2, resistors-L1, amat-L1, subnet-L2, projectile-L3, stoich-L1/L2,
genetics-L3, modular-L3 — most ended "out of steps/tokens" (a budget, not a wrong answer). Tokens: right 10 317 a task, wrong 22 778.
No monolith baseline for this seed yet (base-q4.jsonl is the other 39). The run took ~15 h of wall time: Qwen4 decodes 3–4 tok/s
under 4 parallel generations (the thinker is the bottleneck), the 4B roles after the Port.check fix 5–12 tok/s.

### All roles on Qwen4 vs 4B roles (2026-12-12, partial: 5 of 26 tasks of `tasks-sub.jsonl`)
Same answers on all five finished (trace-L1/L2, loops-L1, resistors-L1, probing-L1: 5/5 as with the 4B roles), but the
whole scheme is far slower: 269–6910 s a task against ~1000 s, ~1 task an hour against ~5 — Qwen4 decodes 3–4 tok/s with
four generations at once, and the controller and the coder wait in its queue. The run was stopped after 5 hours.
**Policy:** the small roles (controller, coder) run on a forked 4B gateway (`ORCH_SPAWN` is now ON by default in weft's `Fork`;
`ORCH_SPAWN=0` shares the one gateway); the static small service (:8093) is retired (its LaunchAgent removed;
`channels.sh small` stays as a manual fallback). Gateway guests stay for the other clients (opencode's titles) — only the
orchestra moved to forks.

## Planning diagnosis, 4B planner (2026-12-13, runs/plan4b.log, plans in runs/plans-4b.jsonl)

Plan phase only (ORCH_PHASE=plan), Qwen3.5-4B, main okay-mlx :8090, no execution. 17 of 39 tasks planned before the
run was stopped (memory: MLX active 33 GB of 36, 3-5 tok/s; the Qwen4 single-model run, runs/ab4.sh, was impossible
for the same reason and was stopped after its first task; both are resumable).

- trace, loops, probing (9/9) and beam-L1/L2: plan accepted, 3-4 nodes, 130-500 tokens.
- resistors L1-L3 and beam-L3 are refused by the rules before any execution: DependentVote(ans,r2,r3), TooManyNodes(7,4),
  UnprovedAnswer(ans,[r3]), TooManyNodes(5,4). The 4B breaks the rules where a task needs more steps.
- amat-L1: JSON syntax error after 12302 tokens (a runaway generation, the planner has no token cap); amat-L2:
  UnprovedAnswer(ans,[calc]) after 6539 tokens.
- So far 11 of 17 plans accepted (65%), one sample per task: a hypothesis, not a measure.

What the diagnosis says to do, in order: (1) tell the planner the refusal and let it re-plan (as Written.solve does) instead
of the chain-of-thought fallback; (2) cap planner tokens (a plan is 100-900 tokens, 12k is a loop); (3) grammar-constrain the
plan (response_format weft_grammar) so a JSON error cannot happen; (4) plan = one `model` node as the CoT fallback by
construction; (5) gold plans to split planner fault from executor fault; (6) distill accepted plans into the 4B (ORCH_SFT).

## counting, three causes found (2026-12-12/13)
Rerun of the six `counting` tasks of the new seed after (1) the exact budget 3M → 100M steps / 15 s (the 6^8 brute force needs 13.7M
steps, 0.5 s) and (2) nothing else: **4 of 6 right (was 2)** — L1 ×2, L2-s1-1 (6806), L3-s1-2 (21088); wrong: L2-s1-2, L3-s1-1.
Then, from the traces:
- the coder (following the Exact recipe "check the DP against a brute force on a small instance") wrote `assert dp == bf, f"…"` 120 times and
  Prog had no `assert` → "does not parse": fixed (Prog `assert`, tested);
- the controller wrote the METHOD into the compute goal ("using dynamic programming, state (index, sum, last)") against its own rule
  (a goal says WHAT) — the 4B does not obey that line;
- L2-s1-2 after both fixes: the first compute returned the RIGHT 3950 (1 of 3 agree), a second compute 100 (1 of 3), the controller
  distrusted both, thought three times and ran out of tokens; the fallback answered the latest machine value (100). A tie of 1-of-3
  agreements is decided by recency — open: prefer the value an independent route (a different program shape) reproduces.
- also: a think + a verify are two model reasonings, not two routes (Solver rule refined: for counting/simulation one route must be compute).

## The 10 wrong tasks of agentic7, fixed one cause at a time (2026-12-13)
`tasks-fail.jsonl` (the ten that agentic7 got wrong, same seed), controller + coder = Qwen3.5-4B on a fork, thinker Qwen4.
Three of the ten were in fact right by the checker's tolerance (genetics-L3 0.0563, projectile-L3 55.47, modular-L3 0);
the rest had five causes, each found by reading the trace (`runs/fail8-*`, `fail4-*`, `fail2-*`, `res1-*`):
- **the writer was told two things at once**: its prompt ended "The value must be a short text" and "reply in a code block", while
  the `prog` grammar decodes only raw program characters; the 4B wrote prose and "I. I. I." (resistors, counting). Now:
  "Write the program; its `answer` must be …" and "only the program text, no code fence".
- **the steering formula was copied**: a compute goal with a formula made all three programs write it, slip and all (amat).
  The step is now shown as "a hint, possibly wrong".
- **rounding**: "2 significant digits are enough" made the programs print 16.0, the thinker answer 16, and the controller answer 16
  beside an exact 15.517. The phrase is hidden from every role, the coder and thinker are told not to round, a reasoning's
  rounding of a computed number counts as that number (`Solver.unrounded`).
- **a transcription slip** (0.49 answered 49): "copy a note's value digit for digit".
- **reasoning without a machine** (counting-L3: think, think, verify agreed on 10376, the count is 5621): a bare numeric answer
  with no compute run is sent back once; and when the 4B's programs fail or no two agree (it cannot write the DP), the thinker
  writes two more and all are voted. Also the fallback: most witnesses, a tie to the earliest compute.

Result after the fixes: **10 of 10** right (resistors 15.517 in 391 s, beam 0.49, amat 10, counting-L3 5621, the rest as before).
This is the set the fixes were made on — a new seed is the test; the full 78 take ~15 h. Weft 0.1.0 republished at d5958a7.
Operational (fixed 2026-12-13): the gateway forgot how many clients leased a forked child when it restarted (adopted with count 1), so the first of two clients to leave stopped a child the other still used and its run hung with no error. The registry now keeps the count (okay-mlx 17c41af, stable); Weft's keep-alive logs a dead fork (f780670).

### The run reconnects to a fork that is gone (2026-12-14, weft de5a2da)
`Fork.guarded`: every chat request of a role on a forked child goes to the child's *present* endpoint; when the child does not
answer (a restart, a crash, a stop) the model is spawned again (a few minutes of tries, the gateway may be restarting), the
request repeated on the new port, the keep-alive does the same for an idle role. Tried for real: a probe leased a 0.8B child on
the next gateway, killed it with `kill -9`, asked again — `again on :61351 (was :61284)`, the answer came. A gateway with no room
(`507`, pressure 2: another session's 4B on :8093 and Qwen4) makes the first lease wait and log `[post] HTTP 507 ... again in` —
the run does not start until a child fits; the retries are the only symptom.

## all35: Qwen4-35B for every role, 2026-12-15 (after the program-grammar fix)

36 of 39 right (92%); Qwen4 CoT baseline 35/39, tuned agentic 37–38/39. 3 resumed from the first run (13 h of stuck
writers), 36 in ~3 h 50 min (08:23–12:18), with ORCH_PAR=2, n=2 early stop, twins in both paths.
Wrong: probing-L1 (hash table, expected 8, answered "1"), stoich-L2 (expected 46.17, answered 115.8), counting-L3
(out of tokens, 30294, five compute nodes, none finished). Two "out of steps" runs were right (projectile-L3 14933
tokens, stoich-L1 4847); heavy: counting-L1/L2 (11679/8879 tokens), trace-L1/L3.
Cause found on the way: ProgGrammar let a program writer run to the token limit (prose after a program parsed as
statements, comments unbounded, the stop masked after a last line without a newline) — fixed in okay-weft (3 commits,
0.1.0 republished). Before: 3 tasks in 2 h 10 min with 1500-token writers; after: simple tasks 50–120 s.
Next: probing-L1 and stoich-L2 are wrong answers from a finished program (look at the sources), counting-L3 is a
budget problem (a DP the writers cannot finish) — SPRINT items 4, 5, 10.

### The three wrong ones, fixed (2026-12-15, same day)
All three were writer defects, not the model's reading: (1) writers answered with a literal `answer = "7"` (probing-L1,
stoich-L2) — now refused and rewritten (Write.isLiteral) and the prompt says compute; (2) a limiting-reagent recipe
(stoich-L2 took one reagent's moles: 116 for 46.17); (3) writers stopped after `import itertools` (counting-L3: >half
of the writers' replies, 28950 tokens of retries) — the writer grammar now allows the stop only after `answer`/`print`
(ProgGrammar.startForWriter). Rerun of the three on stable 20261215-162532: 8 (300 s), 46.17 (305 s), 12836 (713 s) — all right.
Full rerun of all 39 on this version follows (runs/all35-b.*).

### all39 on the final version, 2026-12-15 evening: **38 of 39 (97%)**
Qwen4-35B for every role, stable 20261215-162532 (writer grammar `startForWriter`, literal answers refused, limiting-reagent
recipe), ORCH_PAR=2, n=2 early stop, twins; 17:43–20:38 = 2 h 55 min for 39 tasks (the first all35 run: 3 tasks in 2 h 10 min
before the fixes). Against Qwen4 CoT 35/39 and the tuned agentic 37–38/39: at the top of that range, with no tuning to the set.
Tokens a right task: 1704 on average (first run 2956). The one wrong: stoich-L3 (80.424, expected 21.39): the writers
wrote one-line formulas (`9 / 2.016 * 18.015`) without the limiting-reagent comparison and the vote took that cluster —
right in the first run, wrong here: variance, not a regression of the fixes; the recipe in the writer's prompt did not
hold on this sample. Heavy but right: counting-L1/L3 (2358/2450 s), beam-L1/L3, probing-L3.
Next: a verify step that compares the result to the problem's own constraint (here: the answer must not exceed the
reagent that runs out), or a recipe check "a limiting-reagent program must contain min(...)"; the slow right ones
(beam, counting) by trace.

### stoich after the last writer fixes (2026-12-15 night)
Two more writer defects found by sampling the gateway directly: (a) a bare `answer` ended a program (the stop now needs
`answer = ...` or `print`), (b) a limiting-reagent problem got a one-formula program with one reagent's moles — the user message now
carries the program's shape (moles, extent = min(moles/coefficient), product's moles, mass) when the problem says
limiting / runs out. stoich-L1/L2/L3 twice each on stable 20261215-212800: 6 of 6 right (68–712 s). With the first all39
run (38/39) and this, all 39 tasks have been answered right on the final version, though not in one run.
Open: the slow right ones (counting-L1/L3 ~2400 s, beam-L1/L3 ~1500–2300 s, probing-L3 1555 s) — by trace; n=8 on a fresh
prompt sometimes returns empty choices after the gateway was idle (seen 3 times, not twins: not reproduced in 15 later
calls; suspect the idle memory fit closing generations).

## hard36 — the agentic controller on the hard set (2026-12-16/17, Qwen4-35B everywhere, gateway with the speed fix)

tasks-hard.jsonl, 36 tasks (bridge, schedule, paths, knights, loan, excess × L1–L3 × 2): **33/36**.
Wrong: paths-L3-s11-1 (out of steps), knights-L1-s11-1 and knights-L1-s11-2 (answered, wrong; the generator's Count
statements). Tokens: right 5831 a task, wrong 8874. Out of steps but right: 8 tasks (schedule ×5, bridge-L3-s11-2,
loan-L3-s11-1). Wall time ~9 h for the set (decode 6–9 tok/s, prefill 2–5 min on 1–4k tokens while swap was 4.3 GB used).
This is the baseline for the loop of specs/loop.md (L5).

## loop36 — the loop of specs/loop.md on the hard set (2026-12-17, Qwen4-35B, same gateway)

tasks-hard.jsonl, 36 tasks: **36/36** (agentic baseline hard36: 33/36). Right answers cost 388 tokens a task on average
(agentic: 5831), 11–50 s a task (agentic: ~9 h for the set). The model only writes the MODEL of the task (JSON, validated);
the answer is an exact solver's (hashing, counting, knights, grid paths, scheduling, loan, reaction, circuit).
Caveat: validator and answer selection were tuned on these same tasks (first pass 34/36, then two validator bugs: digits
inside names, a stated 0/1). Not a clean held-out result; tasks1.jsonl (39) is the next check.

## loop39 — the loop on tasks1.jsonl (39 tasks, 2026-12-17): the honest number

Loop alone: **14/39** (agentic on the same set: 35/39). Right answers 642 tokens a task. The 9 EXACT answers (a solver
proved them): probing ×3, stoich ×3, counting ×3 — all right. The rest: classes with no solver (code trace, loops,
resistors, beam, amat, subnet, projectile, genetics, modular, assignment) go to the escape class `other` and a model check,
which is weak: answered-wrong 3 (trace-L1, projectile-L3, modular-L1), validator refusals for stated things the model could
not express (a percent '2%', a fraction '9/16', an IP address, units 'probability'/'integer'), diagnose exits.
Read: the loop is a fast exact path for the classes that have a solver (36/36 on the hard set's six classes, 9/9 on three
of tasks1's) — NOT a general solver. Each new class = a type + a solver + answer selection. The rest needs the agentic controller.
Hybrid (loop where a solver proved it, agentic for the rest): fb39 run, see below.

## hybrid39 — loop where a solver proved it, agentic for the rest (tasks1.jsonl, 2026-12-17)

**38/39** (the agentic controller alone: 38/39 on its last full run, 36/39 on its first; base-q4 35/39). 9 tasks answered by the exact
path (probing, stoich, counting: seconds each), 30 by the agentic fallback; the one wrong: assignment-L3-s7-1 (agentic, 1677 tokens).
Right answers 780 tokens a task. The gain is time and tokens on the covered classes, not accuracy on the rest: to widen it, add
a type + solver + answer selection per class (beam, resistors, amat, subnet, projectile, genetics, modular, assignment, code trace).

## new9 — the loop's exact classes assignment, subnet, modpow (2026-12-18, Qwen4-35B, gateway :8090)

From hybrid39's wrong and slow tasks: okay-weft 39bc8bf adds three classes with a type, a validator and an exact solver.
On their 9 tasks of tasks1.jsonl: **8 answered exactly, all right**, 57–244 tokens and 8–25 s each (hybrid39's agentic
fallback on the same 9: 51–862 s, up to 5812 tokens; subnet-L1 alone 862 s). assignment-L3 — hybrid39's one wrong
("pilot", which a fact forbids) — is "chef" now, proved. The ninth, assignment-L2-s7-1, the loop refuses: **the task is
ambiguous** — its 12 facts leave three assignments (Eli nurse in two, pilot in one); the key "nurse" was a coin the
agentic path won. The generator capped clues at 12 (`Tasks.assignment`); fixed to add clues until the solution is
unique. tasks1.jsonl stays as it is (the baselines were run on it); read assignment-L2 as ambiguous there.
With these, the exact path covers 17 of tasks1's 39 (probing, stoich, counting, subnet, modular, assignment).

## loop39b — the loop alone with typed data (2026-12-18, Qwen4-35B, gateway :8090, okay-weft 6f6c161)

Loop alone on tasks1 (no agentic fallback): **21/39** right (loop39: 14/39), 2 of them tasks the baseline missed (counting-L1, -L3).
Right answers 541 tokens a task. Still refused: beam-L1/L3, amat-L2/L3, genetics-L1, counting-L2 ("the prose states 2, the model
neither holds it nor lists it as unused" — a number the validator wants and the writer did not keep), resistors-L3, projectile-L3.
Next: loop39c on the one-tree code (okay-weft 365d3cc, with the other session's beam/projectile/memory-hierarchy/genetics).

## loop39c — the loop alone on the one-tree code (2026-12-18, Qwen4-35B, gateway :8090, okay-weft 365d3cc)

Loop alone on tasks1 (no agentic fallback): **33/39** right (loop39b 21/39, loop39 14/39), 3 of them tasks the baseline missed
(counting-L1, -L3 and one more). Right answers **176 tokens a task** (loop39b 541), wrong 730. The gain is the other session's
new exact classes (beam, projectile, memory-hierarchy, genetics, resistors) plus typed data; the writer's retries became patches.
The 6 not right: trace-L1/L2/L3 (code trace has no class yet; "the prose states 2/3 the model neither holds nor lists"; a patch
refused: `facts[0].value.v`), assignment-L2 (ambiguous task, see new9), and two more. Baseline-only tasks: 5.
Next: the hybrid (loop answers kept when proved, the rest to the agentic controller) over these 33, then the hard set.

## new15 — the loop on the new exact classes (2026-12-18, Qwen4-35B, gateway :8090, okay-weft 255345f)

tasks-new15.jsonl: resistors, beam, amat, projectile, genetics × L1–L3 (fresh seed). Loop alone, no grammar at the
gateway yet (it took grammars by name only): **14/15 right**, all by an exact solver, 78–322 tokens and 10–49 s a task
(right answers 162 tokens on average). The one not answered, amat-L1, was refused, not guessed: the writer put main
memory in `levels` and left `memory` null, then wrote "1 GB", then "0" — three tries, `memory: '0' should be a time (ns)`.
A required field written null or of the wrong dimension is what the grammar at the gateway now rules out (okay-weft
882031d, okay-mlx 44ffb94: `response_format {"type":"weft_grammar","name":"schema","kind":<the type as JSON>}`).
Next: the same sets with the grammar on (after promotion to :8090), against new15 and loop39c.

## loop36c / knights3 — the hard set on the one-tree code (2026-12-18, Qwen4-35B, okay-weft dfce42c, fix 4065a72)

loop36c: **33/36** right, 190 tokens a right task (loop36: 36/36, 388). The 3 misses had one cause, found by the hard set:
the knights solver returned names for a count asked as `Typed(Int)` (knights-L1 ×2 "no hypothesis", knights-L2-s11-2 wrong).
Fixed in 4065a72 (+ a test). Rerun of the three (knights3): **3/3 right**, 201–237 tokens, 32–39 s. So the hard set is 36/36 again,
at about half the tokens of loop36 (the exact classes answer without a model check).

## grammar at the gateway — new15g, loop39g, loop39h (2026-12-18, Qwen4-35B, gateway :8090)

The loop's every ask decodes under the grammar of its reply's type, sent in the request (okay-weft TyJson,
okay-mlx `schema`): the writer a model or a patch to it, the amendment a patch or no fault, hypotheses' `uses` the
model's places, checks and analyses their records.

| run | code | right | tokens a right answer |
|---|---|---|---|
| new15 (no grammar) | okay-weft 255345f | 14/15 | 162 |
| new15g | 62af26d | **15/15** | — |
| loop39c (no grammar) | 365d3cc | 33/39 | 176 |
| loop39g (answer before working) | 62af26d | 32/39 | 123 |
| loop39h (working first) | d9c4e71, okay-mlx c7e5e35 | **36/39** | 197 |

- new15g: amat-L1, refused in new15 (`memory` null), is right: a required field cannot be written null.
- loop39g lost trace and loops: the grammar fixes field order, `value` came before `reason`, so the model had to answer
  before it reasoned; it wrote junk (":reason", ":program") and the working after. With the working first (loop39h) all
  three trace tasks are right (loop39c: 1 of 3).
- loop39h's 3 not right are loops-L1..L3 (no class for a loop yet; L2 "answered" with an empty value, fixed in okay-weft
  0a6ef17). assignment-L2 is right but the task is ambiguous (new9): a coin.

## hybrid39c — the loop where a solver proved it, the agentic controller for the rest (2026-12-18/20, Qwen4-35B)

**39/39** on tasks1 (hybrid39: 38/39; base-q4 35/39). 32 tasks answered by the loop with an exact solver (loop39c), 7 by the agentic
fallback (hyb7: trace ×3, loops ×3, assignment-L2 — the last only because its key was a coin, see new9; this time the agentic
path got it). Right answers **315 tokens a task** (hybrid39: 780; agentic alone ≈ 5800). Caveats unchanged: tasks1 is the set the
solvers were tuned on; assignment-L2 is ambiguous; a held-out seed (s12) is the honest test of the classes.

## s12 — a held-out seed (2026-12-20, Qwen4-35B, 72 tasks: tasks1's areas + the hard areas, seed 12)

The first test on tasks the solvers were not tuned on. **Loop alone 47/72**; the loop answers 36 with a solver proof, the agentic
fallback (hybs12) takes the other 36. **Hybrid 67/72** (right 553 tokens a task). The classes generalise: knights, schedule, paths,
bridge, excess, stoich, subnet and the rest of the exact classes answered right on the new seed.
Five wrong: equilibrium-L3 (agentic, out of steps), groupby-L3 (agentic) and THREE the loop "proved": npv-L3, realrate-L2, realrate-L3
— the writer forced a net present value and a real (inflation-deflated) value into the `Loan` class, listed "inflation is 4% a
year" as unused ("handled outside the model"), and the loan solver returned a balance for a different question. A consistent
misreading that passes validation: spec 12's open question, seen. Two guards (okay-weft 18bbf4c): a loan answers a balance only
(the question must say balance/owe/outstanding/remaining/debt/left), and a percent of the task dropped as unused is refused unless
the reason is the answer's tolerance/format. Rerun of the three: s12fix3.
Also seen: units the validator does not know ("years", "today's money", "cm2") refuse right models of business/data/engineering
tasks; the classes for npv, real rate, elasticity, cagr, groupby/stats are the next to add.

s12fix3 (okay-weft 18bbf4c): npv-L3 ">1465", realrate-L2 "Cannot be determined from the model", realrate-L3 unreadable (unit "today's money" unknown).
None is a proved answer any more — all three are model-check or refused, so the hybrid sends them to the agentic fallback instead of
accepting a wrong number as proved. What the fallback gets on them is the next measurement (the right fix is classes for npv and the
real rate, which would answer them exactly).

## the class program, typed answers — loop39p, prog6, loop39q, loop39r (2026-12-20, Qwen4-35B, gateway :8090)

A task that states a program (trace: what it prints; loops: how often a statement runs) is the class `program`: the
model is that program in Weft's `Prog` (exact Python subset), one line an item, setting `answer`; running it is the
exact solver; its numbers are the prose's, read from the code without comments.

| run | okay-weft | right | tokens a right answer | what changed |
|---|---|---|---|---|
| loop39h | d9c4e71 | 36/39 | 197 | (before: grammar, working first) |
| loop39p | de7747d | 32/39 | 123 | `program`, the source as one string: written on one line, loop and `answer` inside a comment; numbers in comments refuted |
| prog6 | 9345fad | 6/6 trace+loops | 110–151 | one line an item, comments left out |
| loop39q | 9345fad | 36/39 | 136 | loops right; subnet-L2/L3 and genetics-L3 lost to model checks |
| loop39r | 0a4de3f | **38/39** | 164 | a hypothesis's value of the type asked (no ":dec 0.0563"); an address asked as a block takes the solver's |

- loop39r: every task of tasks1 but one right; trace and loops by running the program (110–151 tokens, before 650–1500
  and loops never right). The one refused, beam-L1, is the validator's: "2% tolerance" was held by `ask.relTolerance`
  but counted as dropped; fixed after the run (okay-weft, "the answer's tolerance the prose states is held by the ask").
- assignment-L2 is right in loop39r but the task is ambiguous (new9).

## fin24 — the closed-form classes (npv, real value, growth, eoq, breakeven, elasticity, stats, equilibrium) through the model (2026-12-20, s12)

First run: 0/24 — every task ended in an error: `Validate.consistent` had no case for the new classes (a MatchError; the writer's models
were right). Fixed (4c84552) and a sweep test now validates + solves one sample of every class. Second run: **23/24 right, 90 tokens a
task** (the tasks the hybrid sent to the agentic fallback at 553 tokens, and three of them it answered wrongly as "proved"). The 24th,
cagr-L1: "in percent" asked as `Pct` gave 700%; a rate asked as Pct is a percent value now (fix 58c174f+). Next: fin13, the same
eight areas on a fresh seed (13) — the s12 tasks were used to build the classes, s13 is the held-out test of them.

## fin13 — the closed-form classes on a fresh seed (2026-12-20, Qwen4-35B, seed 13, okay-weft 7afa303)

**24/24 right, 91 tokens a task**, no wrong answer. The eight areas (npv, real rate, cagr, eoq, breakeven, elasticity, stats,
equilibrium) were built from seed 12 and tested on seed 13, unseen: they generalise. (The templates of a generator vary the numbers,
not the phrasing, so this is a test of the numbers and of the writer, not of new wordings; a held-out set of other wording is open.)

## loop39s, s12b — tasks1 again, the held-out seed again (2026-12-20, Qwen4-35B, gateway :8090)

| run | okay-weft | set | right | tokens a right answer | was |
|---|---|---|---|---|---|
| loop39s | f92d637 | tasks1 (39) | 38/39 | 151 | loop39r 38/39 |
| s12b | 58c174f | s12 (72, held out) | **68/72** loop alone | 146 | loop-s12 47/72, hybrid 67/72 |

- loop39s: beam-L1 right (the tolerance fix); assignment-L2, the ambiguous task, had no hypothesis this time.
- s12b, the loop alone beats the earlier hybrid (loop + agentic fallback): trace and loops by the class `program`, npv,
  real value, cagr, elasticity, equilibrium, stats, eoq by the closed-form classes (5c4c231), pressure by the units
  as words (okay-calc cm2, years; a9f66c1). 22 tasks the loop gained, 1 lost (speed-L1).
- The four not right, three of them answered wrong as if proved:
  - cagr-L1 "700.048219%": a rate asked as Pct was shown ×100 twice; fixed in 7afa303 (after the run started).
  - speed-L1 "": class `other`, the hypothesis value was free text and came back empty, the model check held, so an
    empty answer ended as answered; fixed in 78ac5cc (a quantity asked is answered as a number; nothing is no answer).
  - groupby-L3 383 (key 293): the table read right; the hypothesis read "the region with the largest total" as the
    region with the largest total of C, and the model check agreed. A table has no exact solver: the answer is a
    model check (weaker), and this is its failure. Next: a table's hypothesis as a query program over its rows, run
    exactly, so the reading of the question is in code the check reads.
  - loops-L2: the program never set `answer` in 3 tries (refused, not wrong).

## s12b — the whole held-out seed again, with the new classes (2026-12-20, okay-weft 7afa303)

Loop alone **70/72** (s12 at 18bbf4c: 47/72), 145 tokens a right task. Hybrid (the agentic fallback for the 10 tasks the loop did not
prove) **70/72**, **303 tokens a task** (67/72, 553 before). The three tasks the loop had "proved" wrongly (npv-L3, realrate-L2/L3) are
exact now. Two wrong: amat-L1-s12-1 (agentic "8.9"; the loop's memory-hierarchy class did not prove it) and groupby-L3-s12-1 (agentic,
3662 tokens).

amat3 (okay-weft 3d181e9, memory field renamed memoryTime): amat-L1/L2/L3 answered 9 / 4.4 / 2.16 by the exact class, 89–105 tokens each
(amat-L1 first, 533 s waiting on a busy gateway). amat-L1's key is 9.0: right. s12 hybrid is 71/72 with it (groupby-L3 the one wrong).

## a table answered by queries — tq0 … tq8 (2026-12-21, Qwen4-35B, gateway :8090, beside other load)

The class `table` had no solver: its answer was a free guess passed by a model check (s12b groupby-L3: the wrong group
summed, "proved"). Now its hypotheses are QUERIES (okay-weft specs/loop.md §5.2): Prog programs over the rows, run
exactly. Set: tasks-tq.jsonl, 21 = s12's groupby/stats + speed-L1, cagr-L1, loops-L2 + 12 new groupby (seeds 21–24,
tasks-gb12.jsonl).

| run | okay-weft | right /21 | new groupby /12 | wrong but "proved" | what changed, what the run showed |
|---|---|---|---|---|---|
| tq0 | 78ac5cc | — | 9 | 2 | before queries: a free answer, a model check |
| tq1 | 6292bef | 8 | 0 | 0 | queries: every one failed — Prog had no `key=t.get`, no `defaultdict` |
| tq2 | 6a1a146 | 15 | 7 | 1 | Prog grouping; queries still failed on rows by name and `;` |
| tq4 | aae06d0 | 18 | 10 | 3 | Prog: a change inside a comprehension kept; rows as dicts too. All L3 misread, all "proved" |
| tq5 | 1cfae60 | 19 | 10 | 0 | two readings, the words choose between them; a check recounted the rows and refuted a right 0 |
| tq6 | 866c0d1 | 19 | 10 | 1 | the check sees code, not rows; it passed `max` over a dict's keys |
| tq7 | 6986154 | 17 | 8 | 0 | two readings by the grammar, each query twice; four refused over a second version that failed |
| tq8 | 431520b | **20** | **11** | **0** | a version that fails is no evidence; only two that run and differ refuse |

- tq8 against tq0 on the same 12: 11 right against 9, no wrong answer "proved" against 2, 453 tokens a right task
  (all 21) against 809.
- What each layer caught, seen once each: the question's reading (two readings, a comparison chooses: tq5 s12-L3 293
  right where tq4 "proved" 383); a bug in the code (two versions that run and differ); a check that recounts (it sees the
  code only). The one refused in tq8, groupby-L3-s21, is a refusal, not a wrong answer.
- The language grew to what the model writes: `key=t.get`, `defaultdict`, `Counter`, a change inside a comprehension or
  a function kept where the name lives, an unclosed bracket a parse error (it was an exception out of the parser).

## s14 — the typed loop against `agentic` on a fresh seed (2026-12-20/21, Qwen4-35B + Qwen3.5-4B coder, gateway :8090)

Seed 14 was seen by neither line (the loop was built on s12 and checked on s13, `agentic`'s fixes on the agentic7 failures).
`tasks-s14.jsonl` (72, one per area and level, `--per 1`), `tasks-s14sub.jsonl` (the 24 L3 tasks); `runs/s14.sh`, `runs/s14.log`.

| line | set | right | tokens a task | time |
|---|---|---|---|---|
| typed loop (okay-weft main) | all 72 | **68/72** | 149 | seconds to ~2 min a task |
| typed loop | the 24 L3 | **23/24** | ~150 | |
| `agentic` with the fixes (ORCH_PAR=3) | the 24 L3 | **22/24** | **6444** | up to 59 min a task (groupby-L3 3524 s) |

- The loop is as right as `agentic` or better, on ~43 times fewer tokens, and takes minutes where `agentic` takes hours.
- **The loop has no wrong answer on seed 14: its four misses are all refusals (empty answers)**, `agentic`'s two are wrong
  answers (`check` now prints each wrong task): subnet-L3 `0.0.0.0` (key 10.254.77.255) and equilibrium-L3 `141` (key 56.25).
  The loop's refusals: amat-L1 (the model's memory read as '0 GB', "not a number with a unit"), counting-L2 (the prose states
  a number the model neither holds nor refutes), groupby-L2 (no hypothesis), groupby-L3 (the refutation: the query filters to
  product A first, then the region; `agentic` answered it right, 478, after 3524 s). So the loop's refusals are the
  fallback's work (the hybrid), and a refusal costs a few hundred tokens where a wrong answer costs trust.
- One seed, one run each: a 1-task difference on 24 is no ranking. What the numbers do say is the cost: the same accuracy
  for ~2 orders of magnitude less compute, so `agentic` stays the fallback for tasks the loop refuses, not the main line.

## gb6 — the table class (groupby, seeds 12 and 13) (2026-12-21, Qwen4-35B, okay-weft e2e0967)

**6/6 right, 247 tokens a task** (groupby-L3-s12-1: 293 in 294 tokens; the agentic fallback had 3662 tokens and was wrong). With it the
s12 hybrid is **72/72** (loop alone 71/72 by the model: every task but the ones the agentic fallback takes; recount needed on the
whole set). The last task waited 1613 s on a busy gateway (the answer itself 295 tokens).

### s14, the loop's four refusals again (2026-12-21, final)

| the four tasks the loop refused | loop on main (e2e0967, after the fixes of the day) | `agentic` (coder = the same Qwen4) |
|---|---|---|
| amat-L1 | 6, right, 90 tokens | 6.000, right, 451 tokens |
| counting-L2 | 5023, right, 161 tokens | 5023, right, 5139 tokens (6103 s) |
| groupby-L2 | West, right, 249 tokens | West, right, 648 tokens |
| groupby-L3 | 478, right, 296 tokens | 478, right, 20906 tokens (3524 s) |

- **The loop now answers all four right (4/4), at 90-296 tokens each**: amat-L1 by the memory-hierarchy fix (the writer read the field
  `memory` as a size, '0 GB'; it is `memoryTime` now), groupby-L2/L3 by the table classes (a table answers: an aggregate, the
  group with the largest total, e2e0967). With these the loop on seed 14 is 72/72 with no wrong answer - but note that the fixes
  were made after seeing these four failures, so 68/72 (before) is the honest held-out number and 72/72 is a regression check
  of the fixes, not a new held-out result. Seed 15 would be the next held-out test.
- `agentic` with Qwen4 as its own coder (no second model) also gets all three it was given, at 1.5-30 times the tokens and
  45-100 minutes a task on a loaded machine (the times include waiting: the gateway had 7 generations queued, 17 GB in the
  memory compressor).
| tq9 | be89a84 | 20 | 11 | 1 | every hypothesis refuted → `again` before the diagnosis (not reached); s12-L3 misreading listed first, chosen, "proved" |
| tq10 | 74dc499 | **21** | **12** | **0** | the choice of reading asked twice, the order reversed: a choice that follows the order is none |

- tq10: every task of the set right, no refusal; `again` (§7) not needed by any task. The order check did not fire
  either: the reversed asks agreed, and the reading chosen was right each time (in tq9 the same task's choice followed
  the order). One run; the next measure is a second seed's groupby set, to see the choice hold.
- tq11 (okay-weft d572120, a new seed set: seeds 25–28, 12 groupby + 12 stats, tasks-gb25.jsonl): **24/24**, none
  refused, none wrong. Every groupby went through `table` (queries), every stats through its closed-form class. With
  tq10 (12/12 groupby) that is 24 of 24 groupby tasks right over two seed sets on the final code; `again` and the
  order check never fired.

## agent — the tasks through an agent (opencode + the weft-graph door, Qwen4, 2026-12-22)

Each task's prompt as it is to `opencode run` in one fixed directory (`Agent.scala`), the weft-graph door configured
and nothing said about it: the agent free to call `loop_solve` or answer itself. The 13 L2 tasks of tasks1.jsonl
(every area) beside plain CoT (base-q4.jsonl) and the loop alone (loop39h); the agent's reply read with its markdown
dropped, and its first line too (it answers first, then explains — the checker reads the last word). Raw:
runs/agent-q4.jsonl.

| task | plain CoT | loop alone | agent | agent called the loop | agent wall s | loop s |
|---|---|---|---|---|---|---|
| trace-L2-s7-1 | right | right | right | 0 | 121 | 0 |
| loops-L2-s7-1 | right | wrong | right | 0 | 110 | 0 |
| probing-L2-s7-1 | right | right | wrong | 0 | 54 | 0 |
| resistors-L2-s7-1 | right | right | wrong | 0 | 66 | 0 |
| beam-L2-s7-1 | right | right | right | 0 | 122 | 0 |
| amat-L2-s7-1 | right | right | right | 0 | 159 | 0 |
| subnet-L2-s7-1 | right | right | right | 0 | 47 | 0 |
| projectile-L2-s7-1 | right | right | right | 0 | 76 | 0 |
| stoich-L2-s7-1 | right | right | right | 0 | 126 | 0 |
| genetics-L2-s7-1 | right | right | right | 0 | 122 | 0 |
| modular-L2-s7-1 | right | right | wrong | 0 | 44 | 0 |
| counting-L2-s7-1 | wrong | right | right | 0 | 144 | 0 |
| assignment-L2-s7-1 | wrong | right | right | 2 | 813 | 503 |
| **total** | 11/13 | 12/13 | 10/13 | | | |

- **The agent calls the loop by itself almost never**: 1 task of 14 (assignment, twice: the first call gave the exact
  solver's "nurse", the second a model-check's "judge"; the agent kept nurse). On every number task it answered from
  its head.
- **Its misses are its own arithmetic**, short replies with no working: resistors "0.0187 A ≈ 32 mA" (18.2 mA),
  modular 2 (1), probing 9 (5); amat-L1-s12 (not in the table) 89 ns for 9. Plain CoT, asked to think and end with
  an answer, slips less (11/13); the loop alone 12/13.
- **Wall time**: 44–159 s a task without the loop (the system prompt warm: 12799 cached); with it 813 s, 503 s inside
  `loop_solve` (two calls).
- So through a general agent the loop helps only when it is called, and it is not: the door's description does not
  make the agent reach for it, and the agent's own answer is worse than plain CoT. Next (okay-weft SPRINT): a light
  agent that solves through the loop always, or a rule in the door's description when to call it, measured on the
  same 13.

## agent-light — the same tasks through okay-agent (a ~1.9k-token prompt, the same door; Qwen4, 2026-12-22)

`Agent.scala ... okay-agent`: `okay-agent --unattended` in a directory whose `.mcp.json` names the weft-graph door,
the prompt as it is. Its calls counted from its journal (`recount`: its stdout shows a long call's line not at all).
Raw: runs/agent-light-q4.jsonl.

| task | plain CoT | loop alone | agent | agent called the loop | agent wall s | loop s |
|---|---|---|---|---|---|---|
| trace-L2-s7-1 | right | right | right | 1 | 276 | - |
| loops-L2-s7-1 | right | wrong | right | 0 | 66 | - |
| probing-L2-s7-1 | right | right | right | 1 | 250 | - |
| resistors-L2-s7-1 | right | right | right | 0 | 44 | - |
| beam-L2-s7-1 | right | right | wrong | 1 | 101 | - |
| amat-L2-s7-1 | right | right | wrong | 1 | 226 | - |
| subnet-L2-s7-1 | right | right | right | 1 | 61 | - |
| projectile-L2-s7-1 | right | right | right | 1 | 116 | - |
| stoich-L2-s7-1 | right | right | right | 1 | 128 | - |
| genetics-L2-s7-1 | right | right | right | 1 | 170 | - |
| modular-L2-s7-1 | right | right | right | 0 | 32 | - |
| counting-L2-s7-1 | wrong | right | right | 0 | 32 | - |
| assignment-L2-s7-1 | wrong | right | right | 2 | 2047 | - |
| **total** | 11/13 | 12/13 | 11/13 | | | |

| front | right (13 L2) | called loop_solve by itself | wall a task (median) |
|---|---|---|---|
| opencode (13k-token prompt) | 10/13 | 1 of 14 | 121 s |
| okay-agent (1.9k) | 11/13 (12 in substance) | 10 of 14 | 116 s |
| plain CoT | 11/13 | - | - |
| the loop alone (loop39h) | 12/13 | - | - |

- **A short prompt makes the agent use the loop**: okay-agent called `loop_solve` on 10 of 14 tasks unasked, opencode
  on 1. Where the loop answered right (7 of the 10 tasks) the agent kept its answer every time.
- Its two misses: beam — right in substance (the loop gave metres, the agent converted to 0.5787 mm; its reply ends
  "(within 2% tolerance)", the checker reads the 2); amat L2 — the loop's answer was wrong this time (it was right in
  loop39h), and the agent added 1 + 0.6 + 1.6 = 4.8 on top.
- **Wall time did not fall**: the prompt is shorter, but the loop itself (plan and run on Qwen4) costs 60–250 s; the
  tasks it answered from its head took 32–66 s. assignment took 2047 s: the agent called `graph_solve` (the older
  orchestrator) and polled `graph_status` five times before the loop again.

## agent-door2 — the same tasks, the door listing the loop alone (okay-weft 0e93159, 2026-12-22)

The door now lists `loop_solve`/`loop_status` only (`graph_*` behind WEFT_DOOR_GRAPH=1) and says "call it first for
a number or a choice". The same tasks through both fronts. The machine was not quiet (swap 7.5 of 8 GB at the start,
another session's job): the wall times are an upper bound. Raw: runs/agent-door2-opencode.jsonl (its s12b line is
missing: the L2 table only), runs/agent-door2-okay-agent.jsonl.

okay-agent:

| task | plain CoT | loop alone | agent | agent called the loop | agent wall s | loop s |
|---|---|---|---|---|---|---|
| trace-L2-s7-1 | right | right | right | 1 | 69 | - |
| loops-L2-s7-1 | right | wrong | right | 1 | 65 | - |
| probing-L2-s7-1 | right | right | right | 0 | 150 | - |
| resistors-L2-s7-1 | right | right | right | 1 | 55 | - |
| beam-L2-s7-1 | right | right | right | 1 | 65 | - |
| amat-L2-s7-1 | right | right | right | 1 | 55 | - |
| subnet-L2-s7-1 | right | right | right | 1 | 22 | - |
| projectile-L2-s7-1 | right | right | right | 1 | 29 | - |
| stoich-L2-s7-1 | right | right | right | 1 | 60 | - |
| genetics-L2-s7-1 | right | right | right | 1 | 124 | - |
| modular-L2-s7-1 | right | right | right | 1 | 14 | - |
| counting-L2-s7-1 | wrong | right | right | 1 | 84 | - |
| assignment-L2-s7-1 | wrong | right | wrong | 1 | 128 | - |
| **total** | 11/13 | 12/13 | 12/13 | | | |

opencode:

| task | plain CoT | loop alone | agent | agent called the loop | agent wall s | loop s |
|---|---|---|---|---|---|---|
| trace-L2-s7-1 | right | right | wrong | 0 | 66 | 0 |
| loops-L2-s7-1 | right | wrong | right | 0 | 48 | 0 |
| probing-L2-s7-1 | right | right | right | 0 | 38 | 0 |
| resistors-L2-s7-1 | right | right | wrong | 0 | 26 | 0 |
| beam-L2-s7-1 | right | right | right | 0 | 83 | 0 |
| amat-L2-s7-1 | right | right | right | 0 | 84 | 0 |
| subnet-L2-s7-1 | right | right | right | 0 | 30 | 0 |
| projectile-L2-s7-1 | right | right | right | 0 | 68 | 0 |
| stoich-L2-s7-1 | right | right | right | 0 | 85 | 0 |
| genetics-L2-s7-1 | right | right | wrong | 0 | 108 | 0 |
| modular-L2-s7-1 | right | right | right | 0 | 27 | 0 |
| counting-L2-s7-1 | wrong | right | right | 0 | 145 | 0 |
| assignment-L2-s7-1 | wrong | right | wrong | 0 | 24 | 0 |
| **total** | 11/13 | 12/13 | 9/13 | | | |

| front, door | right (13 L2) | called loop_solve by itself | graph_solve calls | wall a task (median) |
|---|---|---|---|---|
| opencode, both listed | 10/13 | 1 of 14 | 0 | 121 s |
| opencode, the loop alone | 9/13 | 0 of 13 | 0 | 66 s |
| okay-agent, both listed | 11/13 (12 in substance) | 10 of 14 | 1 (2047 s lost) | 116 s |
| okay-agent, the loop alone | **12/13** | **13 of 14** | 0 | **65 s** |

- **okay-agent with the loop alone is the best front measured**: 12/13 (plain CoT 11, the loop alone 12), the loop
  called on 13 of 14 unasked, a task in about a minute. Its one miss: assignment — the loop refused (it could not
  prove an answer, state exited) and the agent then guessed, wrong.
- **opencode does not reach for the loop at all**: 0 of 13, the description changed nothing; it answers from its head
  (9/13). Its 13k-token system prompt (a coding agent's) outweighs one tool's description. For opencode the loop
  needs to be put in its way, not offered: an agent/mode of its own whose prompt says so, or the task sent to
  `loop_solve` by the client.
- An agent that gets a refusal should say so, not guess (assignment): the door's description says a refusal is "no
  guess", okay-agent guessed anyway.

## agent-solve — opencode with an agent of its own (agents/solve-opencode.json, 2026-12-22)

`Agent.scala ... opencode-solve`: `opencode run --agent solve`, the agent's prompt "a task with a number or a choice
goes to loop_solve first; report its answer as it came; a refusal is said, not answered" (opencode's tools still
listed: the prompt stays ~13k tokens). Raw: runs/agent-door2-opencode-solve.jsonl.

| task | plain CoT | loop alone | agent | agent called the loop | agent wall s | loop s |
|---|---|---|---|---|---|---|
| trace-L2-s7-1 | right | right | right | 2 | 493 | 55 |
| loops-L2-s7-1 | right | wrong | right | 2 | 206 | 88 |
| probing-L2-s7-1 | right | right | wrong | 1 | 255 | 37 |
| resistors-L2-s7-1 | right | right | right | 1 | 578 | 85 |
| beam-L2-s7-1 | right | right | right | 2 | 172 | 29 |
| amat-L2-s7-1 | right | right | right | 1 | 178 | 61 |
| subnet-L2-s7-1 | right | right | right | 2 | 132 | 26 |
| projectile-L2-s7-1 | right | right | right | 1 | 97 | 25 |
| stoich-L2-s7-1 | right | right | right | 3 | 70 | 13 |
| genetics-L2-s7-1 | right | right | right | 1 | 49 | 6 |
| modular-L2-s7-1 | right | right | right | 2 | 22 | 5 |
| counting-L2-s7-1 | wrong | right | right | 2 | 36 | 11 |
| assignment-L2-s7-1 | wrong | right | right | 1 | 143 | 52 |
| **total** | 11/13 | 12/13 | 12/13 | | | |

- **The loop called on 13 of 13, its answer right on 13 of 13**; the agent's text right 12/13 by the checker, 13/13
  in substance (probing: "5" on the line after a preamble sentence).
- Wall a task: median 143 s, of which the loop 5–88 s; the rest is opencode's own turns (2–3 a task, some reading
  files first). The front that puts the loop in the agent's way works; opencode's weight is the turns around it.

| front | right (13 L2), in substance | loop called by itself | wall median |
|---|---|---|---|
| opencode, default agent | 9/13 | 0 of 13 | 66 s |
| opencode, agent `solve` | **13/13** | **13 of 13** | 143 s |
| okay-agent | 12/13 | 13 of 14 | 65 s |

## composite — one model id for every agent (okay-weft `weft composite`, specs/composite.md, 2026-12-23)

`weft composite` on :8095 serves the model `okay/composite`: each agent turn routed by the model behind (Qwen4) —
needs the agent's tools? then a task with an exact answer? — `solve` runs the weft loop and answers the turn,
anything else goes to the gateway as it came. Each agent pointed at it with nothing else configured: opencode's
DEFAULT agent (provider `okay-composite`), okay-agent `--url` in a directory with no `.mcp.json`, Claude Code
(`ANTHROPIC_BASE_URL`), codex (a Responses provider on the command line). No door, no agent prompt, no tool of ours.
Raw: runs/composite{,2,3,4}-<front>.jsonl; runs/composite-matrix.sh. Right by the first line of the reply.

| round (router) | opencode | okay-agent | Claude Code | codex |
|---|---|---|---|---|
| 1 (one question) | 13/13 | 12/13 | 12/13 | 13/13 |
| 2 (two questions) | 12/13 | 12/13 | 13/13 | 11/13 |
| 3 (task `pass` asked again) | 12/13 | 13/13 | 12/13 | 13/13 |
| 4 (both asked again) | 12/13 | 12/13 | 12/13 | 13/13 |
| wall median, round 4 | 48 s | 36 s | 11 s | 11 s |

- Every miss is a task the router passed (the model behind answered it itself, wrong): `assignment` (a logic
  puzzle), `probing` and `loops` (code to trace by hand, read as "needs tools" on a loaded gateway). No answer of the
  loop was wrong. Round 4's router: 46 of 55 turns `solve`, 2 task-`pass`, 7 tools-`yes` (3 of them the coding checks).
- The same message came out of the router either way between runs (batched numerics under load, temperature 0): a
  question asked once more when it answers away from the loop cuts that, not to zero.
- Coding not hurt: "create fib.txt with the first 10 Fibonacci numbers" (Claude Code), "primes below 30 into
  primes.txt" (opencode), "squares of 1 to 5 into sq.txt" and "create hello.txt" (codex) all `pass`, the files right.
  The one-question router of round 1 sent the fib.txt message to the loop (a refusal): hence the tools question.
- Against the earlier fronts (agent-solve above): opencode's default agent 9/13 → 12–13/13 with nothing configured;
  Claude Code and codex are 4–13× faster than opencode, their prompt being cached and the loop answering the turn.
- The stable gateway was killed once (-9) between rounds 3 and 4, MLX peak 35.3 GB; launchd brought it back.
