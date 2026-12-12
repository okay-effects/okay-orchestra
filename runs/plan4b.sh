#!/bin/zsh
# plan phase only, 4B planner, main okay-mlx :8090: plan quality without execution
cd ~/work/my/okay-weft-bench
R=~/work/my/okay-orchestra/runs; M=mlx-community/Qwen3.5-4B-MLX-4bit
ORCH_PHASE=plan ORCH_PLANS=$R/plans-4b.jsonl ORCH_TRACE=- sbt -Dsbt.supershell=false \
  "graphJVM/runMain weft.graph.orchestrate http://127.0.0.1:8090 $M http://127.0.0.1:8090 $M /Users/sergiy/work/my/okay-orchestra/tasks1.jsonl $R/plan4b-out.jsonl 39" >> $R/plan4b.log 2>&1
echo "done: plan4b" >> $R/plan4b.log
