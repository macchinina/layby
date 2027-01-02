<p align="center"><img src="docs/images/readme/banner.webp" width="100%" alt="Layby: a popcorn tub logo and the app's colour tiles (Radio, Podcasts, Live TV, Free TV, Cockpit, Send to car). Open source, MIT. Video only when parked."></p>
<p align="center"><b>Your streaming services, live TV, your own media, games and Spotify lyrics on the Android Auto screen, for when you're parked.</b></p>

<p align="center">
  <a href="https://github.com/macchinina/layby/releases/latest/download/Layby.apk"><img src="docs/download-button.svg" width="360" alt="Download the latest Layby APK"></a>
</p>
<p align="center">
  <a href="../../releases/latest"><img src="https://img.shields.io/github/v/release/macchinina/layby?label=latest&style=flat-square" alt="Latest version"></a>
  <a href="../../releases"><img src="https://img.shields.io/github/v/release/macchinina/layby?include_prereleases&label=beta&color=8E44AD&style=flat-square" alt="Latest beta version"></a>
  <a href="../../releases"><img src="https://img.shields.io/github/downloads/macchinina/layby/total?style=flat-square" alt="Total downloads"></a>
</p>
<p align="center">
  <a href="https://getlayby.com">getlayby.com</a> ·
  <a href="../../releases/latest">What's new</a> ·
  <a href="#beta-versions">Try the beta</a> ·
  <a href="docs/INSTALL.md">Install guide</a> ·
  <a href="docs/INSTALL.it.md">Italiano</a> ·
  <a href="docs/INSTALL.fr.md">Français</a> ·
  <a href="docs/INSTALL.es.md">Español</a> ·
  <a href="docs/INSTALL.de.md">Deutsch</a> ·
  <a href="docs/INSTALL.pl.md">Polski</a> ·
  <a href="docs/INSTALL.tr.md">Türkçe</a> ·
  <a href="docs/INSTALL.ar.md">العربية</a> ·
  <a href="https://ko-fi.com/macchinina">Support on Ko-fi</a>
</p>
<p align="center"><sub>Install it with AAAI, AA Enabler, UnknownAuto or KingInstaller so Android Auto shows it (see the install guide). New, experimental: Layby can also try to fix this itself with <b>Fix now</b>. Automatic updates: <a href="docs/INSTALL.md#automatic-updates-with-obtainium-optional">Obtainium</a>. No Android Auto (Tesla, Volvo, Polestar…)? Open <a href="https://getlayby.com/car">getlayby.com/car</a>.</sub></p>

<p align="center">
  <a href="#screenshots"><img src="docs/images/readme/tile-watch.webp" width="31%" alt="Watch: streaming, Live TV, your media"></a>
  <a href="#features"><img src="docs/images/readme/tile-listen.webp" width="31%" alt="Listen: Spotify lyrics, radio, podcasts"></a>
  <a href="#games-parked-your-phone-is-the-controller"><img src="docs/images/readme/tile-play.webp" width="31%" alt="Play: games with your phone as the controller"></a>
</p>
<p align="center">
  <a href="#screenshots"><img src="docs/images/readme/tile-cockpits.webp" width="31%" alt="Cockpits: 17 looks with live speed"></a>
  <a href="#layby-web-for-cars-without-android-auto"><img src="docs/images/readme/tile-web.webp" width="31%" alt="Layby Web: in the car's browser"></a>
  <a href="#install"><img src="docs/images/readme/tile-install.webp" width="31%" alt="Install: ready in a few steps"></a>
</p>

---

