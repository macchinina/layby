#!/usr/bin/env python3
"""Shrinker for the car-screen robot: takes the first FAIL line of car.txt (its "replay:" list holds the last
actions before the failure), replays them on a fresh car screen and keeps cutting pieces out (ddmin) while the
same kind of failure still happens. Prints the smallest list found, ready to replay with:
  adb shell am start -n app.layby/.CarSelfTestActivity --el stress 1 --es replay '<actions>'
Usage: shrink.py car.txt"""
import re, subprocess, sys, time

PKG = "app.layby"
lines = [l for l in open(sys.argv[1], errors="replace") if "FAIL" in l and "replay:" in l]
if not lines:
    sys.exit(0)
first = lines[0]
kind = "DRIVING RULE" if "DRIVING RULE" in first else ("action threw" if "action threw" in first else ("text on screen" if "text on screen" in first else "FAIL"))
actions = first.split("replay:", 1)[1].split()

def adb(*a, t=120):
    return subprocess.run(["adb", *a], capture_output=True, text=True, timeout=t).stdout

runs = 0
def fails(acts):
    global runs
    runs += 1
    adb("shell", "am", "force-stop", PKG); adb("logcat", "-c")
    adb("shell", f"am start -n {PKG}/.CarSelfTestActivity --el stress 99 --es replay '{' '.join(acts)}'")
    end = time.time() + 15 + len(acts) * 0.3
    while time.time() < end:
        time.sleep(1)
        out = adb("logcat", "-d", "-s", "LaybyStress:*")
        if "DONE" in out:
            return kind in out and "FAIL" in out
        if not adb("shell", "pidof", PKG).strip():
            return kind == "action threw" or "FATAL" in adb("logcat", "-d", "-b", "crash")
    return False

print(f"shrink: {kind}, starting from {len(actions)} actions")
if not fails(actions):
    print("shrink: the failure does not happen again from a fresh car screen with these actions alone "
          "(it needs the state built earlier in the run: rerun the same seed to reproduce)")
    sys.exit(0)
n = 2
while len(actions) >= 2 and runs < 45:
    size = max(1, len(actions) // n)
    cut = False
    for i in range(0, len(actions), size):
        cand = actions[:i] + actions[i + size:]
        if cand and fails(cand):
            actions, n, cut = cand, max(n - 1, 2), True
            break
    if not cut:
        if n >= len(actions):
            break
        n = min(len(actions), n * 2)
print(f"shrink: smallest found after {runs} replays: {len(actions)} actions")
print("shrink: replay: " + " ".join(actions))
