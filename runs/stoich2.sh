#!/bin/zsh
cd ~/work/my/okay-orchestra/runs
for i in 1 2; do
  rm -f stoich-out.jsonl
  ./stoich.sh
  grep "^\[error\] \[" stoich.log | tail -3 | sed "s/^/run$i /" >> stoich-all.log
  mv stoich.log stoich.run$i.log
done
echo "done: stoich2" >> stoich-all.log
