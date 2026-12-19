#!/bin/bash
# Undo debloat-stick.sh: re-enable what it disabled, lift the protected-package locks,
# reset animations. Settings changed by setup-stick.sh are in state/<ip>/backup-*/.
#   scripts/restore-stick.sh <stick-ip>
IP=${1:?usage: restore-stick.sh <stick-ip>}; case "$IP" in *:*) ;; *) IP=$IP:5555 ;; esac
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; C=$ROOT/config
STATE=$ROOT/state/$(echo "$IP" | tr ':.' '__')
list(){ grep -v '^\s*#' "$1" | awk '{print $1}' | grep -v '^$'; }
for p in $(cat "$STATE/disabled-by-us.txt" 2>/dev/null); do
  adb -s "$IP" shell pm enable "$p" | tr -d '\r'
done
for p in $(list "$C/protected.txt"); do
  uid=$(adb -s "$IP" shell "dumpsys package $p | grep -m1 userId=" | tr -d '\r' | sed 's/.*userId=\([0-9]*\).*/\1/')
  adb -s "$IP" shell cmd appops set "$p" RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1
  [ -n "$uid" ] && adb -s "$IP" shell cmd netpolicy remove restrict-background-blacklist "$uid" >/dev/null 2>&1
done
for k in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb -s "$IP" shell settings put global "$k" 1.0
done
echo restored
