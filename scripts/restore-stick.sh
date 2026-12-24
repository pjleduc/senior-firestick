#!/bin/bash
# Undo setup-stick.sh: re-enable the packages it disabled, lift the protected-package locks, and put
# back the settings saved before its first run (the oldest state/<ip>/backup-*/), privacy ones included.
# Not undone: the new advertising ID, the FireFrame and Wi-Fi tile apps (uninstall them), FireFrame's options.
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

B=$(ls -d "$STATE"/backup-*/ 2>/dev/null | head -1)
if [ -z "$B" ]; then
  echo "No backup in $STATE: only animations and text size go back to Amazon's defaults"
  for k in window_animation_scale transition_animation_scale animator_duration_scale; do
    adb -s "$IP" shell settings put global "$k" 1.0
  done
  adb -s "$IP" shell settings put system font_scale 1.0
else
  echo "settings from $B"
  # Every setting setup-stick.sh writes, except advertising_id and FireFrame's accessibility service.
  for e in system/font_scale \
    global/com.amazon.tv.settings.featured_item_video_enabled global/com.amazon.tv.settings.featured_item_video_volume \
    global/window_animation_scale global/transition_animation_scale global/animator_duration_scale \
    global/heads_up_notifications_enabled global/device_name secure/bluetooth_name secure/high_text_contrast_enabled \
    secure/USAGE_METRICS_UPLOAD_ENABLED secure/pact_usage_collection_enabled secure/usage_metrics_marketing_enabled \
    secure/amz_limit_ad_tracking secure/limit_ad_tracking secure/non_amz_limit_ad_tracking \
    secure/alexa_wake_word_disabled secure/location_mode; do
    ns=${e%%/*}; k=${e#*/}; f=$B/settings-$ns.txt
    [ -s "$f" ] || { echo "  $f is missing or empty: $k left alone"; continue; }
    line=$(grep -m1 "^$k=" "$f"); v=${line#*=}
    if [ -z "$line" ] || [ "$v" = null ]; then adb -s "$IP" shell settings delete "$ns" "$k" >/dev/null
    else
      q=$(printf %s "$v" | sed "s/'/'\\\\''/g")   # names can hold spaces and apostrophes
      adb -s "$IP" shell "settings put $ns $k '$q'"
    fi
  done
fi
echo restored
