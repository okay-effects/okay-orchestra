#!/bin/zsh
# tables by queries on a new seed set (25–28, groupby+stats); beside other load
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
cd ~/work/my/okay-weft-prog && git fetch -q origin && git checkout -q --detach origin/main
echo "start: tq11 at $(git log --oneline -1)" >> $R/tq11.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks-gb25.jsonl $R/tq11-out.jsonl 24" >> $R/tq11.log 2>&1
echo "done: tq11" >> $R/tq11.log
