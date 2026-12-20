#!/bin/zsh
# tables answered by queries (okay-weft 6292bef) + the s12b misses; waits for an idle gateway
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
idle=0
while [ $idle -lt 2 ]; do
  n=$(curl -s -m 5 http://127.0.0.1:8090/admin/status | jq '.running + .waiting' 2>/dev/null)
  if [ "$n" = "0" ]; then idle=$((idle+1)); else idle=0; fi; sleep 30
done
cd ~/work/my/okay-weft-prog && git fetch -q origin && git checkout -q --detach origin/main
echo "start: tq1 at $(git log --oneline -1)" >> $R/tq1.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks-tq.jsonl $R/tq1-out.jsonl 21" >> $R/tq1.log 2>&1
echo "done: tq1" >> $R/tq1.log
