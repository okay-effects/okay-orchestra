#!/bin/zsh
# tables answered by queries (okay-weft 6292bef) + the s12b misses; runs beside other load
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
cd ~/work/my/okay-weft-prog && git fetch -q origin && git checkout -q --detach origin/main
echo "start: tq1 at $(git log --oneline -1)" >> $R/tq1.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks-tq.jsonl $R/tq1-out.jsonl 21" >> $R/tq1.log 2>&1
echo "done: tq1" >> $R/tq1.log
