#!/bin/zsh
# the class program, one line an item (okay-weft 9345fad+): its 6 tasks, then tasks1; waits for an idle gateway
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
idle=0
while [ $idle -lt 2 ]; do
  n=$(curl -s -m 5 http://127.0.0.1:8090/admin/status | jq '.running + .waiting' 2>/dev/null)
  if [ "$n" = "0" ]; then idle=$((idle+1)); else idle=0; fi; sleep 30
done
cd ~/work/my/okay-weft-prog && git fetch -q origin && git checkout -q --detach origin/main
echo "start: prog6 at $(git log --oneline -1)" >> $R/program2.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks-prog6.jsonl $R/prog6-out.jsonl 6" >> $R/program2.log 2>&1
echo "done: prog6" >> $R/program2.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks1.jsonl $R/loop39q-out.jsonl 39" >> $R/program2.log 2>&1
echo "done: loop39q" >> $R/program2.log
