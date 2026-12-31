#!/usr/bin/env bash
# Layby stress robot (CI emulator; see tools/stress/README.md). Usage: robot.sh SEED PHONE_EVENTS CAR_STEPS
# Every random choice comes from SEED, so a failure can be repeated with the same number.
# The emulator's network goes only to chaos_proxy.py: no real server, statistics, purchase or email.
set -u
SEED=${1:-1}; EVENTS=${2:-3000}; CAR=${3:-3000}
PKG=app.layby
OUT=stress/$SEED; mkdir -p "$OUT"
a() { timeout 120 adb "$@"; }
RANDOM=$SEED
APK=$(ls Layby-*.apk | head -1)
a root >/dev/null 2>&1; sleep 3; a wait-for-device
a install -r -g "$APK" >/dev/null || { echo "::error::install failed"; exit 1; }
a logcat -G 16M >/dev/null 2>&1; a logcat -c; a logcat -b crash -c
fails=0
note() { echo "$*" | tee -a "$OUT/report.txt"; }
alive() { a shell pidof $PKG >/dev/null; }
crashed() {
  local c; c=$(a logcat -d -b crash 2>/dev/null | grep -A25 "Process: $PKG" | head -40)
  local anr; anr=$(a logcat -d 2>/dev/null | grep -E "ANR in $PKG" | head -3)
  if [ -n "$c$anr" ]; then note "FAIL seed=$SEED after: $1"; note "$c$anr"; fails=$((fails+1)); a logcat -b crash -c
    if [ -n "$anr" ]; then t=$(a shell ls -t /data/anr 2>/dev/null | tr -d '\r' | head -1); [ -n "$t" ] && a shell cat /data/anr/$t 2>/dev/null | grep -A40 '^"main"' | grep -E "^  at |^\"main" | head -25 | tee -a "$OUT/report.txt"; fi
  fi
  # Swallowed or logged errors and StrictMode (main thread disk/network) from Layby: counted, listed at the end.
  local pid; pid=$(a shell pidof $PKG | tr -d '\r')
  if [ -n "$pid" ]; then a logcat -d --pid="$pid" 2>/dev/null | grep -E " [EW] |StrictMode" >> "$OUT/app-warnings.txt"; fi
  a logcat -c
}
FUZZ=( "%s%s%s" "a" "$(printf 'x%.0s' {1..300})" "$(printf 'y%.0s' {1..5000})" "\"'quotes'\"" "<b>html</b><script>alert(1)</script>" "' OR 1=1 --" "../../etc/passwd" "http://exa" "https://" "https://example.invalid/redirect?to=self" "99999999999999999999" "9223372036854775808" "0" "-0" "-1" "NaN" "Infinity" "1,5.3" "{\"broken\":" "#EXTM3U" "LAYBY-0000-0000-0000" "LAYBY-AAAA-BBBB-CCCC" "javascript:alert(1)" )
fuzz() { local t=${FUZZ[$((RANDOM % ${#FUZZ[@]}))]}; a shell "input text $(printf '%q' "$t")" 2>/dev/null; }
SHARE=( "" "   " "https://" "http://exa" "<script>alert(1)</script>" "https://www.youtube.com/watch?v=" "#EXTM3U" "$(printf 'z%.0s' {1..3000})" "😀🚗 مرحبا שלום" "file:///etc/passwd" "content://x/y" "intent://x#Intent;end" )
start() { a shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 2; }
pss() { a shell dumpsys meminfo $PKG 2>/dev/null | awk '/TOTAL PSS|TOTAL:/{print $3; exit}'; }
threads() { local pid; pid=$(a shell pidof $PKG | tr -d '\r'); [ -n "$pid" ] && a shell ls /proc/$pid/task 2>/dev/null | wc -l; }
data=/data/data/$PKG

note "seed=$SEED phone_events=$EVENTS car_steps=$CAR"
# Data to start from, by seed: none, the data left by the run before, corrupted settings, a cut database.
case $((SEED % 4)) in
  1) a shell pm clear $PKG >/dev/null; note "start: no data" ;;
  0) note "start: data from earlier use" ;;
  2) start; sleep 6; a shell am force-stop $PKG
     for f in $(a shell ls $data/shared_prefs 2>/dev/null | tr -d '\r' | head -6); do a shell "head -c 200 $data/shared_prefs/$f > $data/shared_prefs/$f.t && mv $data/shared_prefs/$f.t $data/shared_prefs/$f"; done
     note "start: settings files cut in half" ;;
  3) start; sleep 6; a shell am force-stop $PKG
     for f in $(a shell ls $data/databases 2>/dev/null | tr -d '\r' | grep -v -- '-' | head -3); do a shell "truncate -s 3000 $data/databases/$f"; done
     note "start: database files cut short" ;;
esac
start
p0=$(pss); note "memory at start: ${p0:-?} KB, threads $(threads)"
echo "group,events,pss_kb,threads" > "$OUT/soak.csv"
done_ev=0; group=0
while [ $done_ev -lt $EVENTS ]; do
  group=$((group+1)); n=$((150 + RANDOM % 250))
  ms=$((SEED*1000+group))
  if [ $((RANDOM % 5)) -eq 0 ]; then thr=0; else thr=60; fi   # some groups with no pause at all: taps under 50 ms apart
  a shell monkey -p $PKG -s $ms --throttle $thr --pct-syskeys 3 --pct-appswitch 4 --pct-anyevent 2 \
    --ignore-security-exceptions --kill-process-after-error -v $n >"$OUT/monkey-$group.txt" 2>&1
  done_ev=$((done_ev+n))
  case $((RANDOM % 22)) in
    0) a shell settings put system accelerometer_rotation 0; a shell settings put system user_rotation $((RANDOM % 4)); what="rotate" ;;
    1) loc=$(echo "it ar de fr es pl tr zh en he" | tr ' ' '\n' | sed -n "$((1 + RANDOM % 10))p"); a shell cmd locale set-app-locales $PKG --locales $loc; what="language $loc" ;;
    2) a shell settings put system font_scale $(echo "0.85 1.0 1.3 1.8 2.0" | cut -d' ' -f$((1 + RANDOM % 5))); what="font size" ;;
    3) a shell wm size $(echo "720x1280 1080x2400 1600x2560 2560x1600 reset" | cut -d' ' -f$((1 + RANDOM % 5))); what="screen size" ;;
    4) a shell am force-stop $PKG; start; what="force-stop and reopen" ;;
    5) a shell input keyevent KEYCODE_HOME; sleep 1; start; what="leave and come back" ;;
    6) for i in 1 2 3; do a shell input keyevent KEYCODE_BACK; done; what="back x3" ;;
    7) fuzz; fuzz; a shell input keyevent KEYCODE_ENTER; what="odd text in a field" ;;
    8) a shell input keyevent KEYCODE_HOME; sleep 1; a shell am kill $PKG; start; what="process death in the background" ;;
    9) a shell input swipe 500 1500 500 300 120; a shell input swipe 500 300 500 1600 120; what="scroll" ;;
    10) a shell am start -n $PKG/.CarSelfTestActivity --el stress $((SEED*7919+group)) --ei steps 300 >/dev/null; sleep 40; what="car screen burst" ;;
    11) p=$(echo "ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS READ_MEDIA_VIDEO RECORD_AUDIO" | cut -d' ' -f$((1 + RANDOM % 5)))
        a shell pm revoke $PKG android.permission.$p 2>/dev/null; start; what="permission $p taken away while open" ;;
    12) t=${SHARE[$((RANDOM % ${#SHARE[@]}))]}; a shell "am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT $(printf '%q' "$t") -n $PKG/.ShareActivity" >/dev/null 2>&1; what="odd link shared to Layby" ;;
    13) a shell am send-trim-memory $PKG RUNNING_CRITICAL 2>/dev/null; what="low memory" ;;
    14) a shell dumpsys deviceidle force-idle >/dev/null 2>&1; sleep 3; a shell dumpsys deviceidle unforce >/dev/null 2>&1; start; what="Doze" ;;
    15) a shell cmd uimode night $(echo "yes no" | cut -d' ' -f$((1 + RANDOM % 2))) >/dev/null 2>&1; what="dark/light theme" ;;
    16) a shell settings put global auto_time 0; d=$(echo "010112002020.00 123123592026.00 060112002035.00" | cut -d' ' -f$((1 + RANDOM % 3))); a shell date $d >/dev/null 2>&1
        a shell setprop persist.sys.timezone $(echo "Asia/Tokyo America/Los_Angeles Europe/Rome Pacific/Kiritimati" | cut -d' ' -f$((1 + RANDOM % 4))); what="clock and time zone changed ($d)" ;;
    17) a emu network speed $(echo "gsm edge umts full" | cut -d' ' -f$((1 + RANDOM % 4))) >/dev/null 2>&1; a emu network delay $(echo "none gprs edge umts" | cut -d' ' -f$((1 + RANDOM % 4))) >/dev/null 2>&1; what="slower network" ;;
    18) a shell svc wifi disable; a shell svc data disable; sleep 4; a shell svc wifi enable; a shell svc data enable; what="offline then online" ;;
    19) free=$(a shell df /data | awk 'NR==2{print $4}' | tr -d '\r'); [ -n "$free" ] && a shell "dd if=/dev/zero of=/data/local/tmp/fill bs=1024 count=$((free > 2048 ? free - 2048 : 0)) 2>/dev/null"
        a shell monkey -p $PKG -s $((ms+77)) --throttle 60 -v 150 >/dev/null 2>&1; a shell rm -f /data/local/tmp/fill; what="disk full" ;;
    20) a shell cmd appops set $PKG RUN_ANY_IN_BACKGROUND ignore; a shell input keyevent KEYCODE_HOME; sleep 2; start; a shell cmd appops set $PKG RUN_ANY_IN_BACKGROUND allow; what="background limited" ;;
    *) what="nothing extra" ;;
  esac
  sleep 1
  alive || { start; }
  crashed "group $group (monkey seed $ms, throttle $thr, then $what)"
  echo "$group,$done_ev,$(pss),$(threads)" >> "$OUT/soak.csv"
