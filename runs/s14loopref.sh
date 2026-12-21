#!/bin/zsh
# the four tasks the loop refused on seed 14, again on the main that has the memory-hierarchy fix (d3d8057) and what followed
R=~/work/my/okay-orchestra/runs; T=~/work/my/okay-orchestra; Q=mlx-community/Qwen4-35B-A3B-oQ4e-mtp
cd ~/work/my/okay-weft-prog && git fetch -q origin && git checkout -q --detach origin/main
echo "start: loop again at $(git log --oneline -1)" >> $R/s14loopref.log
sbt -Dsbt.supershell=false "graphJVM/runMain weft.graph.loop.looprun http://127.0.0.1:8090 $Q $T/tasks-s14loopref.jsonl $R/s14loopref-out.jsonl 4" >> $R/s14loopref.log 2>&1
echo "done: s14loopref" >> $R/s14loopref.log
