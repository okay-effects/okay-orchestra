#!/bin/zsh
# all 39 tasks (tasks-hard.jsonl), the self-choosing controller (agentic), EVERY role on Qwen4-35B, one gateway :8090 (no forks)
# run from a weft checkout at the released main (okay-weft-bench: git checkout --detach main first)
cd ~/work/my/okay-weft-bench
R=~/work/my/okay-orchestra/runs; T=/Users/sergiy/work/my/okay-orchestra/tasks-hard.jsonl
S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
ORCH_SPAWN=0 ORCH_PAR=2 ORCH_TRACE=$R/hard36-trace.jsonl ORCH_SFT=$R/hard36-sft.jsonl ORCH_CODER="http://127.0.0.1:8090 $S" \
  sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.agentic http://127.0.0.1:8090 $S http://127.0.0.1:8090 $S $T $R/hard36-out.jsonl 36" >> $R/hard36.log 2>&1
echo "done: hard36" >> $R/hard36.log
