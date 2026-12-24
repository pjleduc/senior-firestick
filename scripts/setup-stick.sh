#!/bin/bash
# Turn a Fire TV Stick into a simple, private TV for a senior. Safe to re-run.
#
#   scripts/setup-stick.sh <stick-ip>            apply everything
#   scripts/setup-stick.sh <stick-ip> --dry-run  print what it would change
#
# Before: Settings > My Fire TV > Developer Options > ADB debugging ON (press OK 7 times on
# My Fire TV > About > the stick's name if Developer Options is missing). Tick "Always allow" on the TV.
# Values: config/stick.conf, overridden by profile/profile.conf when present.
# Per-person extras (apps, sign-in notes) live in profile/ on that person's branch.
set -euo pipefail

IP=${1:?usage: setup-stick.sh <stick-ip> [--dry-run]}
case "$IP" in *:*) ;; *) IP=$IP:5555 ;; esac
DRY=${2:-}
ROOT=$(cd "$(dirname "$0")/.." && pwd)
CACHE=$ROOT/tmp/downloads; mkdir -p "$CACHE"
. "$ROOT/config/stick.conf"
[ -f "$ROOT/profile/profile.conf" ] && . "$ROOT/profile/profile.conf"

# FireFrame home screen (github.com/dyascj/FireFrame), pinned and checksum-verified 2026-12-19.
FF_URL=https://github.com/dyascj/FireFrame/releases/download/v1.4.0/fireframe-1.4.0.apk
FF_SHA=be806c7c0cefb158388d1223795ab4cd317737836d35d3a6a93dbab3794a45f7
FF=com.fireframe.home
FF_SVC=$FF/$FF.HomeService
# Keys from FireFrame's SettingsPages.java. update_check=off: no "update available" message on the
# home screen (re-running this script is how the pinned version gets updated). Dock order, folders and hidden apps can't be set this way.
FF_SET="update_check=off,clock=$CLOCK,clock_size=$CLOCK_SIZE,date=$SHOW_DATE,night=off,dock_size=$DOCK_SIZE,dock_fit=on,hud=on,amazon_block=on,labels=$LABELS,dock_style=$DOCK_STYLE,icons=$ICONS"

say(){ printf '\n== %s\n' "$*"; }
run(){ if [ "$DRY" = --dry-run ]; then echo "  would: $*" >&2; else "$@"; fi; }
tv(){ adb -s "$IP" shell "$@" </dev/null | tr -d '\r'; }
put(){ # the TV's shell parses the line again, so quote the value: names can hold spaces and apostrophes
  local q; q=$(printf %s "$3" | sed "s/'/'\\\\''/g")
  run adb -s "$IP" shell "settings put $1 $2 '$q'"
}
has(){ tv pm list packages "$1" | grep -qx "package:$1"; }
fetch(){ # fetch <url> <sha256> <file>  -> prints local path
  local f=$CACHE/$3
  [ -f "$f" ] || curl -fsSL -o "$f" "$1"
  echo "$2  $f" | shasum -a 256 -c - >/dev/null || { echo "CHECKSUM MISMATCH for $3, refusing to install" >&2; rm -f "$f"; exit 1; }
  echo "$f"
}
export IP DRY ROOT CACHE; export -f say run tv put has fetch

# REMOVE_AMAZON_APPS names -> packages, for debloat-stick.sh
EXTRA=""
for n in $REMOVE_AMAZON_APPS; do
  found=$(awk -v n="$n" '!/^[ \t]*#/ && NF && (n=="all" || $1==n) {print $2}' "$ROOT/config/optional-apps.txt")
  [ -n "$found" ] || { echo "Unknown name in REMOVE_AMAZON_APPS: $n (see config/optional-apps.txt)" >&2; exit 1; }
  EXTRA="$EXTRA $found"
done
EXTRA=$(echo $EXTRA); export EXTRA

say "Connect $IP"
adb connect "$IP" >/dev/null || true
for _ in $(seq 1 30); do [ "$(adb -s "$IP" get-state 2>/dev/null)" = device ] && break; echo "  waiting: tick \"Always allow\" on the TV"; sleep 3; done
[ "$(adb -s "$IP" get-state 2>/dev/null)" = device ] || { echo "Not connected. Is ADB debugging on?" >&2; exit 1; }
model=$(tv getprop ro.product.model); sdk=$(tv getprop ro.build.version.sdk)
echo "  $model, $(tv getprop ro.build.version.name), Android API $sdk"
[ "$sdk" -ge 28 ] || echo "  NOTE: tested on Fire OS 8 (API 30). Fire OS 6 is untested; prefer --dry-run first."

