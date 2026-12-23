#!/bin/zsh
# the composite model (okay-weft specs/composite.md) through four agents, the 13 L2 tasks, one after another
cd ~/work/my/okay-orchestra
export PATH=$HOME/.opencode/bin:$PATH
for pair in "opencode okay-composite/okay/composite" "okay-agent-plain okay/composite" \
    "claude okay/composite" "codex okay/composite"; do
  front=${pair%% *}; model=${pair#* }
  echo "== $front $(date +%T)"
  scala-cli run Agent.scala Tasks.scala Hard.scala --server=false --main-class agent -- \
    tasks1.jsonl runs/composite${ROUND:-}-$front.jsonl L2 $model $front
done
echo "== done $(date +%T)"
