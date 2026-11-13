#!/usr/bin/env bash
# Runs the command it is given and, beside it, prints memory, swap, disk and the three largest
# processes every 30 seconds. The lines go into the step's live log, which is all that is left to
# read when a runner stops answering.
set -uo pipefail

monitor() {
  while sleep 30; do
    mem=$(free -m | awk '/Mem:/{printf "used=%sMB avail=%sMB", $3, $7} /Swap:/{printf " swap=%sMB", $3}')
    disk=$(df -h / | awk 'NR==2{print "disk=" $5}')
    top=$(ps -eo rss,comm --sort=-rss | sed -n 2,4p | awk '{printf "%s:%dMB ", $2, $1/1024}')
    echo "[mon] $(date -u +%T) ${mem} ${disk} ${top}"
  done
}

monitor &
monitor_pid=$!
trap 'kill "${monitor_pid}" 2>/dev/null' EXIT

"$@"
