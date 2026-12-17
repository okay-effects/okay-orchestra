#!/bin/zsh
# all 39 tasks (tasks-fb39.jsonl), the self-choosing controller (agentic), EVERY role on Qwen4-35B, one gateway :8090 (no forks)
# run from a weft checkout at the released main (okay-weft-bench: git checkout --detach main first)
cd ~/work/my/okay-weft-bench
R=~/work/my/okay-orchestra/runs; T=/Users/sergiy/work/my/okay-orchestra/tasks-fb39.jsonl
S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
ORCH_SPAWN=0 ORCH_PAR=2 ORCH_TRACE=$R/fb39-trace.jsonl ORCH_SFT=$R/fb39-sft.jsonl ORCH_CODER="http://127.0.0.1:8090 $S" \
  sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.agentic http://127.0.0.1:8090 $S http://127.0.0.1:8090 $S $T $R/fb39-out.jsonl 30" >> $R/fb39.log 2>&1
echo "done: fb39" >> $R/fb39.log
