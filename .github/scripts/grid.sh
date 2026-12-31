#!/usr/bin/env bash
# Car screen sizes: builds Layby's car screen at the sizes, densities and margins real cars use (taken from the
# car_session_start sizes, Dec 2026) and checks sidebar buttons, taps, swipes and home tiles at each one
# (CarSelfTestActivity). Pictures and a summary come out as the "car-screens" artifact. Any FAIL fails the job.
set -u
APK=$(ls Layby-*.apk | head -1)
PKG=app.layby
a() { timeout 90 adb "$@"; }
mkdir -p grid
a root >/dev/null; sleep 3
a install -r -g "$APK"
a shell settings put system system_locales en-US >/dev/null 2>&1
a logcat -G 8M >/dev/null 2>&1
a logcat -c
# name width height dpi [margins l,t,r,b in dp] [Android Auto free area l,t,r,b in px]
cases=(
  "800x400-120 800 400 120" "800x400-180 800 400 180"
  "800x480-120 800 480 120" "800x480-180 800 480 180"
  "800x374-120 800 374 120" "800x374-180 800 374 180"
  "720x448-120 720 448 120" "720x448-180 720 448 180"
  "852x400-120 852 400 120" "852x400-180 852 400 180"
  "702x711-160 702 711 160" "702x711-240 702 711 240"
  "1190x460-160 1190 460 160" "1190x460-240 1190 460 240"
  "1190x700-160 1190 700 160" "1190x700-240 1190 700 240"
  "1280x600-160 1280 600 160" "1280x600-240 1280 600 240"
  "1280x720-160 1280 720 160" "1280x720-240 1280 720 240"
  "1344x696-213 1344 696 213" "1344x696-320 1344 696 320"
  "1680x816-240 1680 816 240" "1680x816-360 1680 816 360"
  "1785x690-240 1785 690 240" "1785x690-360 1785 690 360"
  "1824x612-240 1824 612 240" "1824x612-360 1824 612 360"
  "1920x720-240 1920 720 240" "1920x720-360 1920 720 360"
  "2400x720-240 2400 720 240" "2400x720-360 2400 720 360"
  "1920x1080-240 1920 1080 240" "1920x1080-360 1920 1080 360"
  "1058x1339-213 1058 1339 213" "1058x1339-320 1058 1339 320"
  "865x1920-240 865 1920 240" "865x1920-360 865 1920 360"
  # Volvo portrait screens (approximate, 6.1): Sensus shows Android Auto in the lower part of its 9" portrait
  # screen; cars with Google built-in show it on the whole 9" portrait screen; the large 14.5" portrait screen.
  "volvo-sensus-768x600-160 768 600 160" "volvo-sensus-768x600-240 768 600 240"
  "volvo-9in-768x1024-160 768 1024 160" "volvo-9in-768x1024-240 768 1024 240"
  "volvo-14in-1440x1920-320 1440 1920 320"
  "cupra-margin100 1344 696 213 100,0,0,0"
  "cupra-margin100-big 1344 696 320 100,0,0,0"
  "800x480-margin100 800 480 160 100,0,0,0"
  "800x400-margins50 800 400 180 50,50,50,50"
  "1344x696-sidepanel 1344 696 213 0,0,0,0 0,0,900,696"
  "1680x816-sidepanel 1680 816 240 0,0,0,0 18,148,1137,783"
  "1920x720-bottombar 1920 720 240 0,0,0,0 0,0,1920,620"
  "1280x720-sidepanel-margin 1280 720 160 60,0,0,0 400,0,1280,720"
)
for c in "${cases[@]}"; do
  set -- $c
  extra=()
  [ -n "${5:-}" ] && extra+=(--eia margins "$5")
  [ -n "${6:-}" ] && extra+=(--eia area "$6")
  a shell am start -W -n "$PKG/.CarSelfTestActivity" --es name "$1" --ei w "$2" --ei h "$3" --ei dpi "$4" "${extra[@]}" >/dev/null
  sleep 7
done
a pull "/sdcard/Android/data/$PKG/files/grid/." grid/ >/dev/null 2>&1 || echo "::warning::No pictures"
a logcat -d -s LaybyGrid:* | grep -oE "[^ ]+: (OK|FAIL).*" > grid/summary.txt
echo "---- crashes ----"; a logcat -d -b crash | tail -40
cat grid/summary.txt
fail=0
for c in "${cases[@]}"; do set -- $c
  grep -q "^$1: OK" grid/summary.txt || { echo "::error::Car screen $1: $(grep "^$1:" grid/summary.txt || echo 'no result')"; fail=1; }
done
exit $fail
