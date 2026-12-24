#!/bin/bash
# Restart the stick, then check that the home screen came back by itself and the packages are still off.
# Refuses while an app is open, because someone may be watching; --force restarts anyway.
#   scripts/check-restart.sh <stick-ip> [--force]
IP=${1:?usage: check-restart.sh <stick-ip> [--force]}; case "$IP" in *:*) ;; *) IP=$IP:5555 ;; esac
DEV=$IP; ROOT="$(cd "$(dirname "$0")/.." && pwd)"
. "$ROOT/scripts/lib-adb.sh"
FF=com.fireframe.home
LOG=$ROOT/state/$(echo "$IP" | tr ':.' '__')/disabled-by-us.txt
quick(){ limit 8 adb -s "$DEV" shell "$@" 2>/dev/null | tr -d '\r'; }
uptime_s(){ quick cat /proc/uptime | cut -d. -f1 | grep -E '^[0-9]+$'; }

connect || { echo "Not connected. Is ADB debugging on?" >&2; exit 1; }
focus=$(tv "dumpsys window | grep mCurrentFocus | head -1") || exit 1
case "$focus" in *"$FF"*) ;; *) [ "${2:-}" = --force ] || { echo "Something else is on screen:$focus"; echo "Press Home first, or add --force." >&2; exit 1; } ;; esac
before=$(uptime_s); [ -n "$before" ] || { echo "Could not read the stick's uptime" >&2; exit 1; }

echo "Restarting..."
start=$SECONDS; limit 10 adb -s "$DEV" reboot
up=
while [ $((SECONDS - start)) -lt 180 ]; do
  sleep 4; limit 4 adb disconnect "$DEV" >/dev/null 2>&1; limit 6 adb connect "$DEV" >/dev/null 2>&1
  now=$(uptime_s)
  # A smaller uptime proves it restarted: right after the command, the old session still answers.
  [ -n "$now" ] && { [ "$now" -lt "$before" ] || [ "$now" -lt $((SECONDS - start)) ]; } && [ "$(quick getprop sys.boot_completed)" = 1 ] && { up=1; break; }
done
[ -n "$up" ] || { echo "FAIL: not back after 3 minutes. Look at the TV." >&2; exit 1; }
echo "ok: back after $((SECONDS - start)) s"

bad=0; home=
for _ in $(seq 1 10); do
  # The log still shows it if someone has already opened an app.
  quick "dumpsys window | grep mCurrentFocus; logcat -d -b events | grep wm_set_resumed_activity" | grep -q "$FF/" && { home=1; break; }
  sleep 3
done
if [ -n "$home" ]; then echo "ok: the home screen came back by itself"; else echo "FAIL: FireFrame did not open"; bad=1; fi

if [ -s "$LOG" ]; then
  off=$(tv pm list packages -d | sed 's/^package://'); on=
  for p in $(cat "$LOG"); do printf '%s\n' "$off" | grep -qx "$p" || on="$on $p"; done
  if [ -z "$on" ]; then echo "ok: $(wc -l < "$LOG" | tr -d ' ') packages still off"; else echo "FAIL: back on:$on"; bad=1; fi
else echo "note: no list of disabled packages for $IP, not checked"; fi

[ "$(tv settings get secure pact_usage_collection_enabled)" = 0 ] || echo "note: Amazon turned app usage collection back on"
[ "$(tv settings get secure alexa_wake_word_disabled)" = 1 ] || echo "note: Amazon turned the Alexa wake word setting back on"
echo "On the TV, check Settings > Preferences > Privacy Settings, and press Home on the real remote."
exit $bad
