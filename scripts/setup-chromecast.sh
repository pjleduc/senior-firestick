#!/bin/bash
# Turn a Chromecast with Google TV into a simple, private TV for a senior. Safe to re-run.
#
#   scripts/setup-chromecast.sh <ip:port>            apply everything
#   scripts/setup-chromecast.sh <ip:port> --dry-run  print what it would change
#
# Before: turn on Wireless debugging and pair once with `adb pair` (see CLAUDE.md or README.md).
# Values: config/chromecast.conf, overridden by profile/profile.conf when present.
set -euo pipefail

DEV=${1:?usage: setup-chromecast.sh <ip:port> [--dry-run]}
DRY=${2:-}
ROOT=$(cd "$(dirname "$0")/.." && pwd)
. "$ROOT/config/chromecast.conf"
[ -f "$ROOT/profile/profile.conf" ] && . "$ROOT/profile/profile.conf"
. "$ROOT/scripts/lib-adb.sh"

APP=tv.seniorstick.home
APK=${APK:-$ROOT/home-app/build/seniorhome.apk}
GOOGLE_HOME="com.google.android.apps.tv.launcherx com.google.android.tungsten.setupwraith"

say "Connect $DEV"
connect || { echo "Not connected. Is Wireless debugging on? Its port changes at every restart." >&2; exit 1; }
[ -n "$(tv pm list packages --user 0 com.google.android.apps.tv.launcherx)" ] || { echo "This is not a Google TV device. For a Fire TV Stick use setup-stick.sh." >&2; exit 1; }
SERIAL=$(tv getprop ro.serialno)
echo "  $(tv getprop ro.product.model), Android $(tv getprop ro.build.version.release)"
STATE=$ROOT/state/chromecast-$SERIAL; LOG=$STATE/disabled-by-us.txt

say "Backup of current settings"
if [ "$DRY" = --dry-run ]; then echo "  would save to $STATE/original/"
elif [ -f "$STATE/original/complete" ]; then echo "  already saved in $STATE/original (first run)"
else
  mkdir -p "$STATE/original"
  for ns in global secure system; do tv settings list $ns > "$STATE/original/settings-$ns.txt"; done
  tv pm list packages --user 0 -d | sed 's/package://' > "$STATE/original/disabled.txt"
  tv cmd role get-role-holders android.app.role.HOME > "$STATE/original/home-role.txt"
  touch "$STATE/original/complete"; echo "  $STATE/original"
fi

say "Home screen app"
[ -f "$APK" ] || { echo "$APK is missing: download seniorhome.apk from the Releases page, or run home-app/scripts/build.sh" >&2; exit 1; }
if [ "$DRY" = --dry-run ]; then echo "  would install $APK"; else install_apk "$APK" $APP; fi
cfg(){ run_tv "content insert --uri content://$APP.config --bind '$1:s:$2'"; }
cfg dock "$DOCK"; cfg hide "$HIDE"; cfg auto "$AUTO_TILES"; cfg labels "$LABELS"; cfg clock "$CLOCK_SIZE"; cfg hours "$CLOCK"
cfg date "$SHOW_DATE"; cfg wifi "$WIFI_BUTTON"; cfg helper "$HELPER_BUTTONS"

say "Easier to read"
run_tv "settings put system font_scale $FONT_SCALE"
run_tv "settings put secure high_text_contrast_enabled $([ "$HIGH_CONTRAST_TEXT" = on ] && echo 1 || echo 0)"
for k in window_animation_scale transition_animation_scale animator_duration_scale; do run_tv "settings put global $k $ANIMATION_SCALE"; done
[ "$SCREENSAVER" = nature ] && run_tv "settings put secure screensaver_components $APP/.NatureDream"

say "Ads, tracking and unused extras (turned off, never uninstalled)"
PKGS="$(grep -v '^[[:space:]]*#' "$ROOT/config/google-packages.txt" | awk 'NF{print $1}') $DISABLE_EXTRA"
[ "$VOICE_SEARCH" = off ] && PKGS="$PKGS com.google.android.katniss"
PRESENT=$(tv pm list packages --user 0 -e | sed 's/^package://')
for p in $PKGS; do echo "$PRESENT" | grep -qx "$p" && disable "$p"; done

say "Home button"
if [ "$DRY" = --dry-run ]; then echo "  would turn off Google's home screen, press Home, and undo it if ours does not open"; else
  tv "cmd package set-home-activity $APP/.HomeActivity" >/dev/null
  for p in $GOOGLE_HOME; do [ -z "$(tv pm list packages --user 0 -d "$p")" ] && disable "$p"; done
  sleep 2; tv input keyevent KEYCODE_WAKEUP; tv input keyevent KEYCODE_HOME; sleep 5
  if tv "dumpsys window | grep mCurrentFocus" | grep -q "$APP/"; then echo "  OK: the Home button opens the new home screen"; else
    for p in $GOOGLE_HOME; do tv pm enable --user 0 "$p" >/dev/null; done
    echo "FAILED: the new home screen did not open, so Google's home screen was turned back on" >&2; exit 1
  fi
fi

if [ -x "$ROOT/profile/apps.sh" ]; then say "Profile apps"; export DEV DRY ROOT; "$ROOT/profile/apps.sh"; fi
say "Done. Undo any time: scripts/restore-chromecast.sh $DEV"
