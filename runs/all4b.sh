#!/bin/zsh
# all 39 tasks (tasks1.jsonl), the self-choosing controller (agentic), EVERY role on Qwen3.5-4B, one gateway :8090 (no forks)
cd ~/work/my/okay-weft-bench
R=~/work/my/okay-orchestra/runs; T=/Users/sergiy/work/my/okay-orchestra/tasks1.jsonl
S=mlx-community/Qwen3.5-4B-MLX-4bit
ORCH_SPAWN=0 ORCH_PAR=4 ORCH_TRACE=$R/all4b-trace.jsonl ORCH_SFT=$R/all4b-sft.jsonl ORCH_CODER="http://127.0.0.1:8090 $S" \
  sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.agentic http://127.0.0.1:8090 $S http://127.0.0.1:8090 $S $T $R/all4b-out.jsonl 39" >> $R/all4b.log 2>&1
echo "done: all4b" >> $R/all4b.log
