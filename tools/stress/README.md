# Layby stress test

Run it before every release: Actions › Build › Run workflow, on the branch to check, with
`stress` = a JSON list of seeds (for example `[1,2,3,4,5,6]`), `stress_events` and `stress_car` = actions per seed.

What it does, for each seed (every random choice comes from the seed, so a failure can be repeated):

- **Phone:** Android's monkey taps, swipes and presses keys at random inside Layby, in groups; between groups it
  rotates the screen, changes language, font size and screen size, force-stops and kills Layby, leaves and comes
  back, types odd text into the field that has focus (empty, 300 letters, quotes, HTML, cut links, huge and negative
  numbers), and opens the car screen in bursts. Odd seeds start from no data, even ones from the data left before.
- **Car screen:** `CarSelfTestActivity --el stress SEED --ei steps N` builds the car screen on the emulator and
  `CarStress` taps, swipes, presses Back and keys, turns driving on and off, speed unknown, and unplugs and replugs
  the car. After every action it checks the driving rule (nothing that plays video may show while moving), that no
  "null" or "undefined" is on screen, that Home can always be reached, and memory.
- **Hostile conditions between groups:** taps under 50 ms apart, permissions taken away while open, odd links
  shared to Layby, low memory, Doze, background limits, a full disk, dark theme, clock moved to 2020 or 2035 and
  time-zone changes, slow (2G) networks and offline/online. Seeds start from no data, earlier data, settings files
  cut in half, or database files cut short.
- **Shrinker:** when the car robot fails, `shrink.py` replays the last actions on a fresh car screen and cuts pieces
  out while the failure still happens, then prints the smallest list (replay it with `--es replay '<actions>'`).
- **Soak:** memory (PSS) and threads after every group, in `soak.csv`.
- **Network:** the emulator's whole network goes to `chaos_proxy.py`, which never connects to a real server: each
  connection is refused, slow (2-10 s), cut, an HTTP error (401, 404, 429, 500…), an empty or broken answer, or
  hangs, or a captive portal's login page (status 200), 400/403/408, 429 with or without Retry-After, wrong
  types and a 20,000-item array. So no real server, statistics, Premium check, purchase or email is ever reached.
- **Code:** `StressFuzzTest` (runs with the unit tests on every build) gives hundreds of thousands of random inputs
  to the driving rule, podcast feeds, M3U titles, Premium codes, YouTube links, OBD commands and the clock layout.

Results: each seed's `report.txt` in the `stress-SEED` artifact. A line starting with `FAIL` is a problem; a
`DRIVING RULE` failure is the most serious one.

Not covered here (needs a phone or the Android Auto simulator, DHU): real Android Auto connect/disconnect, real
GPS, phone calls, Waze and Maps, two apps playing at once, real Premium codes and purchases.

## Results of the first runs (31 December 2026, branch stress-test)

About 150,000 random actions on Android 15 emulators (phone screens and car screen), plus over a million random
inputs in the unit tests. The driving rule held in every run. Fixed: the statistics notice could open twice or be
left open on rotation; a closed car screen could start following the music or the clock's data again (kept closed
car screens in memory); M3U playlists built two patterns for every entry (slow with 50,000+). Still open: some closed
car screens stay in memory for a while after fast unplug/replug cycles (the robot's MEMORY check), one ANR on the
Live TV phone page under a flood of taps, and the car robot sometimes waits forever for the emulator to draw (an
emulator limit, not Layby).
