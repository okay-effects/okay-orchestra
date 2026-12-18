#!/bin/zsh
# all 39 tasks (tasks1.jsonl), the self-choosing controller (agentic), EVERY role on Qwen4-35B, one gateway :8090 (no forks)
# rerun on okay-mlx stable 20261215-194033-6d13fb0 (Qwen4 on 64 hot experts); baseline: all35 run 17:43-20:38 on 32
# run from a weft checkout at the released main (okay-weft-bench: git checkout --detach main first)
cd ~/work/my/okay-weft-bench
R=~/work/my/okay-orchestra/runs; T=/Users/sergiy/work/my/okay-orchestra/tasks1.jsonl
S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
ORCH_SPAWN=0 ORCH_PAR=2 ORCH_TRACE=$R/all35h64-trace.jsonl ORCH_SFT=$R/all35h64-sft.jsonl ORCH_CODER="http://127.0.0.1:8090 $S" \
  sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.agentic http://127.0.0.1:8090 $S http://127.0.0.1:8090 $S $T $R/all35h64-out.jsonl 39" >> $R/all35h64.log 2>&1
echo "done: all35h64" >> $R/all35h64.log
