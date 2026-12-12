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
- crashes: the type of error and its message, the cause and its message, up to 8 code locations inside Layby or Android where it happened, and the name of the thread it happened on. Before sending, Layby removes quoted text, web addresses, e-mail addresses, file paths, IP addresses, coordinates, phone numbers and long numbers from the messages and the thread name (from Layby 3.2.0-beta7; thread name cleaned from 3.2.1-beta7). From 3.2.1-beta14 a crash also lists the last few Layby screens that opened or closed before it (for example "MainActivity resumed"): names of Layby's own screens only, nothing about what was on them;
- Layby version, Android version, phone model, and the phone's language setting (e.g. `it-IT`).

**What is never sent**

Web addresses, what you watch or listen to, titles, playlists or TV sources, sign-ins or passwords, what you
type (except the search below, which isn't part of the statistics), your contacts, your location, or any
advertising ID.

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

## Location: speed, night colours and weather

Layby never asks for location just for this; it uses it only if you've already allowed it.
- **Speed, while Layby is on the car screen** (from 3.2): Layby reads the phone's GPS speed for the whole car
  session, to know when the car is moving and hide the picture (as a second opinion, and the only one when
  your car doesn't share its speed with Android Auto). The speed and position stay on the phone and are dropped when the session ends.
- **Night colours** (from 3.2): on "Automatic", Layby reads the phone's last known position to work out
  sunset where you are, at most every 10 minutes. It stays on the phone.
- **Weather in Spaceship mode** (3.0), only while a cockpit that shows it is open: the weather, humidity, air
  pressure and air quality where you are. Layby sends your position, **rounded to about 1 km**, to Layby's own
  server (a Supabase function), which asks [Open-Meteo](https://open-meteo.com). The answer is kept for about
  a day under the rounded position only, so phones in the same area share it; nothing says who asked. This
  happens at most every 15 minutes, or once a minute at most after you've moved more than 10 km.

## Screen behind the steering wheel (3.2)

On cars that let apps use the screen behind the steering wheel, Layby shows what plays and the next turn from
Google Maps, Waze, HERE or Sygic. It reads that turn from the navigation app's own notification on the phone,
using the same "notification access" as Music on the car. The turn is only drawn on the car's screen: it isn't
stored or sent anywhere.

## Where to watch (3.2)

When you search for a film or series in **Find a film or series**, Layby sends **what you typed**, your
country (picked by you, or taken from the phone's mobile network or region) and the app's language to
Layby's own server (a Supabase function), which looks it up with [TMDB](https://www.themoviedb.org) (data by
JustWatch) and Streaming Availability and sends back where it's available. The answer is kept for 24 hours
under the search words, country and language only, so the same search isn't looked up twice; nothing says
who searched.

## Layby Premium (3.0)

Entering a Premium code sends the code and an anonymous fingerprint of your phone (a one-way hash, not the phone's ID) to Layby's Supabase project, once, to check it. Nothing else is sent.

## Everything else

- Layby connects to the services you open, the same way a browser does. Their own privacy policies apply.
- It checks GitHub for new versions, and uses free public sources when you use those features: LRCLIB
  (lyrics), LibriVox and Project Gutenberg (books), ESPN and Jolpica (sports schedules).
- Your sign-ins, playlists and settings stay on your phone. A settings backup is a file you save yourself.

Questions: open an issue on [GitHub](https://github.com/macchinina/layby/issues).
