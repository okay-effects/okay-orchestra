#!/bin/zsh
# single-model Qwen4 (planner + executors) through the main okay-mlx :8090, chunks of 13, trace + SFT kept for diagnosis
cd ~/work/my/okay-weft-bench
R=~/work/my/okay-orchestra/runs; T=~/work/my/okay-orchestra/tasks1.jsonl
M=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
for n in 13 26 39; do
  echo "run chunk $n" >> $R/ab4.log
  ORCH_TRACE=$R/ab4-trace.jsonl ORCH_SFT=$R/ab4-sft.jsonl sbt -Dsbt.supershell=false \
    "graphJVM/runMain weft.graph.orchestrate http://127.0.0.1:8090 $M http://127.0.0.1:8090 $M $T $R/ab4-out.jsonl $n" >> $R/ab4.log 2>&1
done
echo "done: ab4" >> $R/ab4.log
