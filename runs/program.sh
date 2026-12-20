#!/bin/zsh
# tasks1 with the class program (okay-weft de7747d+), grammar at :8090; waits for the gateway to be idle a minute
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
idle=0
while [ $idle -lt 2 ]; do
  n=$(curl -s -m 5 http://127.0.0.1:8090/admin/status | jq '.running + .waiting' 2>/dev/null)
  if [ "$n" = "0" ]; then idle=$((idle+1)); else idle=0; fi; sleep 30
done
cd ~/work/my/okay-weft-prog && git fetch -q origin && git checkout -q --detach origin/main
echo "start: loop39p at $(git log --oneline -1)" >> $R/program.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks1.jsonl $R/loop39p-out.jsonl 39" >> $R/program.log 2>&1
echo "done: loop39p" >> $R/program.log
