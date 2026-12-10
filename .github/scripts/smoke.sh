#!/usr/bin/env bash
# Start-up check on a real Android system (emulator): install the APK, open Layby's screens, and fail if it
# closes. Added after 3.1.2, which compiled fine but closed at start on every phone.
# Every adb call has a time limit, so a stuck command fails the check instead of hanging the build.
set -u
APK=$(ls Layby-*.apk | head -1)
PKG=app.layby
a() { timeout 90 adb "$@"; }
echo "Installing $APK"
a install -r -g "$APK" || { echo "::error::Install failed"; exit 1; }
a logcat -c
fail=0
check() {
  local what="$1"
  sleep 12
  if ! a shell pidof "$PKG" >/dev/null; then echo "::error::Layby is not running after opening $what"; fail=1; fi
  if a logcat -d -b crash | grep -q "$PKG"; then echo "::error::Layby crashed after opening $what"; fail=1; fi
}
# Layby's launcher entries (Layby and Layby TV).
acts=$(a shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER "$PKG" | tr -d '\r' | grep "^ *$PKG/" | tr -d ' ')
[ -z "$acts" ] && acts=$(a shell cmd package resolve-activity --brief -c android.intent.category.LAUNCHER "$PKG" | tr -d '\r' | grep "$PKG/" | tr -d ' ')
[ -z "$acts" ] && { echo "::error::No launcher entry found"; exit 1; }
echo "Launcher entries: $acts"
first=$(echo "$acts" | head -1)
for act in $acts; do
  a shell am force-stop "$PKG"
  a shell am start -n "$act" >/dev/null
  check "$act"
done
# A second cold start of the main entry (first-run screens are done by now).
a shell am force-stop "$PKG"
a shell am start -n "$first" >/dev/null
check "a second start"
echo "---- crash log ----"; a logcat -d -b crash | tail -60
echo "---- Layby log ----"; a logcat -d | grep -iE "layby|AndroidRuntime" | tail -80
if [ $fail -ne 0 ]; then exit 1; fi
echo "Layby starts and stays open."
