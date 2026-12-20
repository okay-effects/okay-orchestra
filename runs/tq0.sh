#!/bin/zsh
# the baseline: the 12 new groupby tasks before tables were answered by queries (okay-weft 78ac5cc); after tq1
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
until grep -q "^done: tq1" $R/tq1.log 2>/dev/null; do sleep 60; done
cd ~/work/my/okay-weft-prog && git checkout -q --detach 78ac5cc
echo "start: tq0 at $(git log --oneline -1)" >> $R/tq0.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks-gb12.jsonl $R/tq0-out.jsonl 12" >> $R/tq0.log 2>&1
echo "done: tq0" >> $R/tq0.log
