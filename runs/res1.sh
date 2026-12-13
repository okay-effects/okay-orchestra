#!/bin/zsh
# the 10 tasks agentic7 got wrong, rerun on the fixed solver (fallback ties, assert, budget, think+verify rule)
# 2026-12-13: all roles on the 4B, no forks, no Qwen4 (owner decision); one run at a time on :8090
cd ~/work/my/okay-weft-bench
R=~/work/my/okay-orchestra/runs; T=~/work/my/okay-orchestra/tasks-one-r.jsonl
S=mlx-community/Qwen3.5-4B-MLX-4bit
ORCH_SPAWN=0 ORCH_PAR=4 ORCH_TRACE=$R/res1-trace.jsonl ORCH_SFT=$R/res1-sft.jsonl ORCH_CODER="http://127.0.0.1:8090 $S" \
  sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.agentic http://127.0.0.1:8090 $S http://127.0.0.1:8090 $S $T $R/res1-out.jsonl 10" >> $R/res1.log 2>&1
echo "done: res1" >> $R/res1.log
