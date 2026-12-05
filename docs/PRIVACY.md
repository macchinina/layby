# Privacy

Layby is free and has no ads of its own and no advertising tracking.

## Anonymous usage statistics

From version 2.1, Layby sends **anonymous usage statistics** so I can see which features are used and fix
what breaks. They are **on by default**, and you can turn them off any time in
**Layby › Help & settings › Anonymous usage statistics**. Nothing is sent until Layby has shown you a notice
about it, and turning it off also deletes anything not yet sent.

**What is sent**

- which features are opened (Live TV, Spotify, Books, Phone videos, Spaceship mode, phone screen, screensaver);
- which **built-in** services are opened (for example "Netflix"); websites you added yourself are only counted as "custom";
- car sessions: when one starts, how many minutes it lasts, and the car screen's size;
- a daily "active" ping with a few counts (how many services, TV channels, teams and phone apps you set up);
- links shared to the car (only the built-in service's name, or "custom");
- crashes (the type of error and where in Layby's code it happened);
- Layby version, Android version, phone model, and the phone's language setting (e.g. `it-IT`).

**What is never sent**

Web addresses, what you watch or listen to, titles, playlists or TV sources, sign-ins or passwords, anything
you type, your contacts, your location, or any advertising ID.

**How**

- Each install gets a **random ID made up by Layby**. It isn't tied to your phone, accounts or name; it only
  lets the statistics count how many installs are active. Reinstalling Layby creates a new one.
- Events go to [PostHog](https://posthog.com)'s **EU servers (Frankfurt)** as anonymous events, without
  person profiles. The project is set to **discard IP addresses**, and no location lookup is done.
- Only the app's developer can see the statistics, as totals and trends.

## Everything else

- Layby connects to the services you open, the same way a browser does. Their own privacy policies apply.
- It checks GitHub for new versions, and uses free public sources when you use those features: LRCLIB
  (lyrics), LibriVox and Project Gutenberg (books), ESPN and Jolpica (sports schedules).
- Your sign-ins, playlists and settings stay on your phone. A settings backup is a file you save yourself.

Questions: open an issue on [GitHub](https://github.com/macchinina/layby/issues).