> 🧪 **An experiment, built with Claude.** Layby was designed and written together with
> [Claude](https://claude.ai), Anthropic's AI assistant. I'm just trying it out and sharing it in case it's
> useful to someone else. Expect rough edges, and feel free to open an issue.

Layby turns your car's Android Auto display into a big screen for the moments you're stopped: waiting
for someone, charging, or taking a break. Watch your streaming services' own websites, live TV from your
playlists, your Plex, Jellyfin, Emby or Kodi library, or the videos on your phone; follow Spotify with lyrics
in time with the song; listen to free audiobooks with the text following along; play games with your phone
as the controller, alone or online with friends; or just look at a calm screensaver or one of 17 Spaceship
cockpits. You sign in to your services once on the phone, and the car screen uses the same sign-ins.
Free and open source, in nine languages, for cars with a touchscreen or a knob or touchpad.

> **Parked use only.** Layby hides videos and web pages as soon as the car moves (the sound keeps playing).
> There is no setting to turn this off, by design. The only thing shown while moving is Spaceship mode's calm
> drive view: speed, heading, odometer and the like, with no animations.

## Screenshots

What Layby looks like on an Android Auto screen (example content: the song, channels and teams are made up; the book is public domain).

| | |
|---|---|
| ![Home screen with your teams, tiles and the moving background](docs/screenshots/01-home.png) | ![Spotify with lyrics in time with the song](docs/screenshots/02-spotify-lyrics.png) |
| **Home:** next games, your tiles in your order (now with Phone videos and Spaceship mode), calm moving background | **Spotify:** lyrics in time with the song, Spotify's own buttons, the song's video |
| ![Spotify up next, library and search](docs/screenshots/03-spotify-up-next.png) | ![A free audiobook with its text following along](docs/screenshots/04-books.png) |
| **Up next · Library · Search** without leaving the lyrics | **Books:** free classics read aloud, the text follows along |
| ![Live TV with favourites and the guide](docs/screenshots/05-live-tv.png) | ![While driving: picture hidden, sound keeps playing](docs/screenshots/06-while-driving.png) |
| **Live TV:** your playlists, favourites, guide | **While driving:** picture hidden, sound keeps playing, one tap to the drive view |
| ![Spaceship mode, Rosso GT cockpit: speed dial, artificial horizon, G-force, weather and trip](docs/screenshots/12-cockpit-gt.png) | ![Drive view while moving: speed, heading, odometer, fuel and range](docs/screenshots/09-drive-view.png) |
| **Spaceship mode:** 17 cockpits to pick from: speed, horizon, G-force, weather and trip (parked) | **Drive view:** the calm version while moving: real car speed, heading, odometer, fuel and range |
| ![Phone videos: the videos saved on your phone as a grid](docs/screenshots/10-phone-videos.png) | ![The cockpit picker: futuristic, classic and cartoon looks](docs/screenshots/11-cockpit-picker.png) |
| **Phone videos:** the videos saved on your phone, picking up where you stopped | **Pick a cockpit:** futuristic, classic GT and cartoon looks |
| ![Neon 1985 cockpit with a digital speedometer and date displays](docs/screenshots/13-cockpit-neon.png) | ![Cartoon Roadster cockpit with a bouncy speedometer](docs/screenshots/14-cockpit-cartoon.png) |
| **Neon 1985:** glowing digits and date displays | **Cartoon Roadster:** for the kids in the back |
| ![The Clock screen while driving: a big clock, the date, the weather, and the next fuel station and motorway service area ahead](docs/screenshots/31-clock-stops.png) | ![The side panel on a wide screen: Layby's home with Now playing beside it](docs/screenshots/32-side-panel.png) |
| **Clock while driving** (new in 5.0): a calm clock, date and weather; the next fuel station and service area ahead (Italy); music controls | **Side panel** (new in 5.0, wide screens): Now playing, Clock and break or Charging beside what you're using |

### Games (parked, your phone is the controller)

| | |
|---|---|
| ![Kart racing on a seaside track](docs/screenshots/15-kart.png) | ![Choosing a kart driver](docs/screenshots/16-kart-drivers.png) |
| **Kart:** race the computer or friends online; tilt the phone to steer | **Pick your driver,** each with their own speed and handling |
| ![Online Briscola with a friend](docs/screenshots/17-briscola-online.png) | ![Burraco with a partner against two computer players](docs/screenshots/18-burraco.png) |
| **Briscola** against the computer or a friend online; your cards stay on your phone | **Burraco** with a partner, against the computer or online |
| ![High scores for today, this week, this month and this year](docs/screenshots/19-high-scores.png) | ![Snake](docs/screenshots/20-snake.png) |
| **High scores** by day, week, month and year | **Snake** |
| ![Who is it? Your board of faces, your secret person and the questions asked so far](docs/screenshots/25-who-is-it.png) | ![Four in a row against the computer](docs/screenshots/26-four-in-a-row.png) |
| **Who is it?**: ask yes/no questions on the phone to find the other player's secret face, against the computer or online | **Four in a row** against the computer |
| ![Tanks: two tanks in an arena with walls](docs/screenshots/27-tanks.png) | ![Racer: dodge the traffic on a highway at speed](docs/screenshots/28-racer.png) |
| **Tanks:** a duel in an arena with walls | **Racer:** dodge the traffic, with a boost on A |

**On the phone:** sign in once, pick your services, teams and extras; the car uses the same settings.

<img src="docs/screenshots/07-phone-app.png" alt="Layby's phone settings: Live TV, streaming services, My media, My teams, screensaver, phone screen, videos and apps on the car, car screen size and tiles, cockpit look, F1 team radio, games and retro console" width="300"> <img src="docs/screenshots/23-phone-settings.png" alt="Help and settings: Premium, music on the car, night mode, km/h or mph, the screen behind the steering wheel, language, beta versions, advanced settings, reporting a problem and privacy" width="300">

| VPN for Layby | My media | Screensaver |
|---|---|---|
| <img src="docs/screenshots/21-phone-vpn.png" alt="VPN for Layby: only Layby's pages and Live TV go through your VPN; WireGuard, SOCKS5 or HTTP providers" width="200"> | <img src="docs/screenshots/22-phone-my-media.png" alt="My media: add your Plex, Jellyfin, Emby or Kodi server" width="200"> | <img src="docs/screenshots/24-phone-screensaver.png" alt="Screensaver videos: day, sunset and night drives, plus your own videos" width="200"> |
| Only Layby's pages and Live TV go through your VPN (WireGuard, SOCKS5 or HTTP) | Your own Plex, Jellyfin, Emby or Kodi on the car | Calm driving videos by the clock, or your own |

**New in 5.0:**

| While driving | Explore | Settings |
|---|---|---|
| <img src="docs/screenshots/33-phone-while-driving.png" alt="While driving: start with the music bar, the cockpit or the clock; clock style; what it shows: date, weather, stops ahead, music" width="200"> | <img src="docs/screenshots/34-phone-explore.png" alt="Explore: Live TV, streaming services, find a film, my media, phone videos, radio, podcasts and my music" width="200"> | <img src="docs/screenshots/35-phone-settings-5.png" alt="Settings: your car, while driving, sections, tiles, permissions, music on the car and Android Auto's media list" width="200"> |
| Music bar, cockpit or clock; the clock's style, pieces and background | Everything to watch and listen to in one place | Your car first, then how Layby works on it |

| Layby Premium | Beta versions |
|---|---|
| <img src="docs/screenshots/30-phone-premium.png" alt="Layby Premium: 1 month, 12 months or a monthly membership on Ko-fi, or free by inviting 2 friends" width="200"> | <img src="docs/screenshots/29-phone-beta-versions.png" alt="The Beta versions switch, All versions, backup and restore" width="200"> |
| 1 month (€3), 12 months (€25) or a monthly membership (€3) on Ko-fi, or free by inviting 2 friends; Layby stays free | One switch to get every beta as an update |

## Layby Web: for cars without Android Auto

**[getlayby.com/car](https://getlayby.com/car)** opens Layby in the car's own web browser: Tesla, Volvo and Polestar, Rivian, and any car or tablet with a modern browser. Nothing to install.

- **Radio** from Radio Browser, with a green mark for stations that also have video, and favourites
- **Podcasts** (Apple's directory or any RSS link), with audio and video episodes and YouTube links
- **Live TV** from your own M3U playlists, and **Free TV**: the official live pages of broadcasters
- **Cockpits:** the app's 17 looks, fed by the browser's speed and heading
- **Send to car:** set it up on your phone and send it to the car with a QR code. No account, and nothing goes to a server: the setup sits in the part of the link after `#`
- Steering-wheel and media buttons, screen kept on while playing, rotary knob and arrow-key control, Night and Day looks

Same driving rule as the app: video stops when the car moves, and a radio with a picture goes on as sound only. Layby Web has no account and no statistics; see the [privacy details](docs/PRIVACY.md#layby-web-getlaybycomcar-from-31-december-2026).

| Wide screen (Tesla) | Tall screen (Volvo) | Phone |
|---|---|---|
| <img src="docs/screenshots/40-web-landscape.webp" alt="Layby Web on a wide car screen: side menu, clock, now playing and six colour tiles" width="420"> | <img src="docs/screenshots/41-web-portrait.webp" alt="Layby Web on a tall car screen: clock, now playing, tiles and bottom bar" width="200"> | <img src="docs/screenshots/42-web-phone.webp" alt="Layby Web on a phone, for setting up before sending to the car" width="140"> |

<img src="docs/screenshots/43-web-cockpit.webp" alt="A Layby cockpit in the car's browser" width="640">

## Features

- **Your services as tiles.** Search a list of popular web players by country, or add any website.
  Each tile opens the service's own website, like a browser bookmark.
- **Per-service settings.** Tap a service to switch between its computer and phone website, or
  reset its sign-in without touching the others.
- **Continue watching.** The last thing you watched on each service, one tap to resume.
- **Live TV player (bring your own playlist).** M3U links and Xtream logins, with:
  - automatic backups: if a channel fails on one playlist, the same channel on the next one takes over;
  - TV guide (XMLTV), channel logos, countries, groups, favourites and folders;
  - quality choice when a channel comes in several versions;
  - audio and subtitle selection, Chromecast, "open in another player app";
  - recording now or later, saved to the phone's *Movies › Layby Recordings* folder;
  - alerts when a playlist is about to expire or stops working.
  
  **Layby contains no channels or playlists.** You must have the rights to anything you load.
- **Spotify lyrics on the car.** The Spotify tile follows what Spotify is playing and shows the song's
  lyrics in time with the music, from the open [LRCLIB](https://lrclib.net) database (where available), with
  play/pause and skip. A button also shows Spotify's own app, with its own lyrics view, on the car screen.
  Needs "notification access" (one switch in Layby's phone app).
- **Books read aloud.** Free public-domain audiobooks from [LibriVox](https://librivox.org), with the
  book's text and pictures from [Project Gutenberg](https://www.gutenberg.org) following along chapter by
  chapter. Filter by language, genre and length, search by title or author, resume where you stopped.
- **My teams.** Pick teams or whole competitions (football leagues, Formula 1 or your F1 team, NBA, NFL,
  NHL, MLB): the home screen shows each one's next game or session.
- **Your order.** Put the car screen's tiles in the order you like and hide the ones you don't use.
- **Sections** (from 4.0). One switch for each part of Layby: Live TV, streaming, Continue watching, My media, music, phone videos, books, games, retro console, cockpit, screensaver, phone apps and sport. A section you turn off disappears from the car and from the phone app, and comes back as it was when you turn it on again. Video while moving has no switch: it is always off.
- **Your phone apps on the car.** Add any app from your phone as a tile: tapping it opens the app and
  shows the phone screen on the car display (parked only).
- **Optional ad and tracker blocking** for the websites shown in Layby (off by default).
- **Phone screen on the car.** Shows your phone's screen on the car display, for example to play a
  game-streaming app with a Bluetooth controller (parked only).
- **Screensaver.** Slow aerial videos that follow the time of day. Switch any of them off, or add
  your own videos from the phone or a web link.
- **Driving mode.** When the car moves, the picture is replaced by big *Play/Pause* controls and a
  shortcut to Spotify, if installed.
- **Phone app** to sign in, manage services and playlists, and watch Live TV on the phone itself.
- **In your language.** The app and the games are in English, Italian, Spanish, German, Polish, French,
  Turkish, Arabic and Simplified Chinese, set in *Help & settings › Language*. The install
  guide is in the first eight.
- **Update notice.** Layby tells you when a new version is out (on the phone and on the car's home screen);
  installing always happens on the phone.

**New in 4.0**

- **Sections:** one switch for each part of Layby on the phone; what you turn off leaves the car and the phone app.
- **Car Park Chase (8-bit),** a new game: pick up every coin and dodge the wardens.
- **Easier games:** every game starts on Easy, and Easy and Normal are gentler. Game Over can't be skipped by a press made while playing.
- **Steering-wheel next/previous change channel** on Live TV.
- **Fix now:** no crash on renamed installs; on OPPO, Nothing and Motorola Layby leads with the installer apps.
- **The popcorn-tub icon,** themed on Android 13+.
- **Premium codes arrive by email automatically** for the Ko-fi shop and for tips of €5 or more; or free with 2 friends.
- **Installed from an F-Droid app or Obtainium?** Layby leaves updates to it.

**New in 3.2**

- **Live TV fills the whole car screen** while a channel plays; the player's close button or the car's back button bring the sidebar back.
- **Find a film or series:** search a title and see which of your services has it in your country.
- **Fits beside Android Auto's side panel** on wide car screens, instead of running under it.
- **A music player in Spaceship mode:** big while parked, compact while driving.
- **Tidier Help & settings,** with a **setup check** (how Layby was installed, Android Auto version, notification access, location) and **questions and answers** in *Advanced settings and help*.
- **Live TV:** playlists with their own browser or referrer headers, and Rai links, now play.
- **Simplified Chinese** for the app and the games.
- **Retro console on its own home tile,** with a picture of each console on its game list, and the phone's controller taking the look of the console being played. A game that reloads by itself comes back where it was.
- **Music on the car:** a centred player in the album's colours, a readable playlist list, and Spotify's recently played songs where Spotify shares them.
- **Cockpits:** the gear is shown again; choose the look from the phone (*Cockpit look*), with F1 team radio in the row beside it.
- **The screen behind the steering wheel** shows what's playing and the next turn, on cars that let apps use it.
- **Android Auto's bar along the bottom** of wide, short screens no longer covers Layby's content.
- **A warning on the phone when Android Auto will hide Layby** (installed or updated without the installer), with how to fix it.
- **Games open on a start screen** with a START button (on the phone or the car), and an ⓘ on the phone with each game's modes.
- **Screensaver:** choose the video on the phone; it plays on the car when you're parked.
- **The cockpit stays above the music strip,** so no dial or look is hidden under it.
- **Clear "Continue watching"** now empties it at once, on the phone and the car.
- Fixes: the driving screen reaches every car screen, reversing counts as moving, the driving lock stays on through a quick Android Auto reconnect, Spotify's player no longer freezes, no black band on some cars, crash fixes on Android 16.

**New in 3.0**

- **17 cockpits in Spaceship mode:** futuristic, classic GT and cartoon looks, with a picker on the car screen.
- **Games on the car, your phone as the controller** (parked): Kart with tilt steering, Briscola and Burraco against the computer or friends online, Frontline (a 5 vs 5 flag battle), Air hockey, Bumper sumo, Car Park Chase (8-bit), Snake, Four in a row, Tanks, Tilt racer and more. Easy, Normal and Hard levels; every game starts on Easy. One free game a day; all of them with Premium.
- **Fill the screen:** a button stretches the video over the whole car display; long-press to choose which part stays in view.
- **Sound and picture in sync:** if the car plays sound ahead of the picture, set a small delay in Help & settings › Advanced settings and help.
- **VPN for Layby:** send only Layby's pages and Live TV through your own VPN (WireGuard, SOCKS5 or HTTP); the rest of the phone is untouched.
- **Layby Premium:** in 2.0, €5 once in Layby's Ko-fi shop; from 6.0, 1 month, 12 months or a monthly membership (see above). Free when 2 friends join with your invite code (from 4.0). Layby itself stays free and open source.

**New in 2.0**

- **Share › Layby:** share a link from YouTube, a browser or any app and it opens on the car screen.
- **Steering-wheel buttons** control what plays in Layby (play/pause; skip 30 s forward / 10 s back; audiobook chapters).
- **Phone videos:** a car tile that plays the videos saved on your phone and remembers where you stopped.
- **Spaceship mode:** a just-for-fun cockpit of the phone's sensors and the car's speed, with a calm drive
  view while moving (real speed, heading, odometer, fuel and range where the car shares them).
- **Help & settings:** Premium, music on the car, language, beta versions and Report a problem. The technical
  settings (VPN, sound sync, ad blocking, Simple controls), the setup check, questions and answers, diagnostics
  and backup are one tap further, in *Advanced settings and help* (from 3.2.1).
- **The song's video on the Spotify screen** now fills its area and is controlled by Play/Pause and the car's buttons.
- **Retro console** (Premium): play NES, Game Boy, Game Boy Color and Game Boy Advance games you own, with the phone (or a gamepad) as the controller. Layby includes no games.
- **My media** (Premium): your own Plex, Jellyfin, Emby or Kodi library on the car, played in Layby's player, with Continue watching kept in step.
- **World high scores** for Snake and Tilt racer: today, this week, this month and this year.

### Beta versions

<a href="../../releases"><img src="https://img.shields.io/github/v/release/macchinina/layby?include_prereleases&label=latest%20beta&color=8E44AD&style=flat-square" alt="Latest beta version"></a>

Test versions of the next release come out often, sometimes several a day. To get them, turn on
*Settings › Updates and privacy › Beta versions* in Layby's phone app: Layby then offers each new beta as an update. Or
download one yourself from the [**Releases**](../../releases) page: betas are the ones marked *Pre-release*
(GitHub sorts them by name, so check the number: beta13 is newer than beta9). Install a beta over your current Layby like any update; to go back, turn the switch
off and install the latest finished version over it. Betas can have rough edges: please
[open an issue](../../issues/new) if something breaks.

**Layby Premium has changed:** Premium is now [1 month (€3)](https://ko-fi.com/s/4eccaa0ef8), [12 months (€25)](https://ko-fi.com/s/5aef7e7432) or a [monthly Ko-fi membership (€3)](https://ko-fi.com/macchinina/tiers). **If you already have Premium, it stays yours for life.**

**Layby Web** (31 December 2026, at [getlayby.com/car](https://getlayby.com/car)): Layby in the car's browser for cars without Android Auto (Tesla, Volvo, Polestar…): radio, podcasts, Live TV, Free TV, cockpits, and Send to car by QR code. See [Layby Web](#layby-web-for-cars-without-android-auto).

**Layby 6.2.1** (2 January 2027): the **cockpit** no longer shrinks when music plays (no black band under it), and **Send to Layby Web** brings your stations and podcasts with their names and pictures.

**Layby 6.2.0** (2 January 2027): **Send to Layby Web** (the car's browser shows a QR code, Layby on the phone sends your stations, podcasts, playlists and settings, locked with that code, for at most 10 minutes; see [privacy](docs/PRIVACY.md)); a **Live TV channel editor** (rename, own logo, hide, move); **fuel prices in France and Spain** as well as Italy; Settings tidied up (the car in **Explore › Your car**, new **Advanced** and **Maintenance** pages).

**Layby 6.1.0** (2 January 2027) is the finished version of the 6.1 betas: the touchpad on the phone (#42), the set-up question about the car's screen, Brazilian Portuguese (#66), more sports (#63), video podcasts, radio by country and genre, and Live TV that starts again by itself after a tunnel (#61).

**Layby 6.1.0-beta6** (1 January 2027, test version, in Releases): the **set-up guide** asks how you use the car's screen. With a knob or touchpad, Simple controls turn on straight away; without Android Auto, it points you to Layby Web.

**Layby 6.1.0-beta5** (1 January 2027, test version, in Releases): **Live TV** starts the same channel again by itself when the network comes back after a tunnel or an underground car park, and failures with no network no longer mark your playlist as not working.

**Layby 6.1.0-beta4** (1 January 2027, test version, in Releases): a **touchpad** on the phone that moves a pointer on the car screen, for cars with a knob (parked only); Layby in **Brazilian Portuguese**; A-League Men in My teams. **In 6.1.0-beta3:** more sports in **My teams** (rugby, cricket, more football leagues, WNBA) and fixes from a new stress test (memory after unplugging, huge M3U playlists).

**Layby 6.1.0-beta2** (31 December 2026, test version, in Releases): **radio** by country (like Free TV) and genre, with **Only stations with video** that asks Radio Browser directly; a **YouTube** button on every podcast episode (its own video or a search); on tall car screens (Volvo, Polestar) the side panel goes under the main area; a **Free TV** tile on the Launchpad, and Free TV off the car home unless you turn it on; after the Android Auto fix, **Not in the car?** shows Android Auto's Unknown sources as plan B.

**Layby 6.1.0-beta1** (31 December 2026, test version, in Releases): **video podcasts** on the car when parked, a **YouTube** button for episodes that link their video, **radio with video** (green Video mark, Only stations with video), miles shown right in the cockpits (#62), phone text that stops growing at 1.3× on huge fonts, and Live TV status in your language.

**Layby 6.0.1** (30 December 2026) is the finished version of the 6.0 betas, with a few last fixes (an audiobook still loading when you unplug no longer plays on the phone; a title from "Find a film or series" no longer opens after you unplug or drive off; the Premium and update notices no longer replace each other). **Layby Premium has changed:** Premium is 1 month (€3), 12 months (€25) or a monthly Ko-fi membership (€3); **if you already have Premium, it stays yours for life**, and without Premium 3 streaming services of your choice stay free on the car. New in 6.0: **Free TV** by country (where you are first, then your language's country, every other country clearly named); the **next turn** of Google Maps or Waze on every driving screen; **YouTube as the screensaver**; the tall Player widget, a timeline and Fit / Fill / Stretch for films and Live TV; cockpit updates and the experimental **OBD-II adapter** (see [privacy](docs/PRIVACY.md) and [terms](docs/TERMS.md)). Fixes: **updates no longer make Android Auto hide Layby** on phones that ignore the Google Play label (Layby updates through Shizuku there, or asks first); IPTV links refused by the server load through Xtream; Premium codes work even if a translator changed the word LAYBY; labels fit on phones with a large font; safer backup import. Layby shows only "What's playing" in the car? See the [step-by-step fix](docs/INSTALL.md#in-the-car-layby-opens-only-as-an-audio-app).

**Layby 5.2.0** (28 December 2026) is the finished version of the 5.1 and 5.2 betas. Also new in 5.2.0: cockpits fill wide car screens, and the Music screen fits short ones. **In 5.2.0-beta3:** ▶ in the car resumes a music app paused under Layby instead of starting the radio; scheduled Live TV recordings keep their channel after the M3U title fix; Premium fixes for time codes and the "Premium is changing" notice. **In 5.2.0-beta2:** fixes for Huawei phones (opening a link no longer closes Layby) and vivo phones (the Android Auto fix starts with Shizuku); recordings no longer close Layby when Android 15 has used up its daily background time; M3U titles with commas stay whole. **In 5.2.0-beta1:** **radio** shows the album cover of the song on air and the station's own logo, and is now first under Listen on the car home; the Android Auto **media card** is never grey (it shows your last station, and ▶ plays it); **Brightness at night** in Settings for car screens that were too dark at midday; **Layby Grand Prix** gets tyre smoke, boost flames, speed streaks, sun glare and water splashes, with original game music and race commentary in 9 languages. Also in the 5.1 betas: the Clock screen editor with drag and drop, Phone videos, Continue watching with the platform, a **Films & series** tile next to Live TV from your own IPTV playlists (Layby Premium), your own Clock screen with a live score and your next game, and the side panel's **Now playing**.

**Layby 5.0.0** is the finished version of the 5.0 betas: a new phone app and set-up guide; the car home in families (Watch, Listen, Play, Relax); Home, Music, Cockpit and Clock buttons on the car screen, with only the home shown while driving in Home mode; the calm Clock screen with weather and, in Italy, the next fuel station and service area ahead; Fit, Fill or Stretch for full-screen video; a side panel on wide screens; podcasts, your music and the Break screen; EV mode and Italian fuel prices; Live TV with IPTV playlists and Select all; and Google Maps keeps the screen behind the steering wheel unless you give it to Layby in Settings › Car screen. Layby 4.1.0 is the finished version of the 4.1 betas: internet radio, the set-up guide and Sign in on your phone, painted cockpits that fit your car's screen, painted F1 race wheels with recorded team radio, Fix with Shizuku and the LSPosed / Vector module.

## Privacy

Layby has no ads of its own and no advertising tracking. From 2.1 it sends **anonymous usage statistics**
(which features and built-in services are used, car session length, crashes, versions), on by default with a
switch to turn them off. It never sends web addresses, what you watch, sign-ins, what you type or your
location. Details: [docs/PRIVACY.md](docs/PRIVACY.md).

## Requirements

- An Android phone with Android 8 or newer and Android Auto.
- A car or head unit with Android Auto. A touchscreen is best; for knob or touchpad cars there is *Simple controls* (from 3.1).
- **A way to install apps that Android Auto will show** (see below). Layby isn't on the Play Store:
  Google currently doesn't allow video and web apps on Android Auto in phones' Play Store listings.

## Install

1. Download the latest `Layby-vX.Y.Z.apk` from the [**Releases**](../../releases) page.
2. Install it with a tool that installs apps the way the Play Store does, so Android Auto shows them.
   Common choices are **AAAI** (free, open source, has Layby in its catalogue), **AA Enabler** or **UnknownAuto**. Android Auto's own "Unknown sources"
   option is not enough for this kind of app.
3. In Android Auto, turn on developer mode (*Settings → Android Auto → tap Version 10 times*), then
   in the ⋮ menu → *Developer settings* turn on **Unknown sources**.
4. Android Auto → **Customise launcher** → tick **Layby**.
5. Open **Layby on the phone**: pick your services and sign in to each one once.

**Layby's own fix (experimental, an alternative, not the usual way).** If you installed Layby by just tapping the
file, open it: a yellow warning says *Android Auto is hiding Layby*. Tap **Fix now** and Layby reinstalls itself the
way Android Auto expects, keeping your settings. It works on many phones but not all (some Xiaomi, Honor and realme
phones ignore it); if Layby then says it didn't work, use an installer as above.

Updates: install the new APK over the old one, **without uninstalling**. Your sign-ins and settings stay. Inside
Layby, the update banner's **Install** button does this the same way as *Fix now*.

**Layby installed but not showing in Android Auto?** Android Auto remembers apps it rejected:
1. Uninstall Layby.
2. *Settings → Apps → Android Auto → Storage → Clear cache*.
3. Reinstall with AA Enabler or UnknownAuto; if it still doesn't appear, try **KingInstaller**
   (its Shizuku mode works on more phones).
4. Open Layby on the phone once, then check *Customise launcher*. Install every update the same way.

More detail and troubleshooting: [docs/INSTALL.md](docs/INSTALL.md), also in [Italiano](docs/INSTALL.it.md), [Français](docs/INSTALL.fr.md), [Español](docs/INSTALL.es.md), [Deutsch](docs/INSTALL.de.md), [Polski](docs/INSTALL.pl.md), [Türkçe](docs/INSTALL.tr.md) and [العربية](docs/INSTALL.ar.md).

## Official downloads only

**Layby is free.** The only official places to get it are this page
([Releases](https://github.com/macchinina/layby/releases)) and [getlayby.com](https://getlayby.com).
Because Layby is open source, other people can build their own apps from its code, and some sell them.
Those apps are **not Layby**: we don't make them, check them or support them, we don't share their
choices (paid licences, bundled channel lists, their own servers), and we're not responsible for them or
for any change they make. Premium codes from Layby work only in Layby.

## Good to know

- **In the car Layby shows only "What's playing" or a radio list?** Android Auto is hiding Layby's car screen. Follow the [step-by-step fix](docs/INSTALL.md#in-the-car-layby-opens-only-as-an-audio-app) ([in italiano](docs/INSTALL.it.md#in-auto-layby-si-apre-solo-come-app-audio)).
- **Picture quality.** Some services (for example those using Widevine DRM) limit apps like Layby to
  standard definition, and a few refuse to play inside apps at all. That's the service's choice.
- **A service stops after a few seconds or says the session expired?** In *Your services*, tap it,
  press **Reset sign-in**, sign in again, and if needed untick *Use the computer version*.
- **Google can change Android Auto at any time.** An update may stop third-party apps like this from
  appearing until a new way is found.
- **Blocking ads everywhere on the phone.** Besides Layby's own switch, you can set Android's Private DNS
  (*Settings → Connections → More connection settings → Private DNS*) to an ad-blocking service such as
  `dns.adguard-dns.com`. It then applies to all apps, Layby included.
- **Recordings** work only for streams without copy protection. Layby never tries to get around DRM.

## Building from source

Open the folder in Android Studio, or run `./gradlew assembleRelease` (JDK 17).
Every push builds an APK on GitHub Actions; tagging `vX.Y.Z` publishes a release.
See [docs/RELEASING.md](docs/RELEASING.md).

## Support the project

Layby is free and open source. If you find it useful, you can [buy me a coffee](https://ko-fi.com/macchinina)
☕. It's entirely optional: the app is the same for everyone.

## Credits

Icons: [Material Symbols](https://fonts.google.com/icons) by Google, Apache License 2.0.

## Legal

- Layby is released under the [MIT License](LICENSE) and provided **"as is", without warranty of any
  kind**. You use it at your own risk and are responsible for following the law and your car maker's
  guidance. Never watch video while driving.
- Apps built from Layby's code by others are not Layby and are not endorsed by its authors; the MIT License lets anyone reuse the code, but not present their app as Layby or as ours.
- Layby is not affiliated with, endorsed by or sponsored by Google, Android Auto, or any streaming
  service. Names of services are used only to identify their websites; all trademarks belong to their
  owners.
- Layby does not provide, host, link to or recommend any TV channels or playlists.
- Third-party components and media: see [NOTICE.md](NOTICE.md).
