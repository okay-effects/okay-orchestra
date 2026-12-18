#!/bin/zsh
# all 39 tasks (tasks-mem8.jsonl), the self-choosing controller (agentic), EVERY role on Qwen4-35B, one gateway :8090 (no forks)
# memory breakdown run (8 tasks, every 5th of tasks1) on okay-mlx stable 20261216-080106-7e28297 (exact state bytes)
# run from a weft checkout at the released main (okay-weft-bench: git checkout --detach main first)
cd ~/work/my/okay-weft-bench
R=~/work/my/okay-orchestra/runs; T=/Users/sergiy/work/my/okay-orchestra/tasks-mem8.jsonl
S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
ORCH_SPAWN=0 ORCH_PAR=2 ORCH_TRACE=$R/mem8-trace.jsonl ORCH_SFT=$R/mem8-sft.jsonl ORCH_CODER="http://127.0.0.1:8090 $S" \
  sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.agentic http://127.0.0.1:8090 $S http://127.0.0.1:8090 $S $T $R/mem8-out.jsonl 8" >> $R/mem8.log 2>&1
echo "done: mem8" >> $R/mem8.log
