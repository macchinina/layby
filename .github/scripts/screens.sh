#!/usr/bin/env bash
# Screenshots for the guides (docs/screenshots), taken on an emulator so they show the real app: the phone's main
# screens and the car screen in its main states (CarSelfTestActivity scenes). Run by hand (Actions › Build ›
# Run workflow); the pictures come out as the "screens" artifact and on the "screenshots" branch.
set -u
APK=$(ls Layby-*.apk | head -1)
PKG=app.layby
VER=$(basename "$APK" .apk | sed -E 's/^Layby-v?//')
a() { timeout 90 adb "$@"; }
mkdir -p screens
a root >/dev/null; sleep 3
a install -r -g "$APK"
a shell settings put system system_locales en-US >/dev/null 2>&1
a shell cmd uimode night yes >/dev/null 2>&1
a shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 # no "isn't responding" boxes from the emulator's own apps
# One-time notices (statistics, install check, set-up guide) would cover the pictures: tap them away first.
dismiss() {
  for _ in 1 2 3; do
    a shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || return
    b=$(a shell cat /sdcard/ui.xml | tr '>' '\n' | grep -E 'text="(Wait|OK|Later|LATER|Skip|SKIP|Not now|NOT NOW)"' | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1)
    [ -z "$b" ] && return
    set -- $(echo "$b" | grep -oE '[0-9]+')
    a shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 )); sleep 2
  done
}
shot() { sleep 4; dismiss; a exec-out screencap -p > "screens/$1.png"; echo "saved $1"; }
swipe() { a shell input swipe 540 1900 540 700 600; }

# A first run done already: set-up guide finished, install check seen (as after a normal install).
a shell am start -n "$PKG/.MainActivity" >/dev/null; sleep 5; a shell am force-stop "$PKG"
uid=$(a shell stat -c %u "/data/data/$PKG" | tr -d '\r')
prefs="/data/data/$PKG/shared_prefs"
echo "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><boolean name=\"welcome_done\" value=\"true\" /><boolean name=\"welcome_done_5\" value=\"true\" /><boolean name=\"welcome_done_5b\" value=\"true\" /><boolean name=\"whats_new_5\" value=\"false\" /><int name=\"schema\" value=\"5\" /></map>" | a shell "cat > $prefs/carhub.xml"
echo "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name=\"install_warned_version\">$VER</string></map>" | a shell "cat > $prefs/ui.xml"
a shell "chown $uid:$uid $prefs/carhub.xml $prefs/ui.xml; chmod 660 $prefs/carhub.xml $prefs/ui.xml; restorecon -R $prefs" >/dev/null 2>&1

# Phone: the four tabs, Settings in three parts
for t in 0 1 2; do a shell am start -n "$PKG/.MainActivity" --ei tab $t >/dev/null; shot "phone-tab$t"; a shell am force-stop "$PKG"; done
a shell am start -n "$PKG/.MainActivity" --ei tab 3 >/dev/null; shot phone-settings-1
swipe; shot phone-settings-2
swipe; shot phone-settings-3
a shell am force-stop "$PKG"
# Phone: 5.0 screens
for s in ClockScreenActivity CockpitPickerActivity RadioActivity PodcastsActivity PauseActivity StreamingActivity; do
  a shell am start -n "$PKG/.$s" >/dev/null; shot "phone-$s"; a shell am force-stop "$PKG"
done
# Main Help & settings page, top and bottom
a shell am start -n "$PKG/.HelpActivity" >/dev/null; shot help-1
swipe; shot help-2
swipe; shot help-3
a shell am force-stop "$PKG"
# Advanced settings and help
a shell am start -n "$PKG/.HelpActivity" --ez advanced true >/dev/null; shot advanced-1
for i in 2 3; do swipe; shot advanced-$i; done
a shell am force-stop "$PKG"

# Car screen: wide (1920x720) and common (1280x720), each main state
for c in "wide 1920 720 240" "common 1280 720 160"; do
  set -- $c
  for sc in home music clock clock-nav clock-stops split clock-player; do
    a shell am start -W -n "$PKG/.CarSelfTestActivity" --es name "car-$1-$sc" --ei w "$2" --ei h "$3" --ei dpi "$4" --es scene "$sc" >/dev/null
    sleep 10
  done
done
a pull "/sdcard/Android/data/$PKG/files/grid/." screens/ >/dev/null 2>&1 || echo "::warning::No car pictures"
echo "---- crashes ----"; a logcat -d -b crash | tail -30
ls -la screens
