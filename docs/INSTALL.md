# Installing Layby

**Other languages:** [Italiano](INSTALL.it.md) · [Français](INSTALL.fr.md) · [Español](INSTALL.es.md) · [Deutsch](INSTALL.de.md) · [Polski](INSTALL.pl.md) · [Türkçe](INSTALL.tr.md) · [العربية](INSTALL.ar.md)

> 🚘 **No Android Auto in your car** (Tesla, Volvo, Polestar…)? Nothing to install: open **[getlayby.com/car](https://getlayby.com/car)** in the car's browser.

This guide takes you step by step from preparing your phone to seeing Layby on the car screen. It takes about 10 minutes.

> **Parked use only.** Layby hides videos and web pages as soon as the car moves (the sound keeps playing). There is no way to turn this off, by design.

---

## What you need

- An **Android 8.0 or newer** phone with **Android Auto** (wired or wireless).
- An internet connection to download the file (about 25 MB).
- An "installer" app that makes Android Auto accept Layby (see step 2). The usual ones are **AA Enabler**, **UnknownAuto** and **KingInstaller**.

### Why a special installer?

Android Auto only shows apps that look like they were installed from the Play Store. Layby isn't on the Play Store (Google doesn't currently accept video and web apps for Android Auto on phones). If you just tap the file to install it, Layby works on the phone but **doesn't appear in the car**. The installers above install it in a way Android Auto accepts.

> **Layby's own fix (experimental).** Already installed Layby by tapping the file? Open it: if a yellow warning says **Android Auto is hiding Layby**, tap **Fix now**. Layby reinstalls itself the way Android Auto expects, keeping your settings. It's a newer, alternative way, not the usual one: it works on many phones but not all (some Xiaomi, Honor and realme phones ignore it). If Layby then says the fix didn't work, use an installer below. Your settings are kept either way.

---

## Step 1 · Let your phone install downloaded apps

For safety, Android blocks apps that don't come from the Play Store. You only need to allow the app you open the file with (usually the installer from step 2, or Chrome, or Files).

