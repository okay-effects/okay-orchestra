#!/bin/zsh
# the loop with the grammar at the gateway (okay-weft schema, okay-mlx 44ffb94 on :8090): new15 and tasks1, after
# loop36c (one run at a time on the gateway); from its own worktree (okay-weft-bench is loop36c's)
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
until grep -q "^done: loop36c" $R/loop36c.log; do sleep 30; done
cd ~/work/my/okay-weft-names && git fetch -q origin && git checkout -q --detach origin/main
echo "start: new15g at $(git log --oneline -1)" >> $R/grammar.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks-new15.jsonl $R/new15g-out.jsonl 15" >> $R/grammar.log 2>&1
echo "done: new15g" >> $R/grammar.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks1.jsonl $R/loop39g-out.jsonl 39" >> $R/grammar.log 2>&1
echo "done: loop39g" >> $R/grammar.log
