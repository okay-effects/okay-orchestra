#!/bin/zsh
# the 10 tasks agentic7 got wrong, rerun on the fixed solver (fallback ties, assert, budget, think+verify rule)
cd ~/work/my/okay-weft-bench
R=~/work/my/okay-orchestra/runs; T=~/work/my/okay-orchestra/tasks-fail4.jsonl
Q=mlx-community/Qwen4-35B-A3B-oQ4e-mtp; S=mlx-community/Qwen3.5-4B-MLX-4bit
ORCH_PAR=4 ORCH_TRACE=$R/fail4-trace.jsonl ORCH_SFT=$R/fail4-sft.jsonl ORCH_CODER="http://127.0.0.1:8090 $S" \
  sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.agentic http://127.0.0.1:8090 $S http://127.0.0.1:8090 $Q $T $R/fail4-out.jsonl 10" >> $R/fail4.log 2>&1
echo "done: fail4" >> $R/fail4.log