**On most phones:**
1. Open **Settings**.
2. Go to **Apps** › **Special app access** (on some phones it's in the **⋮** menu at the top right).
3. Tap **Install unknown apps**.
4. Pick the app you'll install with (for example *UnknownAuto*, *Chrome* or *Files*) and turn on **Allow from this source**.

**On Samsung:** Settings › **Apps** › **⋮** › **Special access** › **Install unknown apps**.

> Don't worry if you can't find it straight away: when you try to install, Android shows a warning with a **Settings** button that takes you to the right place.

---

## Step 2 · Install the installer app

Pick **one**:

| Installer | Price | Notes |
|---|---|---|
| **AAAI** | free | recommended: open source, has Layby in its catalogue and tells you when there's an update |
| **AA Enabler** | paid | widely used, simple |
| **UnknownAuto** | free | works on most phones |
| **KingInstaller** | free | try it if the others don't work (its Shizuku mode works on more phones) |

> **With AAAI you can skip step 3:** open AAAI, find **Layby** in the list (filter **AA**) and tap **Install**. When a new Layby comes out, AAAI tells you and updates it without losing anything. Get it from its [releases page](https://github.com/pablosguajardo/AAAI/releases/latest).

Find it on the Play Store or its developer's website and install it like any other app.

---

## Step 3 · Download Layby

On the phone, open this link: **[Download the latest Layby](https://github.com/macchinina/layby/releases/latest/download/Layby.apk)**

Or go to the [Releases](https://github.com/macchinina/layby/releases/latest) page and tap **Layby.apk**.

- Wait until the download has **finished** (about 25 MB) before opening it.
- If Chrome warns that the file "may be harmful", tap **Download anyway**: it's the standard warning for every APK file.

---

## Step 4 · Install Layby with the installer

1. Open the installer you chose (AA Enabler, UnknownAuto or KingInstaller).
2. Pick **Layby.apk** from the **Download** folder.
3. Confirm the installation.

If **Google Play Protect** says "Unsafe app" or "Unknown app", tap **More details** › **Install anyway**. This happens with every app that doesn't come from the Play Store. Layby is open source: all its code is here on GitHub.

---

## Step 5 · Turn on "Unknown sources" in Android Auto

1. Open the **Android Auto** settings:
   - on many phones: Settings › **Connected devices** › **Connection preferences** › **Android Auto**;
   - on Samsung: Settings › **Connected devices** › **Android Auto**;
   - or search for "Android Auto" in Settings.
2. Scroll to the bottom and tap **Version** **10 times** in a row. Tap **OK** when it asks to turn on developer settings.
3. Tap **⋮** at the top right › **Developer settings**.
4. Turn on **Unknown sources**.

---

## Step 6 · Make Layby appear in the car

1. Still in the Android Auto settings, tap **Customise launcher**.
2. Tick **Layby** and, if you like, move it to the top.
3. Connect the phone to the car (or reconnect it if it was already connected).

---

## Step 7 · First setup on the phone

Open **Layby on the phone**. It follows the phone's language; you can change it in **Help & settings** › **Language**. From Layby 3.2.1 the technical settings (VPN, sound sync, ad blocking, Simple controls), the setup check and the questions and answers are in **Help & settings** › **Advanced settings and help**; in older versions they're directly in **Help & settings**.

1. **Streaming services:** the first time, Layby shows the list of services for your country. Tap **Add** next to the ones you use (later: **Edit streaming services**).
2. **Sign in once** to each service on the phone: the car uses the same sign-ins.
3. Optional:
   - **Music on the car:** in **Help & settings** turn on **Music on the car** and allow "notification access".
   - **Phone videos on the car:** tap **Allow** to watch the videos saved on your phone in the car.
   - **My teams:** pick teams or competitions (football, F1, NBA…) to see their next games in the car.
   - **Sound and picture in sync:** if the sound comes before the picture in the car, set a small delay in **Help & settings** › **Advanced settings and help**.

Done! In the car, while parked, open **Layby** from Android Auto's app menu.

---

## Automatic updates with Obtainium (optional)

[Obtainium](https://github.com/ImranR98/Obtainium) installs Layby straight from GitHub and updates it by itself. Android Auto only lists Layby if it looks installed by Google Play, so Obtainium must install through **Shizuku** with its option to **install as Google Play** turned on (Obtainium › Settings). Without it, Android Auto hides Layby.

1. Install Obtainium and [Shizuku](https://shizuku.rikka.app), and start Shizuku.
2. In Obtainium › Settings, choose Shizuku as the install method and turn on installing as Google Play.
3. On your phone, open [this link](obtainium://app/%7B%22id%22%3A%22app.layby%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fmacchinina%2Flayby%22%2C%22author%22%3A%22macchinina%22%2C%22name%22%3A%22Layby%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5ELayby%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22includePrereleases%5C%22%3Afalse%7D%22%7D) (or add `https://github.com/macchinina/layby` in Obtainium), then install.

When Obtainium installed Layby, Layby leaves its update notices to Obtainium.
## Fix with Shizuku (from 4.1.0-beta6)

On Pixel, Xiaomi, Motorola, OPPO, OnePlus, Nothing, Nubia, realme and Oukitel phones Android usually ignores **Fix now**, so Layby shows **Fix with Shizuku** first. Install the free [Shizuku](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api) app and start it with **Wireless debugging** (Shizuku shows the steps; the developer options are under Settings › About phone › tap **Build number** 7 times). Then tap **Fix with Shizuku** in Layby and allow Layby in Shizuku: Layby reinstalls itself the way Android Auto expects, and your settings stay. On Xiaomi also turn on the settings in the next section.

## Xiaomi, Redmi and POCO phones

Xiaomi hides a few settings that installers need. Try Layby's **Fix now** first (it works on most Xiaomi phones); if Layby still doesn't show in the car, use one of these.

**With an installer that uses Shizuku (UnknownAuto, KingInstaller, Obtainium)**

1. Turn on the developer options: Settings › About phone › tap **OS version** (or **MIUI version**) 7 times.
2. In Settings › Additional settings › **Developer options**, turn on **USB debugging**, **Wireless debugging** and **USB debugging (Security settings)**. The last one is the Xiaomi step: without it Shizuku can't install. Xiaomi asks you to sign in with a **Xiaomi account** for it, and sometimes for a SIM card in the phone.
3. On older MIUI, if you see **Turn on MIUI optimization** at the bottom of the developer options, turn it off.
4. Then follow step 4 with the installer, choosing to install as Google Play.

**From a computer (ADB), with no installer app**

1. On the phone, in **Developer options**, turn on **USB debugging**, **Install via USB** and **USB debugging (Security settings)** (without the last two, Xiaomi refuses with `INSTALL_FAILED_USER_RESTRICTED`).
2. On the computer, download Google's [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) and unzip them, and download **Layby.apk** (step 3).
3. Connect the phone with a USB cable and tap **Allow** on "Allow USB debugging?". In a terminal in the platform-tools folder, `./adb devices` must show your phone as `device` (on Windows type `adb` instead of `./adb`).
4. Install Layby as if it came from Google Play (use the path where you saved the APK), and confirm on the phone if Xiaomi asks:

   ```
   ./adb install -r -i com.android.vending ~/Downloads/Layby.apk
   ```

5. It must answer `Success`. Restart Android Auto (or reconnect the car) and Layby is there. If the command is refused, copy the APK to the phone and install it from there:

   ```
   ./adb push ~/Downloads/Layby.apk /data/local/tmp/Layby.apk
   ./adb shell pm install -r -i com.android.vending /data/local/tmp/Layby.apk
   ```

If Layby disappears from Android Auto after a later update, run the install command again. You can turn USB debugging off afterwards.

**Afterwards:** Xiaomi closes background apps aggressively. In Settings › Apps › Layby, turn on **Autostart** and set **Battery saver** to **No restrictions**, so Layby isn't closed in the car and scheduled TV recordings start.

## Rooted phones: LSPosed or Vector (from 4.1.0-beta1)

If your phone has root with LSPosed or Vector, you can skip the installer app:

1. Install Layby like any app (from the APK).
2. In LSPosed (or Vector) › Modules, turn on **Layby** and tick **Android Auto** in its scope.
3. Force-stop Android Auto (Settings › Apps › Android Auto › Force stop), then connect the car.

Android Auto then lists Layby however it was installed, and updates install like any app. Only inside Android Auto, and only for Layby, the answer to "who installed it" becomes Google Play. *Setup check* in Layby says when the module is on.

## Free public playlists for Live TV

Layby includes no channels. If you'd like to try Live TV with free channels, these public lists collect streams that broadcasters themselves make free on the internet. Add one in Layby › **Live TV** › **IPTV playlists** › **+ Add a playlist** › **M3U playlist**, and paste the link:

| List | What's in it | Link |
|---|---|---|
| **Free-TV** | Free-to-air channels from many countries, one link per channel, only mainstream channels | `https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8` |
| **iptv-org, your country** | Public channels of one country (replace `it` with your country's two-letter code, for example `de`, `fr`, `es`) | `https://iptv-org.github.io/iptv/countries/it.m3u` |
| **iptv-org, music** | Music TV channels: music videos and concerts | `https://iptv-org.github.io/iptv/categories/music.m3u` |

Good to know: these lists are made by volunteers, not by Layby, and Layby doesn't check them. Some channels may stop working or play only in their own country. In the car, video plays only while parked; while driving you hear the sound.

## Updates

- Layby tells you when a new version is out.
- Inside Layby you can also tap **Install** on the update banner: it installs the update the same way as **Fix now**, so Android Auto keeps showing Layby (on phones where the fix works).
- Install the update **with the same installer** (AA Enabler, UnknownAuto or KingInstaller), over the version you already have.
- **Don't uninstall first**, or you'll lose your sign-ins and settings. Every release is signed with the same key, so updates install over each other.
- Don't use apps like Obtainium to update: Android Auto would then hide Layby.
- Open the downloaded file **with the installer**. Don't tap it in the notification, Chrome or Files: Android Auto would then hide Layby. If that happens, Layby says so on the phone (**Android Auto is hiding Layby**, from 3.1.4).
- Want to try new things first? Turn on **Help & settings** › **Beta versions**.

---

## Common problems

### In the car Layby opens only as an audio app

The car screen shows only **"What's playing in Layby"** or a list of radio stations, not Layby's usual home? That's Layby's audio part: Android Auto is hiding Layby's real car screen because it doesn't trust how Layby was installed. It often happens after **updating or reinstalling Layby by tapping the APK file**.

Try these steps in order. **Don't uninstall Layby**: your settings are kept in every step.

1. **Unknown sources in Android Auto.** Phone Settings › Connected devices › Android Auto (or search "Android Auto" in Settings). Scroll down and tap **Version** about 10 times until developer settings turn on. **⋮** menu (top right) › **Developer settings** › turn on **Unknown sources**. Then force-stop Android Auto (Settings › Apps › Android Auto › Force stop) and reconnect the car.
2. **Layby's own fix.** Open Layby on the phone: if you see the yellow card **Android Auto is hiding Layby**, tap **Fix now** (or **Fix with Shizuku**, if offered). Reconnect the car.
3. **Clear Android Auto's cache.** Settings › Apps › Android Auto › Storage › **Clear cache** (cache only, *not* storage). In Android Auto › **Customize launcher**, make sure Layby is ticked, then reconnect.
4. **Reinstall Layby over itself with an installer** (no uninstall). Download the latest **Layby.apk** from [Releases](https://github.com/macchinina/layby/releases) and install it with **AAAI** (open it, filter **AA**, find Layby, tap Install), **UnknownAuto**, **AA Enabler** or **KingInstaller**. ⚠️ From then on, install **every update the same way**: updating by tapping the APK file makes Android Auto hide Layby again.
5. **Reinstall through Shizuku** (works where step 4 isn't enough). Install **Shizuku** from Google Play and start it with **Wireless debugging** (Shizuku shows the steps). Then reinstall Layby with **KingInstaller in Shizuku mode**, **UnknownAuto** or **AAAI**. Clear Android Auto's cache again (step 3) and reconnect.
6. **Xiaomi, Redmi and POCO only.** First follow [Xiaomi, Redmi and POCO phones](#xiaomi-redmi-and-poco-phones), then step 5.

**Still only "What's playing"?** Connect the car, open Layby on the phone and, **while still connected**, go to Help and settings › Advanced settings and help › **Send full configuration** and send it to support@getlayby.com. The "Car screen diary" shows exactly what Android Auto does.

**Layby doesn't appear in Android Auto**
- Check that it's ticked in *Customise launcher* (step 6).
- In Layby › **Help & settings** › **Advanced settings and help**, look at **Setup check**: if it says **Android Auto may hide Layby**, it wasn't installed the right way.
- First, install the same Layby file again **with the installer, over the version you have**: no need to uninstall, nothing is lost. This fixes it in most cases.
- Only if it still doesn't appear: uninstall Layby, go to Settings › Apps › Android Auto › Storage and tap **Clear cache**, then reinstall with the installer (step 4). If it still doesn't appear, try **KingInstaller**.

**"There was a problem parsing the package" / "Android could not parse this APK"**
The file is incomplete. Download it again, wait until it finishes (about 25 MB) and open it from the Download folder.

**Sound but no picture**
Open Layby once on the phone, then reconnect the car.

**The picture disappears when I drive off**
That's on purpose: the picture only shows while parked. Sound and the steering-wheel buttons keep working.

**A service doesn't play, or only in low quality**
Some services restrict playback inside apps. It doesn't depend on Layby.

**My car has no touchscreen (knob or touchpad only)**
Turn on **Help & settings** › **Advanced settings and help** › **Simple controls** in Layby on the phone (Layby 3.1 or newer), then reopen Layby on the car. A blue highlight moves across Layby's buttons and inside websites: **▲ ▼** move it a row, **◀ ▶** sideways, **✓** opens what's highlighted, and the list button shows Android Auto's own lists (Live TV, Phone videos). To move it just by turning the knob, first choose the move button (four arrows) and press it. Games and Spaceship mode still need a touchscreen.

**Layby closed by itself**
Open it on the phone: it shows the error with a **Copy error** button. Paste it into a [GitHub issue](https://github.com/macchinina/layby/issues), or use **Help & settings** › **Report a problem**, which fills in your phone's details for you.

**Web pages black on the car, but Layby's buttons work**
On some phones the screen behind the steering wheel takes what the web page needs. In Layby › **Help & settings**, set **Screen behind the steering wheel** to *Ask the car: off*, turn off the animated background, then reconnect the car.

**The car's skip button jumps in the video instead of going to the next one**
In **Help & settings** › **Next/previous buttons in videos**, choose *Next video*. It works on YouTube; other sites keep jumping 30 seconds.

---

## Privacy

Layby is free, has no ads and needs no account. It sends **anonymous** usage statistics (no name, email or IP address), which you can turn off in **Help & settings**. Details are on the [privacy page](PRIVACY.md).

Like Layby? You can buy me a coffee on [Ko-fi](https://ko-fi.com/macchinina), but it stays free either way.
