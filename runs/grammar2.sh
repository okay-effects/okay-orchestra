#!/bin/zsh
# tasks1 with the grammar, the working first (okay-weft d9c4e71, okay-mlx c7e5e35 on :8090)
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
cd ~/work/my/okay-weft-names && git fetch -q origin && git checkout -q --detach origin/main
echo "start: loop39h at $(git log --oneline -1)" >> $R/grammar2.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks1.jsonl $R/loop39h-out.jsonl 39" >> $R/grammar2.log 2>&1
echo "done: loop39h" >> $R/grammar2.log
