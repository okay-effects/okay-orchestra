#!/bin/zsh
# every 120 s: gateway :8090 footprint (total, untagged, GPU), MLX active, requests so far
R=~/work/my/okay-orchestra/runs
while true; do
  P=$(pgrep -f "okay-mlx serve 8090" | head -1); [ -z "$P" ] && { sleep 30; continue; }
  F=$(footprint -p $P 2>/dev/null)
  tot=$(echo "$F" | grep -m1 Footprint | sed 's/.*Footprint: //; s/ (.*//')
  unt=$(echo "$F" | grep -E "Untagged" | head -1 | awk '{print $1,$2}')
  gpu=$(echo "$F" | grep -E "IOAccelerator \(graphics\)" | head -1 | awk '{print $1,$2}')
  req=$(grep -c "POST /v1/chat" ~/.okay-mlx/serve.log)
  echo "$(date +%H:%M:%S) pid=$P total=[$tot] untagged=[$unt] gpu=[$gpu] posts=$req" >> $R/footprint.log
  sleep 120
done
