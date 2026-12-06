# Installing Layby

*[Guida in italiano](INSTALL.it.md)*

## Why a special installer?
Android Auto only shows "template" apps that look like they were installed from the Play Store.
Layby isn't on the Play Store (Google doesn't currently accept video and web apps for Android Auto on
phones), so it needs an installer that marks it as a Play Store install:

- **AA Enabler** (paid) or **UnknownAuto** (free) are the usual choices.
- Android Auto's own *Unknown sources* switch is also needed, but on its own it isn't enough.

## Steps
1. Download `Layby-vX.Y.Z.apk` from the Releases page.
2. Open it with AA Enabler / UnknownAuto and install.
3. Android Auto settings → tap **Version** 10 times → ⋮ → **Developer settings** → **Unknown sources** on.
4. Android Auto → **Customise launcher** → tick **Layby**.
5. Open Layby on the phone, choose your services, and sign in to each one once.

## Updating
Install the new APK over the existing one with the same installer. **Don't uninstall first**, or you'll
lose your sign-ins and settings. Releases are always signed with the same key, so updates install over
each other.

## Troubleshooting
- **Layby doesn't appear in Android Auto:** check *Customise launcher*, reconnect the phone, and make
  sure it was installed through AA Enabler / UnknownAuto.
- **A service plays only in low quality or not at all:** that service restricts playback inside apps.
- **Black screen when showing the phone screen:** the app you opened blocks screen capture.
- **Layby closed unexpectedly:** open it on the phone; it shows the error with a *Copy* button. Paste it
  into a GitHub issue.
