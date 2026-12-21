#!/bin/zsh
# the three tasks the loop refused on seed 14 through agentic, the coder the SAME Qwen4 (no second model: the machine has no room for it)
R=~/work/my/okay-orchestra/runs; T=~/work/my/okay-orchestra
Q=mlx-community/Qwen4-35B-A3B-oQ4e-mtp; S=mlx-community/Qwen3.5-4B-MLX-4bit
cd ~/work/my/okay-weft-bench && git fetch -q origin && git checkout -q --detach origin/main
echo "start: s14ref at $(git log --oneline -1)" >> $R/s14ref.log
ORCH_PAR=3 ORCH_TRACE=$R/s14ref-trace.jsonl ORCH_CODER="http://127.0.0.1:8090 $Q" \
  sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.agentic http://127.0.0.1:8090 $S http://127.0.0.1:8090 $Q $T/tasks-s14ref.jsonl $R/s14ref-out.jsonl 3" >> $R/s14ref.log 2>&1
echo "done: s14ref" >> $R/s14ref.log
