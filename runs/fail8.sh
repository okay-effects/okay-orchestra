#!/bin/zsh
# the 10 tasks agentic7 got wrong, rerun on the fixed solver (fallback ties, assert, budget, think+verify rule)
cd ~/work/my/okay-weft-bench
R=~/work/my/okay-orchestra/runs; T=~/work/my/okay-orchestra/tasks-fail.jsonl
Q=mlx-community/Qwen4-35B-A3B-oQ4e-mtp; S=mlx-community/Qwen3.5-4B-MLX-4bit
ORCH_PAR=3 ORCH_TRACE=$R/fail8-trace.jsonl ORCH_SFT=$R/fail8-sft.jsonl ORCH_CODER="http://127.0.0.1:8090 $S" \
  sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.agentic http://127.0.0.1:8090 $S http://127.0.0.1:8090 $Q $T $R/fail8-out.jsonl 10" >> $R/fail8.log 2>&1
echo "done: fail8" >> $R/fail8.log
