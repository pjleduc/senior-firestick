#!/bin/bash
# Show how long each app was on screen in the past year, to decide which ones to keep. Changes nothing.
#   scripts/app-usage.sh <stick-ip>
#   scripts/app-usage.sh --file <saved "dumpsys usagestats" output>
# The TV's clock is wrong for a moment at boot, so some dates are too: future ones show as "date unreliable".
A=${1:?usage: app-usage.sh <stick-ip>}
if [ "$A" = --file ]; then
  usage=$(cat "${2:?file}") || exit 1; apps=""
else
  case "$A" in *:*) DEV=$A ;; *) DEV=$A:5555 ;; esac
  . "$(cd "$(dirname "$0")" && pwd)/lib-adb.sh"
  connect || { echo "Not connected. Is ADB debugging on?" >&2; exit 1; }
  usage=$(tv dumpsys usagestats) || exit 1
  # Only apps with an icon on the TV.
  apps=$(tv "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER" | sed -n 's|^ *\([^ /]*\)/.*|\1|p' | sort -u | tr '\n' ' ')
  [ -n "$apps" ] || { echo "Could not list the TV's apps" >&2; exit 1; }
fi
out=$(printf '%s\n' "$usage" | awk -v now="$(date '+%Y-%m-%d %H:%M:%S')" -v apps="$apps" '
  BEGIN { n = split(apps, a, " "); for (i = 1; i <= n; i++) want[a[i]] = 1 }
  /In-memory [a-z]+ stats/ { yearly = /In-memory yearly stats/ }
  yearly && match($0, /package=[^ ]+/) {
    p = substr($0, RSTART + 8, RLENGTH - 8)
    if (n && !(p in want)) next
    if (!match($0, /totalTimeUsed="[^"]*"/)) next
    k = split(substr($0, RSTART + 15, RLENGTH - 16), t, ":"); s = 0
    for (i = 1; i <= k; i++) s = s * 60 + t[i]
    last = match($0, /lastTimeUsed="[^"]*"/) ? substr($0, RSTART + 14, RLENGTH - 15) : ""
    if (!(p in sec) || s > sec[p]) { sec[p] = s; when[p] = last }
  }
  END {
    for (p in want) if (!(p in sec)) sec[p] = 0
    for (p in sec) {
      d = when[p] > now ? "date unreliable" : substr(when[p], 1, 10)
      if (sec[p] < 60) { if (n) printf "0\t%-45s not used\n", p }
      else printf "%d\t%-45s %3d h %02d min   %s\n", sec[p], p, sec[p] / 3600, (sec[p] % 3600) / 60, d
    }
  }' | sort -rn | cut -f2-)
[ -n "$out" ] || { echo "No usage records found" >&2; exit 1; }
printf '%s\n' "$out"
