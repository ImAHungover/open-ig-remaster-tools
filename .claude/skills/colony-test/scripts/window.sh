#!/bin/sh
# Opens and closes colony test windows without touching anybody else's.
#   window.sh open          prints the mark of the new window
#   window.sh close MARK    closes only the window with that mark
#   window.sh list          all windows; "no mark" = opened by the player, leave it alone
cd "$(dirname "$0")/../../../.." || exit 1
case "$1" in
open)
    mark="claude-$(date +%s)-$$"
    log="${TMPDIR:-/tmp}/$mark.log"
    nohup sh open-ig/gradlew -p colony-test run -q "-Pmark=$mark" > "$log" 2>&1 &
    n=0
    until pgrep -f -- "-Dmark=$mark " > /dev/null; do
        n=$((n + 1)); [ $n -gt 60 ] && { echo "did not start:"; cat "$log"; exit 1; }
        sleep 1
    done
    sleep 8 # loading takes a few seconds, and faults in shaders or pictures show only then
    pgrep -f -- "-Dmark=$mark " > /dev/null || { echo "stopped while loading:"; cat "$log"; exit 1; }
    echo "$mark"
    ;;
close)
    case "$2" in claude-*-*) ;; *) echo "which mark? see: window.sh list"; exit 1 ;; esac
    pid=$(pgrep -f -- "-Dmark=$2 ") || { echo "no window with mark $2"; exit 1; }
    kill "$pid" && echo "closed $2"
    ;;
list)
    ps -axo pid=,etime=,command= | grep -E 'bin/java .*ColonyTest( shots)?$' | while read -r pid time command; do
        case "$command" in *-Dmark=*) mark=${command#*-Dmark=}; mark=${mark%% *} ;; *) mark="no mark" ;; esac
        echo "$pid  open for $time  $mark  $(footprint "$pid" 2>/dev/null | sed -n 's/.*phys_footprint: //p')"
    done
    ;;
*) sed -n '2,5p' "$0"; exit 1 ;;
esac