done
# Back to normal settings.
a shell settings put global auto_time 1; a shell wm size reset; a shell settings put system font_scale 1.0; a shell cmd uimode night no >/dev/null 2>&1
a emu network speed full >/dev/null 2>&1; a emu network delay none >/dev/null 2>&1
# The text on the phone: nothing reading "null", "undefined" or "NaN".
start; sleep 3
a shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && a pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1
grep -oE 'text="[^"]*\b(null|undefined|NaN)\b[^"]*"' "$OUT/ui.xml" 2>/dev/null | head -5 | while read -r t; do note "FAIL text on phone: $t"; done
p1=$(pss); note "memory after phone robot: ${p1:-?} KB, threads $(threads)"
# The car screen: CAR random steps from the seed, with the driving rule checked after each one.
a logcat -c
a shell am force-stop $PKG
sleep 2
adb logcat -s LaybyStress:* > "$OUT/car.txt" 2>/dev/null & LOGP=$!
adb logcat "StrictMode:*" "AndroidRuntime:*" "*:F" > "$OUT/car-full.txt" 2>/dev/null & LOGF=$!
a shell am start -n $PKG/.CarSelfTestActivity --el stress $SEED --ei steps $CAR >/dev/null
for i in $(seq 1 $((CAR / 5 + 160))); do sleep 1; grep -q "DONE seed=$SEED" "$OUT/car.txt" && break; alive || { sleep 2; break; }; done
sleep 2; kill $LOGP $LOGF 2>/dev/null
if ! grep -q "DONE seed=$SEED" "$OUT/car.txt"; then
  if alive; then note "FAIL car robot did not finish: Layby still running but stuck"; pid=$(a shell pidof $PKG | tr -d '\r'); a shell debuggerd -j $pid > "$OUT/stuck-stacks.txt" 2>&1; grep -A45 '^"main"' "$OUT/stuck-stacks.txt" | head -50 | tee -a "$OUT/report.txt"
  else note "FAIL car robot did not finish: Layby closed"; fi
  fails=$((fails+1))
  grep -A20 "FATAL EXCEPTION" "$OUT/car-full.txt" | head -30 | tee -a "$OUT/report.txt"
  a shell dumpsys activity exit-info $PKG 2>/dev/null | grep -E "reason=|description=|timestamp=|importance=" | head -12 | tee -a "$OUT/report.txt"
  tail -5 "$OUT/car.txt" | cut -c1-300 | tee -a "$OUT/report.txt"
