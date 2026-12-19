#!/bin/bash
# ui.sh dump            -> visible texts with bounds/focus/checked
# ui.sh tap "<text>"    -> tap center of the first node whose text matches exactly
S=${S:?set S=<stick-ip>:5555}
dump(){ adb -s "$S" shell 'uiautomator dump /sdcard/ui.xml >/dev/null; cat /sdcard/ui.xml' 2>/dev/null | tr '>' '\n'; }
case "$1" in
  dump) dump | grep -o -E 'text="[^"]+"[^/]*(checked="[a-z]+")?[^/]*bounds="[^"]+"' | sed -E 's/ (resource-id|class|package|content-desc|checkable|clickable|enabled|focusable|scrollable|long-clickable|password|selected|index)="[^"]*"//g' ;;
  tap) b=$(dump | grep -F "text=\"$2\"" | head -1 | grep -o -E 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -o -E '[0-9]+' | tr '\n' ' ')
       [ -z "$b" ] && { echo "not found: $2"; exit 1; }
       set -- $b; x=$(( ($1+$3)/2 )); y=$(( ($2+$4)/2 )); adb -s "$S" shell input tap $x $y; echo "tapped $x,$y";;
esac
# ui.sh focus -> texts inside the focused node
if [ "$1" = focus ]; then
  X=$(dump); fb=$(echo "$X" | grep 'focused="true"' | tail -1 | grep -o -E 'bounds="[^"]+"' | grep -o -E '[0-9]+' | tr '\n' ' ')
  set -- $fb; echo "$X" | grep -o -E 'text="[^"]+"[^\n]*bounds="\[[0-9]+,[0-9]+\]' | while read -r l; do
    t=$(echo "$l" | grep -o -E 'text="[^"]+"'); xy=$(echo "$l" | grep -o -E 'bounds="\[[0-9]+,[0-9]+' | grep -o -E '[0-9]+' | tr '\n' ' ')
    set -- $fb $xy; [ "$5" -ge "$1" ] && [ "$5" -le "$3" ] && [ "$6" -ge "$2" ] && [ "$6" -le "$4" ] && echo "$t"; done
fi