STATE=$ROOT/state/$(echo "$IP" | tr ':.' '__'); export STATE
say "Backup of current settings"
if [ "$DRY" = --dry-run ]; then echo "  would save to $STATE/backup-<date>/"; else
  B=$STATE/backup-$(date +%Y%m%d-%H%M); mkdir -p "$B"
  for ns in global secure system; do tv settings list $ns > "$B/settings-$ns.txt"; done
  tv pm list packages -d | sed 's/package://' > "$B/disabled.txt"
  echo "  $B"
fi

say "Debloat (Amazon ads, tracking, telemetry, demos; disable only)"
if [ "$DRY" = --dry-run ]; then echo "  would run scripts/debloat-stick.sh${EXTRA:+, also turning off: $EXTRA}"; else "$ROOT/scripts/debloat-stick.sh" "$IP"; fi

say "Easier to read"
put system font_scale "$FONT_SCALE"
put global com.amazon.tv.settings.featured_item_video_enabled 0   # no autoplaying trailers
put global com.amazon.tv.settings.featured_item_video_volume 0.0
for k in window_animation_scale transition_animation_scale animator_duration_scale; do put global $k "$ANIMATION_SCALE"; done
put global heads_up_notifications_enabled 0                      # no pop-ups over the show
put secure high_text_contrast_enabled "$([ "$HIGH_CONTRAST_TEXT" = on ] && echo 1 || echo 0)"
if [ -n "$DEVICE_NAME" ]; then put global device_name "$DEVICE_NAME"; put secure bluetooth_name "$DEVICE_NAME"; fi

say "Privacy"
put secure USAGE_METRICS_UPLOAD_ENABLED 0          # Device Usage Data
put secure pact_usage_collection_enabled 0         # Collect App Usage Data
put secure usage_metrics_marketing_enabled 0
put secure amz_limit_ad_tracking 1                 # Interest-based Ads off
put secure limit_ad_tracking 1
put secure non_amz_limit_ad_tracking 1
put secure advertising_id "$(uuidgen | tr 'A-Z' 'a-z')"   # fresh advertising ID
put secure alexa_wake_word_disabled 1
put secure location_mode 0

say "Wi-Fi tile (one press to Wi-Fi settings)"
if [ "$DRY" = --dry-run ]; then echo "  would build + install wifi-tile"; else
  "$ROOT/wifi-tile/scripts/build.sh" >/dev/null
  adb -s "$IP" install -r "$ROOT/wifi-tile/build/wifitile.apk" | tail -1
fi

if [ -x "$ROOT/profile/apps.sh" ]; then say "Profile apps"; "$ROOT/profile/apps.sh"; fi

say "FireFrame home screen"
if ! has $FF; then f=$(fetch "$FF_URL" "$FF_SHA" fireframe.apk); run adb -s "$IP" install "$f"; fi
cur=$(tv settings get secure enabled_accessibility_services)
case "$cur" in *"$FF_SVC"*) ;; ""|null) put secure enabled_accessibility_services "$FF_SVC" ;; *) put secure enabled_accessibility_services "$cur:$FF_SVC" ;; esac
put secure accessibility_enabled 1
run adb -s "$IP" shell appops set $FF REQUEST_INSTALL_PACKAGES allow
run adb -s "$IP" shell am start -W -n $FF/.MainActivity --es set "$FF_SET" >/dev/null
[ -n "$WEATHER_CITY" ] && run adb -s "$IP" shell am start -W -n $FF/.MainActivity --es weather_city "\"$WEATHER_CITY\"" >/dev/null
if [ -n "$WALLPAPER" ]; then
  case "$WALLPAPER" in /*) wp=$WALLPAPER ;; *) wp=$ROOT/$WALLPAPER ;; esac
  W=/data/local/tmp/fireframe-wallpaper.jpg
  run adb -s "$IP" push "$wp" $W >/dev/null
  run adb -s "$IP" shell chmod 644 $W
  run adb -s "$IP" shell am start -W -n $FF/.MainActivity --es from $W --es wallpaper custom >/dev/null
  sleep 2; run adb -s "$IP" shell rm -f $W
fi

echo
echo "Amazon can turn app usage collection and the Alexa wake word back on, even without a restart."
echo "Check Settings > Preferences > Privacy Settings on the TV: all three switches should read OFF."
say "Done. Finish with the remote: SETUP.md$([ -f "$ROOT/profile/SETUP.md" ] && echo ', then profile/SETUP.md')."
