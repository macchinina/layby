# Privacy

Layby is free and has no ads of its own and no advertising tracking.

## Anonymous usage statistics

From version 2.1, Layby sends **anonymous usage statistics** so I can see which features are used and fix
what breaks. They are **on by default**, and you can turn them off any time in
**Layby › Help & settings › Anonymous usage statistics**. Nothing is sent until Layby has shown you a notice
about it, and turning it off also deletes anything not yet sent.

**What is sent**

- which features are opened (Live TV, Spotify, Books, Phone videos, Spaceship mode, phone screen, screensaver, and from 4.1.0-beta8 Radio, counted when a station starts; never which station);
- which **built-in** services are opened (for example "Netflix"); websites you added yourself are only counted as "custom";
- car sessions: when one starts, how many minutes it lasts, and the car screen's size; from 4.1.0-beta5 also its density (dpi), Layby's car text size and the margins set in Settings › Car screen margins, so Layby's car screen can be tested at the sizes cars really use;
- a daily "active" ping with a few counts (how many services, TV channels, teams and phone apps you set up);
- links shared to the car (only the built-in service's name, or "custom");
- crashes: the type of error and its message, the cause and its message, up to 8 code locations inside Layby or Android where it happened, and the name of the thread it happened on. Before sending, Layby removes quoted text, web addresses, e-mail addresses, file paths, IP addresses, coordinates, phone numbers and long numbers from the messages and the thread name (from Layby 3.2.0-beta7; thread name cleaned from 3.2.1-beta7). From 3.2.1-beta14 a crash also lists the last few Layby screens that opened or closed before it (for example "MainActivity resumed"): names of Layby's own screens only, nothing about what was on them;
- from 3.2.4-beta3, errors that Layby catches on the car screen (for example when its picture can't be shown): where in Layby it happened and the same cleaned details as a crash, once per kind of error while Layby runs;
- from 3.2.4-beta6, crashes and these car screen errors are also sent a second time in the format PostHog's Error tracking reads, so they are grouped by problem there. It carries the same cleaned details listed above and nothing more;
- Layby version, Android version, phone model, and the phone's language setting (e.g. `it-IT`).
- from 3.2.4-beta2, how Layby was installed, so I can see on which phones the "Fix for Android Auto" works: when the fix starts and, after reinstalling, whether it worked, with only the kind of installer (Google Play, the phone's own installer, or "other"; never the installer app's name); car sessions also say whether Layby is installed the way Android Auto expects (yes or no).
- from 3.2.4-beta6, the rest of that fix's path: whether it was cancelled, at which fixed stage it failed (preparing, opening the installer, or installing; never an error message), and, once Layby first opens on the car screen after a fix, that it worked, with the same kind of installer and roughly how many hours after the fix (in whole hours). Nothing about the phone, the car or the person is added.
- from 5.0.0-beta1, opening the Break screen and starting a break timer, counted as "break" and "break_timer" (never how long, never where);
- from 6.0.0-beta2, where the fix was started from (Help, the setup check…) and whether it went to the phone's installer or to Shizuku, nothing else;
- from 6.0.0, when you install an update from Layby, whether it went to the phone's installer, to Shizuku, or Layby first asked you how to update, nothing else; from 6.1.0-beta1, when a podcast or radio video opens on the car (that it opened, never which one);
- from 4.1.0-beta6, when the fix runs through Shizuku, the kind of installer is "shizuku", and if Android refuses the reinstall, only Android's fixed error code (for example `INSTALL_FAILED_USER_RESTRICTED`), never the rest of its answer.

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
- **Weather on the Clock screen** (5.0), only while that screen is up while driving and its "Weather" piece is
  on (Settings › Your car › While driving): the same request as above, the same rounding, only the picture and
  the temperature are shown. Turn the piece off and Layby doesn't ask.

## Screen behind the steering wheel (3.2)

On cars that let apps use the screen behind the steering wheel, Layby shows what plays and the next turn from
Google Maps, Waze, HERE or Sygic. It reads that turn from the navigation app's own notification on the phone,
using the same "notification access" as Music on the car. The Clock screen while driving (5.0) and, from 6.0.0-beta2, a small card at the top of Layby's driving screens show the same turn, the same way. The turn is only drawn on the car's screen: it isn't
stored or sent anywhere.

## Where to watch (3.2)

When you search for a film or series in **Find a film or series**, Layby sends **what you typed**, your
country (picked by you, or taken from the phone's mobile network or region) and the app's language to
Layby's own server (a Supabase function), which looks it up with [TMDB](https://www.themoviedb.org) (data by
JustWatch) and Streaming Availability and sends back where it's available. The answer is kept for 24 hours
under the search words, country and language only, so the same search isn't looked up twice; nothing says
who searched.

## Phone screen, sign-ins and installing (3.2.2)

- **Sound through the car** (Phone apps on the car, off unless you turn it on): while you share the phone's screen, Layby takes the shared app's sound and plays it on to the car. For this Android asks for audio access. The sound is only passed straight through: it is never recorded, kept or sent anywhere. Layby doesn't use the microphone.
- **"Signed in" next to each streaming service**: Layby checks on your phone whether that service has set its sign-in cookies in Layby's own browser. Nothing about it leaves the phone.
- **Fix for Android Auto / Install** (experimental): Layby downloads its own APK from this GitHub project, or copies the one already installed, and hands it to Android's installer. For this Android asks you to allow Layby to install apps; Layby only ever installs itself.

## Layby Premium (3.0)

Entering a Premium code sends the code and an anonymous fingerprint of your phone (a one-way hash, not the phone's ID) to Layby's Supabase project, to check it. Later checks of how long Premium lasts send only the same fingerprint (see below).

**Send full configuration.** Nothing leaves the phone until you tap it and pick where to send it (e-mail, chat…). It contains Layby's settings, phone and Android Auto versions, and the car screen diary: when the car screen opened, its size, errors, and (from 4.1.0-beta2) Live TV's back and home buttons and where the next few taps landed after closing a channel, to find touch problems. No passwords or sign-ins.

**Buying Premium (from 3.2.4-beta8).** Premium is bought in Layby's Ko-fi shop, or (from 17 December 2026) with a one-time Ko-fi tip of about €5 or more. Ko-fi sends Layby's server a notice of the order or tip; the server checks it, creates your code and emails it to the address you gave Ko-fi, using Resend. Layby's server keeps the Ko-fi transaction number, the amount, the currency, whether it was an order or a tip, and the code, not your name or email. Ko-fi's and Resend's own privacy policies apply to what you give them.

**Premium for a time and Ko-fi memberships (from 5.2.0-beta1).** Premium can be a code that lasts 1 month or 12 months, or a monthly Ko-fi membership. Twice a day, while the phone is online, Layby asks Layby's server until when this phone is Premium and which offers there are, sending only the same anonymous fingerprint of the phone; phones without Premium send nothing for this. From 6.0.0-beta2, phones with Premium for good ask too, once every 3 days and with the same fingerprint only, to learn whether their code was cancelled after a refund (then Premium is turned off on that phone); Premium from invites is never asked about. The reminders before and after the end are made on the phone itself. For a membership the server also keeps a one-way code (a SHA-256 hash) of the email address you gave Ko-fi, so that each monthly payment adds time to the same Premium code. It isn't the address and can't be turned back into it. The email address itself is still not kept.

**Invites (from 3.2.4-beta8).** Opening the Premium page asks Layby's server for this phone's invite code, using the same anonymous fingerprint. Entering a friend's invite code links the two fingerprints; the first time Layby then opens on your car screen, the server marks that invite as counted. Nothing else is sent: no names, numbers or contacts, and sharing your code is done by you, with the share menu. To stop invites being faked by a script (from 21 December 2026), when a friend enters an invite code the server also keeps a coded fingerprint of the network the phone is on: a one-way code of only the first part of the internet address, made with a secret key. It isn't the address and can't be turned back into it or into a place, and it's used only to check that the 2 friends who count come from 2 different networks and that one network doesn't use more than 3 invite codes a day.

## Layby 5.0: podcasts, your music, breaks and fuel prices (from 5.0.0-beta1)

- **Podcast search**: the words you type go to Apple's free podcast directory (iTunes Search) with your country
  (from the phone's region setting), and to Layby's own server (a Supabase function), which asks
  [Podcast Index](https://podcastindex.org). Layby's server keeps nothing about the search. Pasting an RSS
  address sends nothing to Layby.
- **Podcast episodes** come straight from each podcast's own server, like any podcast app: that server sees the
  phone's internet address. Which podcasts you follow, where you stopped and what you played stay on your phone.
- **My music** and the **photo frame**: Layby reads only the folders you pick with Android's folder picker. Songs
  and photos never leave the phone.
- **Break timer and EV mode**: the timer, the battery size and price you type, and the battery level, range and
  charging cable state your car shares with Android Auto stay on the phone. They are used only to show the
  break screen and the estimates, and dropped when the car disconnects.
- **Fuel prices (Italy)**: Layby sends the fuel you picked, self or served, and your position **rounded to about
  1 km** (or the town you typed, turned into a position by the phone's own geocoder) to Layby's own server
  (a Supabase database function), which answers with the cheapest stations nearby. Nothing is kept about who
  asked. The prices are the Ministry of Enterprises and Made in Italy's open data (MIMIT, IODL 2.0 licence),
  loaded by the server once a day. "Go" hands the station to your own navigation app.
- **Fuel prices in France (from 6.2.0)**: the same as Italy, through Layby's own server; the prices are the French
  government's open data (Licence Ouverte), loaded by the server three times a day.
- **Fuel prices in Spain (from 6.2.0)**: the phone's own geocoder (on most phones Google's) turns your rounded
  position into a province, and Layby asks the Spanish ministry's public service for that province's stations,
  directly from your phone. Only the province number reaches the ministry.
- **Stops ahead on the Clock screen (Italy and France)**, off until you turn it on (Settings › Your car › While driving ›
  Stops ahead): while you drive with that screen up, Layby sends its own server your position **rounded to about
  1 km**, your direction rounded to 10°, the fuel you picked and self or served, at most once a minute and only
  after you've moved about 2 km or turned. The server answers with the next stations and motorway service areas
  in that direction from the Ministry's open data; nothing is stored about the request.
- **Android Auto's media list**: from 5.0, Layby's radio, podcasts and music appear in Android Auto's own media
  screen by default. This sends nothing anywhere; you can turn it off in Settings.

## Films & series from your IPTV playlists (from 5.1.0-beta1)

Some IPTV playlists also list films and series. Layby reads that list from **your own playlist**, the same way it reads the live channels. It doesn't share your playlist, your login or what you watch with anyone.

- **Information about a title:** to show genres, plot, cast and ratings, Layby sends **only the title** (or the TMDB number the playlist gives), the year and your language to Layby's own server. The server looks the title up on **TMDB** and, for the IMDb rating, on **OMDb**, and keeps the answer for a week so the same title isn't asked again. Nothing about you, your device or your playlist is sent. The answer is also kept on your phone for a month.
- **Your lists** (favourites, Watch later, Keep watching and where you stopped a film) stay on your phone.
- **Downloads** go straight from your playlist's server to Layby's own space on your phone. They are deleted when you delete them in Downloads or uninstall Layby.

## OBD-II adapter (from 6.0.0-beta1, experimental)

Layby can read the engine's own data through an **OBD-II Bluetooth LE adapter** with an ELM327 chip that you plug into
your car's diagnostic socket yourself (see [Terms of use](TERMS.md) for the adapters we recommend). It is **off** until you
pick an adapter in Settings › While driving › OBD adapter.

- **Bluetooth permission:** to find and connect to the adapter, Android asks you to let Layby find and connect to nearby
  Bluetooth devices. Layby asks only when you tap *Search nearby*, and doesn't use it to work out where you are.
  On Android 11 and older, Android calls this the location permission, which Layby already uses for speed and weather.
- **What it reads:** only the standard OBD-II readings every car has to give: engine revs, coolant temperature, throttle,
  engine load, fuel level, outside air and the battery voltage. Layby **only reads**: it never sends a command that
  changes, codes or clears anything in the car (not even fault codes).
- **Stays on the phone, in memory only:** the readings. Layby asks for them only while the phone is connected to the
  car (or while the OBD adapter screen is open), shows them on the car screen and on that screen, and drops them when
  the trip ends. They are never written to storage.
- **Saved on the phone:** only the adapter's Bluetooth name and address, in Layby's settings, so it can connect again.
  *Forget this adapter* removes them. Like the rest of Layby's settings, they are part of Android's own device backup
  if you have it turned on.
- **Sent anywhere:** nothing. No reading, adapter name or address goes to Layby's server, to the usage statistics or to
  anyone else. The configuration report you can copy in Help & settings leaves them out too (from 6.0.0-beta2; in
  6.0.0-beta1 the adapter's address could appear in it).

## Free TV (from 6.0.0-beta2)

Free TV lists the official live pages of broadcasters for your country (the country Find a film or series uses), and opens them in Layby's web player, like a streaming service. The list is part of the app; Layby sends nothing to make it. A channel's page is loaded from the broadcaster's site like any website, and the broadcaster's own privacy policy and cookies apply there. Layby never stores or shares streams or playlists.

## Layby Web (getlayby.com/car, from 31 December 2026)

Layby Web is the version of Layby that runs in a car's web browser. It has no account and no statistics, and it sends nothing to Layby.

- **Saved in your browser only:** favourite stations, followed podcasts, playlist links, a playlist file you open, and your settings. They stay in that browser's storage. Settings › Delete removes them.
- **Location:** used in the browser for the speed, the cockpit and the driving lock (the app's rule: no video while driving; with no speed at all, video works with a note). It is not sent anywhere.
- **Radio:** your searches and your chosen country go to Radio Browser (radio-browser.info). The sound comes straight from each station.
- **Podcasts:** searches go to Apple's podcast directory (itunes.apple.com). Episodes come straight from each podcast's own feed.
- **Live TV:** the playlists you add are read straight from your provider's link or from your file. Layby includes no channels.
- **Send to car:** the setup goes in the part of the link after `#`, which browsers never send to a server. A playlist link can contain your provider login, so share the code only with your own car.
- **Pairing with a code (from 6.2.0):** when the car shows a code and your phone sends to it (Layby › Settings › Advanced › Send to Layby Web), your favourite stations, followed podcasts, Live TV playlist links (**with their logins**), units and language are locked on the phone with that code (AES-256) and wait on Layby's server (Supabase) for **at most 10 minutes**. The car takes them once and they're deleted. The server never gets the code, so it can't read them. Scanning the car's code uses the code scanner of Google Play services; Layby doesn't get the camera.
- **Premium (from 6.2.1):** a Premium code you type on Layby Web is checked with Layby's server together with a random number made for that browser, like a phone. From 6.2.2, if your phone has Premium, pairing also sends the phone's anonymous Premium fingerprint (the one-way hash used for Premium codes, never the phone's ID), so the car's browser can ask the server for the same Premium.
- **Libraries:** the page loads hls.js and qrcode.js from cdnjs.cloudflare.com.

## Backups

**Export everything** makes a file on your phone, in the place you pick; Layby sends it nowhere. It holds your Live TV sources as you entered them, usernames and passwords included, so they come back on a new phone: keep the file somewhere safe and don't share it. Sign-ins to websites, VPN logins and media server logins are never in it.

## Everything else

- Layby connects to the services you open, the same way a browser does. Their own privacy policies apply.
- It checks GitHub for new versions, and uses free public sources when you use those features: LRCLIB
  (lyrics), LibriVox and Project Gutenberg (books), ESPN and Jolpica (sports schedules and, on the Clock screen, live scores of the teams you follow).
- Radio (from 4.1.0-beta8): the station lists come from Radio Browser (radio-browser.info), which receives only what
  you ask for: your country (from the phone's region setting, not your location), a genre or the words you search.
  Layby doesn't use its play or vote counters, so it isn't told which stations you listen to. The sound comes
  straight from each station's own server, like a website you open. Favourites and recent stations stay on your phone.
- Radio covers (from 5.2.0-beta1): when a station announces the song ("Artist - Title"), Layby looks up its album cover
  on Apple's iTunes Search, sending only that artist and title, once per song; turn it off in Settings › Radio covers.
  For a station with no logo of its own, Layby shows the icon of the station's website through Google's favicon service,
  which receives only the website's name. Neither is told who is listening.
- Your sign-ins, playlists and settings stay on your phone. A settings backup is a file you save yourself.

Questions: open an issue on [GitHub](https://github.com/macchinina/layby/issues).
