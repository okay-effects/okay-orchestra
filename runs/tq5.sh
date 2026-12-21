#!/bin/zsh
# tables: readings in twos, chosen by the words; beside other load
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
cd ~/work/my/okay-weft-prog && git fetch -q origin && git checkout -q --detach origin/main
echo "start: tq5 at $(git log --oneline -1)" >> $R/tq5.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks-tq.jsonl $R/tq5-out.jsonl 21" >> $R/tq5.log 2>&1
echo "done: tq5" >> $R/tq5.log
