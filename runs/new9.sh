#!/bin/zsh
# the loop with the classes assignment, subnet, modpow on their 9 tasks of tasks1.jsonl, Qwen4-35B, gateway :8090
cd ~/work/my/okay-weft-bench && git fetch -q origin && git checkout -q --detach origin/main
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks-new9.jsonl $R/new9-out.jsonl 9" >> $R/new9.log 2>&1
echo "done: new9" >> $R/new9.log
