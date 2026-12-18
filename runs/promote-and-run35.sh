#!/bin/zsh
# wait until nothing runs on :8090 for 90 s in a row, promote next -> stable, then the full 35B benchmark
quiet=0
while [ $quiet -lt 9 ]; do
  r=$(curl -s -m5 localhost:8090/admin/status | grep -o '"running":[0-9]*' | head -1 | cut -d: -f2)
  if [ "$r" = "0" ]; then quiet=$((quiet+1)); else quiet=0; fi
  sleep 10
done
echo "$(date +%T) quiet: promoting" >> promote35.log
(cd ~/work/my/okay-mlx-rel && scripts/channels.sh promote) >> promote35.log 2>&1
sleep 20
curl -s -m5 localhost:8090/admin/status | head -c 120 >> promote35.log; echo >> promote35.log
cd ~/work/my/okay-weft-bench && git checkout -q --detach main
cd $OLDPWD 2>/dev/null
echo "$(date +%T) starting all35" >> ~/work/my/okay-orchestra/runs/promote35.log
~/work/my/okay-orchestra/runs/all35.sh
