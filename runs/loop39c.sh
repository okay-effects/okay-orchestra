#!/bin/zsh
# the loop of specs/loop.md on all 36 hard tasks, Qwen4-35B, gateway :8090
cd ~/work/my/okay-weft-bench && git fetch -q origin && git checkout -q --detach origin/main
R=~/work/my/okay-orchestra/runs; S=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $S /Users/sergiy/work/my/okay-orchestra/tasks1.jsonl $R/loop39c-out.jsonl 39" >> $R/loop39c.log 2>&1
echo "done: loop39c" >> $R/loop39c.log