fi
grep "FAIL" "$OUT/car.txt" | cut -c1-400 | head -20 | while read -r l; do note "$l"; done
cf=$(grep -c "FAIL" "$OUT/car.txt"); fails=$((fails+cf))
sm=$(grep -c "StrictMode policy violation" "$OUT/car-full.txt"); note "car screen: StrictMode (main thread disk/network) $sm"
grep -A25 "StrictMode policy violation" "$OUT/car-full.txt" | grep -E "at app\.layby\." | sed 's/.*at //' | sort | uniq -c | sort -rn | head -8 | tee -a "$OUT/report.txt"
grep -E "DONE|PROGRESS" "$OUT/car.txt" | tail -3 | tee -a "$OUT/report.txt"
# A leak of closed car screens: heap dump and the path that keeps them (LeakCanary's shark, a test-only tool).
if grep -q "MEMORY:" "$OUT/car.txt"; then
  alive || { note "heap: Layby no longer running"; }
  a shell am dumpheap $PKG /data/local/tmp/h.hprof 2>&1 | head -3; sleep 20; a pull /data/local/tmp/h.hprof "$OUT/h.hprof" 2>&1 | tail -1
  note "heap dump: $(stat -c %s "$OUT/h.hprof" 2>/dev/null || echo none) bytes, shark ${SHARK:-missing}"
  if [ -s "$OUT/h.hprof" ] && [ -x "$SHARK" ]; then
    "$ANDROID_HOME/platform-tools/hprof-conv" "$OUT/h.hprof" "$OUT/h2.hprof" 2>/dev/null || cp "$OUT/h.hprof" "$OUT/h2.hprof"
    timeout 900 "$SHARK" --hprof "$OUT/h2.hprof" analyze > "$OUT/leaks.txt" 2>&1
    note "shark exit $? — leak report:"
    LC_ALL=C.UTF-8 grep -vE "^\s*$" "$OUT/leaks.txt" | grep -A60 -m1 "APPLICATION LEAKS" | head -80 | tee -a "$OUT/report.txt"
    LC_ALL=C.UTF-8 grep -A40 -m1 "LIBRARY LEAKS" "$OUT/leaks.txt" | head -45 | tee -a "$OUT/report.txt"
  fi
  rm -f "$OUT/h.hprof" "$OUT/h2.hprof"
