#!/bin/zsh
# the fresh seed 14, both lines on the same tasks: the typed loop on all 72, then agentic (with its fixes) on the 24 of tasks-s14sub
R=~/work/my/okay-orchestra/runs; T=~/work/my/okay-orchestra
Q=mlx-community/Qwen4-35B-A3B-oQ4e-mtp; S=mlx-community/Qwen3.5-4B-MLX-4bit
cd ~/work/my/okay-weft-prog && git fetch -q origin && git checkout -q --detach origin/main
echo "start: loop at $(git log --oneline -1)" >> $R/s14.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $Q $T/tasks-s14.jsonl $R/s14-loop-out.jsonl 72" >> $R/s14.log 2>&1
echo "done: s14 loop" >> $R/s14.log
cd ~/work/my/okay-weft-bench && git fetch -q origin && git checkout -q --detach origin/main
echo "start: agentic at $(git log --oneline -1)" >> $R/s14.log
ORCH_PAR=3 ORCH_TRACE=$R/s14-agentic-trace.jsonl ORCH_CODER="http://127.0.0.1:8090 $S" \
  sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.agentic http://127.0.0.1:8090 $S http://127.0.0.1:8090 $Q $T/tasks-s14sub.jsonl $R/s14-agentic-out.jsonl 24" >> $R/s14.log 2>&1
echo "done: s14 agentic" >> $R/s14.log
