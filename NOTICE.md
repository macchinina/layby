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

The compiled emulator cores come from the EmulatorJS npm packages (`@emulatorjs/core-*`, 4.2.3); their source
code is at the links above. These components keep their own licences; the rest of Layby stays MIT.
NES, Game Boy and Game Boy Advance are trademarks of Nintendo, which has no connection with Layby.

## Data and media used at runtime
- **Channel logos:** looked up from the public [iptv-org database](https://github.com/iptv-org/database)
  (public domain / CC0) when your playlist doesn't provide one.
- **Website icons:** fetched from each site's own favicon through Google's favicon service.
- **Screensaver videos:** free stock clips streamed from [Mixkit](https://mixkit.co/) under the
  [Mixkit Stock Video Free License](https://mixkit.co/license/#videoFree). The clips belong to their
  creators and are not part of this repository.

If you are a rights holder and believe something here is used incorrectly, please open an issue.
