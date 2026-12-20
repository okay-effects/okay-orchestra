#!/bin/zsh
# the held-out seed s12 again on main after the grammar + program class; runs after loop39s
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
until grep -q "^done: loop39s" $R/loop39s.log 2>/dev/null; do sleep 60; done
cd ~/work/my/okay-weft-prog && git fetch -q origin && git checkout -q --detach origin/main
echo "start: s12b at $(git log --oneline -1)" >> $R/s12b.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks-s12.jsonl $R/s12b-out.jsonl 72" >> $R/s12b.log 2>&1
echo "done: s12b" >> $R/s12b.log
