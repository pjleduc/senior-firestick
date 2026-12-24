# Shared by the Chromecast scripts. Needs DEV=<ip:port>. Every call has a time limit and reconnects,
# because weak Wi-Fi makes plain adb hang forever.
limit(){ perl -e 'alarm shift; exec @ARGV or exit 127' "$@" </dev/null; }
say(){ printf '\n== %s\n' "$*"; }
reconnect(){ limit 10 adb disconnect "$DEV" >/dev/null 2>&1 || true; sleep 1; limit 20 adb connect "$DEV" >/dev/null 2>&1 || true; }
connect(){ local i; for i in 1 2 3; do limit 20 adb connect "$DEV" >/dev/null 2>&1 || true
  [ "$(limit 10 adb -s "$DEV" get-state 2>/dev/null)" = device ] && return 0; reconnect; done; return 1; }
# tv <command>: run on the TV. The end marker tells a finished command from a dropped connection.
# A dropped command is repeated, so only pass commands that are safe to run twice.
tv(){ local i o; for i in 1 2 3 4 5; do
    o=$(limit 40 adb -s "$DEV" shell "$*
echo __done__" 2>&1 | tr -d '\r') || true
    case "$o" in *__done__*) printf '%s\n' "$o" | sed '/^__done__$/d'; return 0;; esac
    reconnect; done
  echo "The TV stopped answering: $*" >&2; return 1; }
run_tv(){ if [ "${DRY:-}" = --dry-run ]; then echo "  would: $*"; else tv "$*"; fi; }
disable(){ # disable <package>, recorded for restore
  if [ "${DRY:-}" = --dry-run ]; then echo "  would turn off $1"; return; fi
  tv "pm disable-user --user 0 $1" >/dev/null
  if tv pm list packages --user 0 -d "$1" | grep -qx "package:$1"; then echo "  off: $1"; grep -qx "$1" "$LOG" 2>/dev/null || echo "$1" >> "$LOG"
  else echo "  could not turn off $1"; fi; }
push(){ # push <file> <remote>: 256 KB pieces, each retried, then a checksum
  local d f ok i; d=$(mktemp -d); split -b 256k -a 3 "$1" "$d/p."
  tv "rm -rf $2.d; mkdir -p $2.d" >/dev/null
  for f in "$d"/p.*; do ok=; for i in 1 2 3 4 5 6 7 8 9 10; do limit 10 adb -s "$DEV" push "$f" "$2.d/$(basename "$f")" >/dev/null 2>&1 && { ok=1; break; }; reconnect; done
    [ -n "$ok" ] || { rm -rf "$d"; echo "The connection is too weak to send $1" >&2; return 1; }; done
  rm -rf "$d"; tv "[ -d $2.d ] && cat $2.d/p.* > $2; rm -rf $2.d; true" >/dev/null
  [ "$(tv sha256sum "$2" | cut -d' ' -f1)" = "$(shasum -a 256 "$1" | cut -d' ' -f1)" ] || { echo "$1 arrived damaged; run again" >&2; return 1; }; }
install_apk(){ # install_apk <file> <package>
  local r=/data/local/tmp/install-$2.apk o i; push "$1" "$r"
  # Runs on the TV by itself, so a dropped connection cannot interrupt it.
  tv "[ -f $r.log ] || (nohup pm install -r $r > $r.log 2>&1 &)"
  for i in $(seq 1 40); do sleep 3; o=$(tv cat "$r.log"); case "$o" in *Success*|*Failure*|*Error*|*xception*) break;; esac
    [ "$i" = 5 ] && echo "  still installing: if the TV shows a Play Protect message, someone must answer it with the remote"; done
  tv "rm -f $r $r.log"; case "$o" in *Success*) echo "  installed $2";; *) echo "Install of $2 failed: $o" >&2; return 1;; esac; }
