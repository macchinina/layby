# Installing Layby

**Other languages:** [Italiano](INSTALL.it.md) · [Français](INSTALL.fr.md) · [Español](INSTALL.es.md) · [Deutsch](INSTALL.de.md) · [Polski](INSTALL.pl.md) · [Türkçe](INSTALL.tr.md) · [العربية](INSTALL.ar.md)

This guide takes you step by step from preparing your phone to seeing Layby on the car screen. It takes about 10 minutes.

> **Parked use only.** Layby hides videos and web pages as soon as the car moves (the sound keeps playing). There is no way to turn this off, by design.

---

## What you need

- An **Android 8.0 or newer** phone with **Android Auto** (wired or wireless).
- An internet connection to download the file (about 25 MB).
- An "installer" app that makes Android Auto accept Layby (see step 2). The usual ones are **AA Enabler**, **UnknownAuto** and **KingInstaller**.

### Why a special installer?

Android Auto only shows apps that look like they were installed from the Play Store. Layby isn't on the Play Store (Google doesn't currently accept video and web apps for Android Auto on phones). If you just tap the file to install it, Layby works on the phone but **doesn't appear in the car**. The installers above install it in a way Android Auto accepts.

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
| **AA Enabler** | paid | widely used, simple |
| **UnknownAuto** | free | works on most phones |
| **KingInstaller** | free | try it if the others don't work (its Shizuku mode works on more phones) |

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

## Updates

- Layby tells you when a new version is out.
- Install the update **with the same installer** (AA Enabler, UnknownAuto or KingInstaller), over the version you already have.
- **Don't uninstall first**, or you'll lose your sign-ins and settings. Every release is signed with the same key, so updates install over each other.
- Don't use apps like Obtainium to update: Android Auto would then hide Layby.
- Open the downloaded file **with the installer**. Don't tap it in the notification, Chrome or Files: Android Auto would then hide Layby. If that happens, Layby says so on the phone (**Android Auto is hiding Layby**, from 3.1.4).
- Want to try new things first? Turn on **Help & settings** › **Beta versions**.

---

## Common problems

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

---

## Privacy

Layby is free, has no ads and needs no account. It sends **anonymous** usage statistics (no name, email or IP address), which you can turn off in **Help & settings**. Details are on the [privacy page](PRIVACY.md).

Like Layby? You can buy me a coffee on [Ko-fi](https://ko-fi.com/macchinina), but it stays free either way.
