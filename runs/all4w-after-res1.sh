#!/bin/zsh
# serialize: wait for res1 (pid given) to end, then resume the 39-task all4w run (resumable: finished tasks are skipped)
while kill -0 $1 2>/dev/null; do sleep 20; done
echo "res1 ended; resuming all4w" >> ~/work/my/okay-orchestra/runs/all4w.log
exec ~/work/my/okay-orchestra/runs/all4w.sh
