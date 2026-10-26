#!/bin/bash
# Screenshots of the Nothing Launcher's screens, three per color.
#
# The color lives in SharedPreferences (color_combo). The sed runs inside the
# device, through a script pushed with adb push: passing the command with nested
# quotes through adb shell does not survive three shell levels.
#
# The app is stopped before the change: it reads the preference at startup and
# would not learn about the change midway. The script prints the color it wrote, and
# we check it -- a screenshot with the wrong color is worse than no screenshot.
set -e

cd "$(dirname "$0")"
PKG=com.minimal.launcher
OUT="images"
COLORS="${*:-1 2 3 4 6 9 10 11}"
CONSULA="gmb"   # missing digits: opens Gmail, and shows the rest that was left out

mkdir -p "$OUT"
adb push /tmp/opencode/setcolor.sh /data/local/tmp/setcolor.sh >/dev/null

wake() {
  local mode="$1"
  adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
  adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
  # 11 (OLED Black) is only black at night: during the day the app itself swaps it
  # for off-white, which is the same color as 10. The two would be the same file.
  if [ "$mode" = "night" ]; then
    adb shell cmd uimode night yes >/dev/null 2>&1 || true
  else
    adb shell cmd uimode night no >/dev/null 2>&1 || true
  fi
  sleep 1
}

set_color() {
  local n="$1" written
  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  written=$(adb shell "run-as $PKG sh /data/local/tmp/setcolor.sh $n" 2>/dev/null | tr -d '\r' | tail -1)
  local expected=$((n - 1))
  if [ "$written" != "$expected" ]; then
    echo "ERROR: color $n did not save (expected index $expected, got '$written')" >&2
    exit 1
  fi
}

shoot() {
  adb exec-out screencap -p > "$OUT/$1"
  echo "  $1 ($(wc -c < "$OUT/$1") bytes)"
}

for n in $COLORS; do
  mode="day"
  [ "$n" = "11" ] && mode="night"
  echo "color $n ($mode)"
  wake "$mode"
  set_color "$n"

  # Home
  adb shell am start -W -n "$PKG/.HomeActivity" >/dev/null 2>&1 || true
  sleep 5
  shoot "homescreen$n.png"

  # Search, with the text typed: an empty search screen does not say what it does.
  # It cannot be opened with `am start`: SearchActivity is not exported, and the
  # shell cannot start it. The upward drag, that same one, is the real path.
  adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
  sleep 3
  adb shell input swipe 300 1800 300 1100 300 >/dev/null 2>&1 || true
  sleep 4
  adb shell input text "$CONSULA" >/dev/null 2>&1 || true
  sleep 4
  shoot "searchScreen$n.png"
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  sleep 2

  # Recent apps
  adb shell am start -W -n "$PKG/.recents.RecentAppsActivity" >/dev/null 2>&1 || true
  sleep 6
  shoot "activitScreen$n.png"
done

# Leaves it on the factory default, so the device does not stay on a random color.
wake day
set_color 11
echo "done"
