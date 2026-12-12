<p align="center"><img src="docs/logo.svg" width="140" alt="Layby logo: a little drive-in movie screen behind a striped kerb"></p>

<h1 align="center">Layby</h1>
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
<p align="center"><sub>Install it with AA Enabler, UnknownAuto or KingInstaller so Android Auto shows it (see the install guide).</sub></p>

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
Free and open source, in eight languages (nine in the beta, with Simplified Chinese), for cars with a touchscreen or a knob or touchpad.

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
| **Who is it?** (beta): ask yes/no questions on the phone to find the other player's secret face, against the computer or online | **Four in a row** against the computer |
| ![Tanks: two tanks in an arena with walls](docs/screenshots/27-tanks.png) | ![Racer: dodge the traffic on a highway at speed](docs/screenshots/28-racer.png) |
| **Tanks:** a duel in an arena with walls | **Racer:** dodge the traffic, with a boost on A |

**On the phone:** sign in once, pick your services, teams and extras; the car uses the same settings.

<img src="docs/screenshots/07-phone-app.png" alt="Layby's phone app: Live TV, streaming services, My teams, extras, car screen settings, Spaceship mode and help" width="300">

| VPN for Layby | My media | Settings | Screensaver |
|---|---|---|---|
| <img src="docs/screenshots/21-phone-vpn.png" alt="VPN for Layby: only Layby's pages and Live TV go through your VPN; WireGuard, SOCKS5 or HTTP providers" width="200"> | <img src="docs/screenshots/22-phone-my-media.png" alt="My media: add your Plex, Jellyfin, Emby or Kodi server" width="200"> | <img src="docs/screenshots/23-phone-settings.png" alt="Help and settings: Premium, language, VPN, Spotify lyrics, sound and picture in sync, ad blocking" width="200"> | <img src="docs/screenshots/24-phone-screensaver.png" alt="Screensaver videos: day, sunset and night drives, plus your own videos" width="200"> |
| Only Layby's pages and Live TV go through your VPN (WireGuard, SOCKS5 or HTTP) | Your own Plex, Jellyfin, Emby or Kodi on the car | Language, VPN, Spotify lyrics, sound and picture in sync, ad blocking | Calm driving videos by the clock, or your own |

| Layby Premium | Settings in the beta | Beta versions |
|---|---|---|
| <img src="docs/screenshots/30-phone-premium.png" alt="Layby Premium: a thank-you for a contribution of any amount on Ko-fi" width="200"> | <img src="docs/screenshots/31-phone-settings-beta.png" alt="Help and settings in the beta: eight languages and the Simple controls switch for cars with a knob or touchpad" width="200"> | <img src="docs/screenshots/29-phone-beta-versions.png" alt="The Beta versions switch, All versions, backup and restore" width="200"> |
| A thank-you for a contribution of any amount on Ko-fi; Layby stays free | Eight languages and *Simple controls* for knob or touchpad cars | One switch to get every beta as an update |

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
  Turkish and Arabic (Simplified Chinese too in the beta), set in *Help & settings › Language*. The install
  guide is in the first eight.
- **Update notice.** Layby tells you when a new version is out (on the phone and on the car's home screen);
  installing always happens on the phone.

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

**New in 3.0**

- **17 cockpits in Spaceship mode:** futuristic, classic GT and cartoon looks, with a picker on the car screen.
- **Games on the car, your phone as the controller** (parked): Kart with tilt steering, Briscola and Burraco against the computer or friends online, Snake, Four in a row, Tanks, Tilt racer and more. One free game a day; all of them with Premium.
- **Fill the screen:** a button stretches the video over the whole car display; long-press to choose which part stays in view.
- **Sound and picture in sync:** if the car plays sound ahead of the picture, set a small delay in Help & settings › Advanced settings and help.
- **VPN for Layby:** send only Layby's pages and Live TV through your own VPN (WireGuard, SOCKS5 or HTTP); the rest of the phone is untouched.
- **Layby Premium:** a thank-you for a contribution of any amount on Ko-fi. Layby itself stays free and open source.

### Beta versions

<a href="../../releases"><img src="https://img.shields.io/github/v/release/macchinina/layby?include_prereleases&label=latest%20beta&color=8E44AD&style=flat-square" alt="Latest beta version"></a>

Test versions of the next release come out often, sometimes several a day. To get them, turn on
*Help & settings › Beta versions* in Layby's phone app: Layby then offers each new beta as an update. Or
download one yourself from the [**Releases**](../../releases) page: betas are the ones marked *Pre-release*
(GitHub sorts them by name, so check the number: beta13 is newer than beta9). Install a beta over your current Layby like any update; to go back, turn the switch
off and install the latest finished version over it. Betas can have rough edges: please
[open an issue](../../issues/new) if something breaks.

**In beta (3.2.1)**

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
- **A warning on the phone when Android Auto will hide Layby** (installed or updated without the installer), with how to fix it. Also in 3.1.4.
- Fixes: the driving screen reaches every car screen, reversing counts as moving, and more.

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
   Common choices are **AA Enabler** or **UnknownAuto**. Android Auto's own "Unknown sources"
   option is not enough for this kind of app.
3. In Android Auto, turn on developer mode (*Settings → Android Auto → tap Version 10 times*), then
   in the ⋮ menu → *Developer settings* turn on **Unknown sources**.
4. Android Auto → **Customise launcher** → tick **Layby**.
5. Open **Layby on the phone**: pick your services and sign in to each one once.

Updates: install the new APK over the old one, **without uninstalling**. Your sign-ins and settings stay.

**Layby installed but not showing in Android Auto?** Android Auto remembers apps it rejected:
1. Uninstall Layby.
2. *Settings → Apps → Android Auto → Storage → Clear cache*.
3. Reinstall with AA Enabler or UnknownAuto; if it still doesn't appear, try **KingInstaller**
   (its Shizuku mode works on more phones).
4. Open Layby on the phone once, then check *Customise launcher*. Install every update the same way.

More detail and troubleshooting: [docs/INSTALL.md](docs/INSTALL.md), also in [Italiano](docs/INSTALL.it.md), [Français](docs/INSTALL.fr.md), [Español](docs/INSTALL.es.md), [Deutsch](docs/INSTALL.de.md), [Polski](docs/INSTALL.pl.md), [Türkçe](docs/INSTALL.tr.md) and [العربية](docs/INSTALL.ar.md).

## Good to know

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
- Layby is not affiliated with, endorsed by or sponsored by Google, Android Auto, or any streaming
  service. Names of services are used only to identify their websites; all trademarks belong to their
  owners.
- Layby does not provide, host, link to or recommend any TV channels or playlists.
- Third-party components and media: see [NOTICE.md](NOTICE.md).
