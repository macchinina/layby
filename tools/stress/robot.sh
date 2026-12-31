#!/usr/bin/env bash
# Layby stress robot (CI emulator, see tools/stress/README.md). Usage: robot.sh SEED PHONE_EVENTS CAR_STEPS
# Every random choice comes from SEED, so a failure can be repeated with the same number.
# The emulator's network goes only to chaos_proxy.py: no real server, statistics, purchase or email.
set -u
SEED=${1:-1}; EVENTS=${2:-3000}; CAR=${3:-3000}
PKG=app.layby
OUT=stress/$SEED; mkdir -p "$OUT"
a() { timeout 120 adb "$@"; }
RANDOM=$SEED
APK=$(ls Layby-*.apk | head -1)
a install -r -g "$APK" >/dev/null || { echo "::error::install failed"; exit 1; }
a logcat -c; a logcat -b crash -c
fails=0
note() { echo "$*" | tee -a "$OUT/report.txt"; }
alive() { a shell pidof $PKG >/dev/null; }
crashed() {
  local c; c=$(a logcat -d -b crash 2>/dev/null | grep -A25 "Process: $PKG" | head -40)
  local anr; anr=$(a logcat -d 2>/dev/null | grep -E "ANR in $PKG" | head -3)
  if [ -n "$c$anr" ]; then note "FAIL seed=$SEED after: $1"; note "$c$anr"; fails=$((fails+1)); a logcat -b crash -c; a logcat -c; fi
}
FUZZ=( "" "%s%s%s" "a" "$(printf 'x%.0s' {1..300})" "\"'quotes'\"" "<b>html</b><script>alert(1)</script>" "http://exa" "https://" "99999999999999999999" "0" "-1" "-99999" "%20%00" "../../etc" "#EXTM3U" "LAYBY-0000-0000" "javascript:alert(1)" )
fuzz() { local t=${FUZZ[$((RANDOM % ${#FUZZ[@]}))]}; [ -n "$t" ] && a shell "input text $(printf '%q' "$t")" 2>/dev/null; }
start() { a shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 2; }
pss() { a shell dumpsys meminfo $PKG 2>/dev/null | awk '/TOTAL PSS|TOTAL:/{print $3; exit}'; }

note "seed=$SEED phone_events=$EVENTS car_steps=$CAR"
# Data to start from: none (fresh install) for odd seeds; a used app (previous run) for even ones.
[ $((SEED % 2)) -eq 1 ] && a shell pm clear $PKG >/dev/null
start
p0=$(pss); note "memory at start: ${p0:-?} KB"
done_ev=0; group=0
while [ $done_ev -lt $EVENTS ]; do
  group=$((group+1)); n=$((150 + RANDOM % 250))
  a shell monkey -p $PKG -s $((SEED*1000+group)) --throttle 60 --pct-syskeys 3 --pct-appswitch 4 --pct-anyevent 2 \
    --ignore-security-exceptions --kill-process-after-error -v $n >"$OUT/monkey-$group.txt" 2>&1
  done_ev=$((done_ev+n))
  case $((RANDOM % 12)) in
    0) a shell settings put system accelerometer_rotation 0; a shell settings put system user_rotation $((RANDOM % 4)); what="rotate" ;;
    1) loc=$(echo "it ar de fr es pl tr zh en" | tr ' ' '\n' | sed -n "$((1 + RANDOM % 9))p"); a shell cmd locale set-app-locales $PKG --locales $loc; what="language $loc" ;;
    2) a shell settings put system font_scale $(echo "0.85 1.0 1.3 1.8 2.0" | cut -d' ' -f$((1 + RANDOM % 5))); what="font size" ;;
    3) a shell wm size $(echo "720x1280 1080x2400 1600x2560 2560x1600 reset" | cut -d' ' -f$((1 + RANDOM % 5))); what="screen size" ;;
    4) a shell am force-stop $PKG; start; what="force-stop and reopen" ;;
    5) a shell input keyevent KEYCODE_HOME; sleep 1; start; what="leave and come back" ;;
    6) for i in 1 2 3; do a shell input keyevent KEYCODE_BACK; done; what="back x3" ;;
    7) fuzz; fuzz; a shell input keyevent KEYCODE_ENTER; what="text in a field" ;;
    8) a shell am kill $PKG; start; what="killed in the background" ;;
    9) a shell input swipe 500 1500 500 300 120; a shell input swipe 500 300 500 1600 120; what="scroll" ;;
    10) a shell am start -n $PKG/.CarSelfTestActivity --el stress $((SEED*7919+group)) --ei steps 300 >/dev/null; sleep 40; what="car screen burst" ;;
    *) what="nothing extra" ;;
  esac
  sleep 1
  alive || { start; }
  crashed "group $group (monkey seed $((SEED*1000+group)), then $what)"
done
# The text on the phone: nothing reading "null" or "undefined".
a shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && a pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1
grep -oE 'text="[^"]*\b(null|undefined)\b[^"]*"' "$OUT/ui.xml" 2>/dev/null | head -5 | while read -r t; do note "FAIL text on phone: $t"; done
a shell wm size reset; a shell settings put system font_scale 1.0
p1=$(pss); note "memory after phone robot: ${p1:-?} KB"
# The car screen: CAR random steps from the seed, with the driving rule checked after each one.
a logcat -c
a shell am force-stop $PKG
a shell am start -n $PKG/.CarSelfTestActivity --el stress $SEED --ei steps $CAR >/dev/null
for i in $(seq 1 $((CAR / 6 + 60))); do sleep 1; a logcat -d -s LaybyStress:I | grep -q "DONE seed=$SEED" && break; alive || break; done
a logcat -d -s LaybyStress:* > "$OUT/car.txt"
grep -q "DONE seed=$SEED" "$OUT/car.txt" || { note "FAIL car robot did not finish (closed or stuck)"; fails=$((fails+1)); }
grep "FAIL" "$OUT/car.txt" | head -20 | while read -r l; do note "$l"; done
cf=$(grep -c "FAIL" "$OUT/car.txt"); fails=$((fails+cf))
crashed "car robot seed $SEED"
grep -E "DONE|PROGRESS" "$OUT/car.txt" | tail -3 | tee -a "$OUT/report.txt"
note "seed=$SEED total failures: $fails"
echo "$fails" > "$OUT/fails"
exit 0
