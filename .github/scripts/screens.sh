#!/usr/bin/env bash
# Screenshots of Layby's phone screens for the guides (docs/screenshots), taken on an emulator so they show the
# real app. Run by hand (Actions › Build › Run workflow); the pictures come out as the "screens" artifact.
set -u
APK=$(ls Layby-*.apk | head -1)
PKG=app.layby
a() { timeout 90 adb "$@"; }
mkdir -p screens
a root >/dev/null; sleep 3
a install -r -g "$APK"
a shell settings put system system_locales en-US >/dev/null 2>&1
a shell cmd uimode night yes >/dev/null 2>&1
shot() { sleep 4; a exec-out screencap -p > "screens/$1.png"; echo "saved $1"; }
swipe() { a shell input swipe 540 1900 540 700 600; }
# Main Help & settings page, top and bottom
a shell am start -n "$PKG/.HelpActivity" >/dev/null; shot help-1
swipe; shot help-2
swipe; shot help-3
a shell am force-stop "$PKG"
# Advanced settings and help: technical settings, setup check, questions and answers, diagnostics, backup
a shell am start -n "$PKG/.HelpActivity" --ez advanced true >/dev/null; shot advanced-1
for i in 2 3 4 5; do swipe; shot advanced-$i; done
a shell am force-stop "$PKG"
ls -la screens
