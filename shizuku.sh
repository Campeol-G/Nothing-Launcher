#!/bin/bash
# Starts Shizuku over ADB.
#
# The Shizuku server dies on every device reboot, and the Nothing Launcher's
# recents screen depends on it. The usual path (the "Shizuku tools" app, with a
# start.sh) is out of circulation; the way that is left is to run the binary of the
# installed Shizuku itself, which lives in its native folder and starts the server
# with app_process.
#
# Usage: ./shizuku.sh [device_serial]
set -e

PKG=moe.shizuku.privileged.api

# Picks the device. With no argument, the single connected USB device is used:
# wireless debugging shows up twice in the list, with the same device on two
# transports, and adb refuses to run without -s in that case.
SERIAL="$1"
if [ -z "$SERIAL" ]; then
  SERIAL=$(adb devices -l | awk '$2=="device"{print $1}' | grep -v '^adb-' | head -1)
  [ -z "$SERIAL" ] && { echo "ERROR: no USB device connected" >&2; exit 1; }
fi
ADB=(adb -s "$SERIAL")

# The apk path: pm path is the clean way. On devices with Secure Folder, pm path
# without --user fails, so dumpsys is the fallback.
APK=$("${ADB[@]}" shell pm path "$PKG" 2>/dev/null | tr -d '\r' | sed -n 's/^package://p' | head -1)
[ -z "$APK" ] && APK=$("${ADB[@]}" shell dumpsys package "$PKG" 2>/dev/null | tr -d '\r' | sed -n 's/.*codePath=//p' | head -1)
[ -z "$APK" ] && { echo "ERROR: Shizuku is not installed ($PKG)" >&2; exit 1; }

# The starter binary, in the app's native folder.
LIBDIR=$("${ADB[@]}" shell dumpsys package "$PKG" 2>/dev/null | tr -d '\r' | sed -n 's/.*\(legacyNativeLibraryDir\|nativeLibraryDir\)=//p' | head -1)
LIB=$("${ADB[@]}" shell "ls $LIBDIR/*/libshizuku.so 2>/dev/null" | tr -d '\r' | head -1)

# If the app kept the libs inside the apk instead of extracting them, take it from
# there and push it to /data/local/tmp.
if [ -z "$LIB" ]; then
  echo "native lib not extracted; taking it from the apk"
  TMP=$(mktemp -d)
  trap 'rm -rf "$TMP"' EXIT
  "${ADB[@]}" pull "$APK" "$TMP/shizuku.apk" >/dev/null
  ABI=$("${ADB[@]}" shell getprop ro.product.cpu.abi | tr -d '\r')
  unzip -o -q "$TMP/shizuku.apk" "lib/$ABI/libshizuku.so" -d "$TMP"
  "${ADB[@]}" push "$TMP/lib/$ABI/libshizuku.so" /data/local/tmp/libshizuku.so >/dev/null
  "${ADB[@]}" shell chmod 755 /data/local/tmp/libshizuku.so
  LIB=/data/local/tmp/libshizuku.so
fi

echo "starter: $LIB"
echo "apk:     $APK"
echo "command: adb shell \"$LIB --apk=$APK\""

"${ADB[@]}" shell "$LIB --apk=$APK"

sleep 1
if "${ADB[@]}" shell ps -A 2>/dev/null | grep -q shizuku_server; then
  echo "Shizuku is up"
else
  echo "ERROR: the Shizuku server did not start" >&2
  exit 1
fi
