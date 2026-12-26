# Third-party components and media

## Libraries (Apache License 2.0)
- AndroidX: Car App Library, AppCompat, Core, Activity, Lifecycle, WebKit, WorkManager, MediaRouter
- AndroidX Media3 (ExoPlayer, HLS, UI)
- Google Play services Cast framework (Google APIs Terms of Service)

## VPN for Layby (WireGuard, built from `wg/`)
- [wireguard-go](https://git.zx2c4.com/wireguard-go) (MIT) and its userspace network stack from [gVisor](https://gvisor.dev) (Apache 2.0)
- [wireproxy](https://github.com/whyvl/wireproxy) (ISC)
- [go-socks5](https://github.com/things-go/go-socks5) (MIT)
- [PIA manual-connections](https://github.com/pia-foss/manual-connections) (MIT): the sign-in flow and PIA's certificate (`wg/pia-ca.crt`)
- The Go runtime and golang.org/x libraries (BSD-3-Clause)
- WireGuard is a registered trademark of Jason A. Donenfeld.

## Retro console (bundled in `app/src/main/assets/games/retro/ejs/`)
Layby includes no games: players add game files they own. These open-source emulators are included unmodified,
apart from removing EmulatorJS's online update check and download fallback so it works offline:
- [EmulatorJS](https://github.com/EmulatorJS/EmulatorJS) 4.2.3 (GPL-3.0), licence in `ejs/LICENSE-EmulatorJS.txt`
- [FCEUmm](https://github.com/libretro/libretro-fceumm) for NES (GPL-2.0)
- [Gambatte](https://github.com/libretro/gambatte-libretro) for Game Boy and Game Boy Color (GPL-2.0)
- [mGBA](https://github.com/libretro/mgba) for Game Boy Advance (MPL-2.0)
- [Beetle PCE](https://github.com/libretro/beetle-pce-libretro) for PC Engine (GPL-2.0)
- [Stella 2014](https://github.com/libretro/stella2014-libretro) for Atari 2600 (GPL-2.0)
- [ProSystem](https://github.com/libretro/prosystem-libretro) for Atari 7800 (GPL-2.0)
- [Beetle NeoPop](https://github.com/libretro/beetle-ngp-libretro) for Neo Geo Pocket and Neo Geo Pocket Color (GPL-2.0)
- [Beetle Cygne](https://github.com/libretro/beetle-wswan-libretro) for WonderSwan and WonderSwan Color (GPL-2.0)

The compiled emulator cores come from the EmulatorJS npm packages (`@emulatorjs/core-*`, 4.2.3); their source
code is at the links above. These components keep their own licences; the rest of Layby stays MIT.
NES, Game Boy and Game Boy Advance are trademarks of Nintendo; PC Engine of Konami; Atari of Atari Interactive; Neo Geo
Pocket of SNK; WonderSwan of Bandai Namco. None of them has any connection with Layby. Consoles whose emulators forbid
use in paid apps (for example the usual Super Nintendo and Mega Drive emulators) are left out, because Layby Premium is paid.

## Data and media used at runtime
- **F1 team radio messages** (from 4.1.0-beta10; new voice from 5.2.0-beta1): 40 short clips spoken by a built-in voice of [Chatterbox](https://github.com/resemble-ai/chatterbox) (MIT), with a radio effect added; how they are made is in `tools/radio/`. Earlier versions used [CMU Flite](http://www.festvox.org/flite/) (licence in `app/src/main/assets/radio/FLITE_LICENSE.txt`).
- **Kart race commentary** (from 5.2.0-beta1): short lines in 9 languages spoken by a built-in voice of Chatterbox Multilingual (MIT); see `tools/kart_voice/`. No one's voice is cloned.
- **Game music** (from 5.2.0-beta1): 10 original instrumental tracks made with [ACE-Step 1.5](https://github.com/ace-step/ACE-Step-1.5) (MIT); see `tools/music/`.
- **Channel logos:** looked up from the public [iptv-org database](https://github.com/iptv-org/database)
  (public domain / CC0) when your playlist doesn't provide one.
- **Website icons:** fetched from each site's own favicon through Google's favicon service.
- **Screensaver videos:** free stock clips streamed from [Mixkit](https://mixkit.co/) under the
  [Mixkit Stock Video Free License](https://mixkit.co/license/#videoFree). The clips belong to their
  creators and are not part of this repository.

If you are a rights holder and believe something here is used incorrectly, please open an issue.
