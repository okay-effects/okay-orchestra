#!/bin/zsh
# opencode's front again, once the matrix is done (its first pass did not start: 0 s, empty replies)
cd ~/work/my/okay-orchestra
export PATH=$HOME/.opencode/bin:$PATH

echo "== opencode $(date +%T)"
scala-cli run Agent.scala Tasks.scala Hard.scala --server=false --main-class agent -- \
  tasks1.jsonl runs/composite-opencode.jsonl L2 okay-composite/okay/composite opencode
echo "== done again $(date +%T)"
