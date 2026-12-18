#!/bin/zsh
# the loop on the 15 tasks of the new exact classes (resistors, beam, amat, projectile, genetics), on main with the
# tree, the patch language and the patched retries; waits for loop39b to finish (one run at a time on the gateway)
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
until grep -q "^done: loop39b" $R/loop39b.log; do sleep 30; done
cd ~/work/my/okay-weft-bench && git fetch -q origin && git checkout -q --detach origin/main
echo "start: new15 at $(git log --oneline -1)" >> $R/new15.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks-new15.jsonl $R/new15-out.jsonl 15" >> $R/new15.log 2>&1
echo "done: new15" >> $R/new15.log
