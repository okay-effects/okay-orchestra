#!/bin/zsh
# tables by queries after the Prog grouping fix; beside other load
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
cd ~/work/my/okay-weft-prog && git fetch -q origin && git checkout -q --detach origin/main
echo "start: tq3 at $(git log --oneline -1)" >> $R/tq3.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks-tq6.jsonl $R/tq3-out.jsonl 6" >> $R/tq3.log 2>&1
echo "done: tq3" >> $R/tq3.log
