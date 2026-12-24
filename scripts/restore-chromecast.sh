#!/bin/bash
# Undo setup-chromecast.sh: turn everything back on, put back the settings saved before the first run,
# give the Home button back to Google TV and remove the home app. Apps you installed stay.
#   scripts/restore-chromecast.sh <ip:port>
set -euo pipefail
DEV=${1:?usage: restore-chromecast.sh <ip:port>}
ROOT=$(cd "$(dirname "$0")/.." && pwd); . "$ROOT/scripts/lib-adb.sh"
connect || { echo "Not connected" >&2; exit 1; }
STATE=$ROOT/state/chromecast-$(tv getprop ro.serialno); O=$STATE/original
[ -f "$O/complete" ] || { echo "No saved state for this TV in $STATE" >&2; exit 1; }
say "Turn packages back on"
while read -r p; do [ -n "$p" ] && tv "pm enable --user 0 $p" | sed 's/^/  /'; done < "$STATE/disabled-by-us.txt"
say "Settings"
put_back(){ local v; v=$(sed -n "s/^$2=//p" "$O/settings-$1.txt" | head -1)
  if [ -z "$v" ] || [ "$v" = null ]; then tv "settings delete $1 $2" >/dev/null; else tv "settings put $1 $2 '$v'"; fi; echo "  $2 = ${v:-(unset)}"; }
put_back system font_scale; put_back secure high_text_contrast_enabled; put_back secure screensaver_components
for k in window_animation_scale transition_animation_scale animator_duration_scale; do put_back global $k; done
say "Home button"
h=$(head -1 "$O/home-role.txt"); tv "cmd role add-role-holder android.app.role.HOME ${h:-com.google.android.apps.tv.launcherx}"
tv "pm uninstall tv.seniorstick.home || true"; tv input keyevent KEYCODE_HOME
mv "$STATE/disabled-by-us.txt" "$STATE/disabled-by-us.restored.txt"; echo "restored"
