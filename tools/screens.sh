#!/usr/bin/env bash
# Takes screenshots of Layby's phone screens on an emulator, for the README.
# Run by .github/workflows/screenshots.yml; the pictures come out in ./shots.
set -u
APK=app/build/outputs/apk/debug/app-debug.apk
mkdir -p shots
# Every adb call gets a time limit, so one stuck command can't hang the whole run.
ADB=$(command -v adb)
adb() { timeout 40 "$ADB" "$@"; }
adb install -r -g "$APK" || adb install -r -g --abi arm64-v8a "$APK"
adb shell cmd uimode night yes
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0

shot() { sleep "${2:-3}"; adb exec-out screencap -p > "shots/$1.png"; echo "shot $1"; }
dump() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml u.xml >/dev/null 2>&1; }
# Prints "x y" of the first element whose text or description contains $1, or nothing.
find_xy() { dump; python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
want = sys.argv[1].lower()
try: root = ET.parse('u.xml').getroot()
except Exception: sys.exit()
for n in root.iter('node'):
    t = (n.get('text') or '') + ' ' + (n.get('content-desc') or '')
    if want in t.lower():
        a, b, c, d = map(int, re.findall(r'\d+', n.get('bounds')))
        print((a + c) // 2, (b + d) // 2); break
PY
}
# Taps the element with that text, scrolling down to find it.
tap() {
  for i in $(seq 1 12); do
    xy=$(find_xy "$1")
    if [ -n "$xy" ]; then adb shell input tap $xy; sleep 3; return 0; fi
    adb shell input swipe 540 1700 540 700 300; sleep 1
  done
  echo "not found: $1"; return 1
}
# Closes notices and dialogs that may cover the screen.
dismiss() { for w in "Got it" "OK" "Not now" "Later" "Close" "Allow"; do xy=$(find_xy "$w"); [ -n "$xy" ] && adb shell input tap $xy && sleep 1; done; }
top() { for i in 1 2 3 4 5 6; do adb shell input swipe 540 700 540 1700 200; done; sleep 1; }

adb shell am start -n app.layby/.MainActivity
sleep 8; dismiss
shot first-run-services 1        # first start opens the services list
adb shell input keyevent BACK; sleep 3; dismiss
top; shot phone-home
tap "Plex, Jellyfin" && shot my-media
adb shell input keyevent BACK; sleep 2
top; tap "Help & settings" && shot help-settings
tap "VPN" && shot vpn
adb shell input keyevent BACK; sleep 2
for p in 1 2 3; do adb shell input swipe 540 1700 540 600 300; shot help-settings-$p 2; done
adb shell input keyevent BACK; sleep 2
top; tap "Videos" && shot screensaver-videos
ls -la shots