fi
# Shrinker: the smallest list of actions that still breaks the driving rule or crashes (car screen).
if grep "FAIL.*replay:" "$OUT/car.txt" | grep -qv "MEMORY:"; then python3 tools/stress/shrink.py "$OUT/car.txt" | tee -a "$OUT/report.txt"; fi
# Threads by name at the end (a growing pool shows up here).
pid=$(a shell pidof $PKG | tr -d '\r'); [ -n "$pid" ] && a shell "cat /proc/$pid/task/*/comm" 2>/dev/null | sed -E 's/[0-9]+$//' | sort | uniq -c | sort -rn | head -12 | sed 's/^/threads /' | tee -a "$OUT/report.txt"
a shell dumpsys meminfo $PKG 2>/dev/null | grep -E "Java Heap|Native Heap|Graphics|Code:|Stack|TOTAL|WebViews|Views:|Activities" | head -12 | tee -a "$OUT/report.txt"
grep "PROGRESS" "$OUT/car.txt" | sed 's/.*PROGRESS //' | cut -c1-230 | tee -a "$OUT/report.txt"
# Soak: memory over the run.
note "soak (group, actions, PSS KB, threads): first $(sed -n 2p "$OUT/soak.csv"), last $(tail -1 "$OUT/soak.csv")"
w=$(grep -cE " E " "$OUT/app-warnings.txt" 2>/dev/null); s=$(grep -c "StrictMode" "$OUT/app-warnings.txt" 2>/dev/null); note "phone: Layby error lines in the log $w, StrictMode $s"
grep -E " E " "$OUT/app-warnings.txt" 2>/dev/null | sed -E 's/^.{31}//' | cut -c1-140 | sort | uniq -c | sort -rn | head -10 | tee -a "$OUT/report.txt"
# A dialog open when its screen is rebuilt (rotation, language) closes and is logged as "leaked": minor, listed only.
lk=$(grep -c "WindowLeaked" "$OUT/app-warnings.txt" 2>/dev/null); [ "${lk:-0}" -gt 0 ] && { note "MINOR a dialog closed when its screen was rebuilt: $lk"; grep -A12 "WindowLeaked" "$OUT/app-warnings.txt" | grep "at app\.layby" | sort -u | head -4 | tee -a "$OUT/report.txt"; }
note "seed=$SEED total failures: $fails"
echo "$fails" > "$OUT/fails"
exit 0
