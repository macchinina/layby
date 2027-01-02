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

## Online games (3.0)

When you open **Games › Online**, Layby joins a live lobby so other players can see you and challenge you:
- Other players see **the name you chose** (Games screen on the phone, top right) and whether you're in a game. Layby also uses a random player ID made on your phone; it isn't linked to your account, phone number or anything else.
- Moves and preset reactions (👋 👍 😮 😂 🔥 GG) travel through Supabase Realtime and are **not stored**. There is no chat.
- You can block a player; the block list stays on your phone.
- Leaving the Online screen takes you out of the lobby.

**Friends.** While Layby is open on your phone or car screen, it is also connected to a live "who's online" list, so your friends can see you and ask you to play:
- Everyone connected sees your **chosen name**, your **friend code** (8 characters made from your random player ID) and whether you're in a game. Nothing else, and nothing is stored: you disappear from the list a minute after you close Layby.
- Your friends list (codes and names) is kept **only on your phone**.
- A ping ("come and play") goes only to the friend you picked, and Layby shows it only if the sender is in **your** friends list. You can say "Not now".
- **High scores**: when you finish a game of Snake or Tilt racer, your score goes to the world high scores with your online name and your friend code (nothing else). You can turn this off in the Games controller (tap your name).
- Online games are casual: rooms use a random code that's hard to guess, but the connection isn't encrypted end to end or locked to one person, so don't put anything private in your player name.

## Spaceship mode: speed and weather (3.0)

If you allow location, Spaceship mode (and its other looks) uses it **only while it's open**:
- for the speed from the phone's GPS, when your car doesn't share its speed with Android Auto;
- for the weather, humidity, air pressure and air quality where you are. Layby sends your position, **rounded to about 1 km**, to [Open-Meteo](https://open-meteo.com) (free, no account) at most every 15 minutes. Nothing is stored.

## Fuel prices (6.0; France and Spain 6.2)

- **Italy and France**: Layby sends your position, **rounded to about 1 km**, and the fuel you picked to Layby's Supabase project, which answers with the stations nearby. Layby doesn't store your position. The prices come from the Italian ministry (MIMIT) and the French government's open data, loaded by Layby's server.
- **Spain**: the phone's own geocoder (on most phones Google's) turns the rounded position into a province, and Layby asks the Spanish ministry's public service for that province's stations, directly from your phone. Only the province number reaches the ministry.
- A town you type goes to the phone's geocoder only.

## Send to Layby Web (6.2)

When you send your setup to Layby Web with the code the car shows, your favourite stations, followed podcasts, Live TV playlist links (**with their logins**), units and language are locked on your phone with that code (AES-256) and wait on Layby's Supabase project for **at most 10 minutes**. The car takes them once and they're deleted. The server never gets the code, so it can't read them. Use it only with your own car. Scanning the car's code uses the code scanner of Google Play services; Layby itself doesn't get the camera. If you have Premium, the anonymous Premium fingerprint of your phone (the one-way hash used for Premium codes) goes along too, so Layby Web can ask Layby's server for the same Premium. On Layby Web, a Premium code you type is checked with Layby's server together with a random number made for that browser.

## Layby Premium (3.0)

Entering a Premium code sends the code and an anonymous fingerprint of your phone (a one-way hash, not the phone's ID) to Layby's Supabase project, once, to check it. Nothing else is sent.

## Everything else

- Layby connects to the services you open, the same way a browser does. Their own privacy policies apply.
- It checks GitHub for new versions, and uses free public sources when you use those features: LRCLIB
  (lyrics), LibriVox and Project Gutenberg (books), ESPN and Jolpica (sports schedules).
- Your sign-ins, playlists and settings stay on your phone. A settings backup is a file you save yourself.

Questions: open an issue on [GitHub](https://github.com/macchinina/layby/issues).
