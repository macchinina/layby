#!/usr/bin/env bash
# Start-up check on a real Android system (emulator): install the APK, open Layby's screens, and fail if it
# closes. Added after 3.1.2, which compiled fine but closed at start on every phone.
set -u
APK=$(ls Layby-*.apk | head -1)
PKG=app.layby
echo "Installing $APK"
adb install -r -g "$APK" || exit 1
adb logcat -c
fail=0
check() {
  local what="$1"
  sleep 12
  if ! adb shell pidof "$PKG" >/dev/null; then echo "::error::Layby is not running after opening $what"; fail=1; fi
  if adb logcat -d -b crash | grep -q "$PKG"; then echo "::error::Layby crashed after opening $what"; fail=1; fi
}
# The phone app, as a person opens it from the launcher.
adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null
check "the launcher icon"
# Every exported activity with a launcher entry (Layby and Layby TV), then a second cold start.
for a in $(adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER "$PKG" | grep "$PKG/" | tr -d '\r'); do
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$a" >/dev/null
  check "$a"
done
adb shell am force-stop "$PKG"
adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null
check "a second start"
echo "---- crash log ----"; adb logcat -d -b crash | tail -60
echo "---- Layby log ----"; adb logcat -d | grep -iE "layby|AndroidRuntime" | tail -80
if [ $fail -ne 0 ]; then exit 1; fi
echo "Layby starts and stays open."
