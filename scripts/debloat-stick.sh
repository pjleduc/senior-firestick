#!/bin/bash
# Disable Amazon's ad, tracking, telemetry and demo packages. Disable only, never uninstall.
# Lists: config/packages.txt, protected.txt, never-disable.txt (based on humblemuzzu/dumbtv,
# tested on the Fire TV Stick 4K Max). Undo: scripts/restore-stick.sh <stick-ip>.
#   scripts/debloat-stick.sh <stick-ip>
# EXTRA="pkg pkg" adds packages (setup-stick.sh fills it from REMOVE_AMAZON_APPS).
IP=${1:-${IP:?usage: debloat-stick.sh <stick-ip>}}; case "$IP" in *:*) ;; *) IP=$IP:5555 ;; esac
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; C=$ROOT/config
STATE=${STATE:-$ROOT/state/$(echo "$IP" | tr ':.' '__')}; mkdir -p "$STATE"
LOG=$STATE/disabled-by-us.txt
list(){ grep -v '^\s*#' "$1" | awk '{print $1}' | grep -v '^$'; }

PRESENT=$(adb -s "$IP" shell pm list packages | tr -d '\r' | sed 's/^package://')
NEVER=$(list "$C/never-disable.txt")

for p in $(list "$C/packages.txt") ${EXTRA:-}; do
  echo "$NEVER" | grep -qx "$p" && { echo "skip (never-disable) $p"; continue; }
  echo "$PRESENT" | grep -qx "$p" || { echo "absent $p"; continue; }
  out=$(adb -s "$IP" shell pm disable-user --user 0 "$p" 2>&1 | tr -d '\r')
  case "$out" in
    *"new state: disabled-user"*) echo "disabled $p"; grep -qx "$p" "$LOG" 2>/dev/null || echo "$p" >> "$LOG";;
    *protected*) echo "PROTECTED $p (add it to config/protected.txt)";;
    *) echo "?? $p: $out";;
  esac
done

# Protected packages: no background running, no background data.
for p in $(list "$C/protected.txt"); do
  echo "$PRESENT" | grep -qx "$p" || continue
  uid=$(adb -s "$IP" shell "dumpsys package $p | grep -m1 userId=" | tr -d '\r' | sed 's/.*userId=\([0-9]*\).*/\1/')
  adb -s "$IP" shell cmd appops set "$p" RUN_ANY_IN_BACKGROUND ignore >/dev/null 2>&1
  [ -n "$uid" ] && adb -s "$IP" shell cmd netpolicy add restrict-background-blacklist "$uid" >/dev/null 2>&1
  echo "locked $p uid=$uid"
done
