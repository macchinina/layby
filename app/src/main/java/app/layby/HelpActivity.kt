package app.layby

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Help & settings: setting Layby up for Android Auto (with a check of how it was installed), reporting a
 * problem with the details we need, beta versions, and backing up / restoring your settings.
 */
class HelpActivity : AppCompatActivity() {
    private companion object { const val KOFI = "https://ko-fi.com/macchinina" }
    private lateinit var ui: PhoneUi
    private lateinit var page: android.widget.LinearLayout

    private val saveBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            toast(tr("Saving the backup…"))
            Backup.exportAll(this, uri) { ok -> toast(if (ok) tr("Backup saved") else tr("Couldn't save the backup")) }
        }
    }
    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmRestore(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = if (faq) tr("Questions and answers") else if (maintenance) tr("Maintenance") else tr("Advanced")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        page = ui.page()
        render()
    }

    // Back from Android's notification-access screen: show the new On/Off
    override fun onResume() { super.onResume(); render() }

    private fun chooseLanguage() {
        val codes = L10n.LANGUAGES.keys.toList()
        val names = codes.map { L10n.LANGUAGES[it].takeUnless { n -> n.isNullOrEmpty() } ?: tr("Phone's language") }.toTypedArray()
        AlertDialog.Builder(this).setTitle(tr("Language"))
            .setSingleChoiceItems(names, codes.indexOf(L10n.chosen(this))) { d, i ->
                d.dismiss()
                if (codes[i] == L10n.chosen(this)) return@setSingleChoiceItems
                L10n.set(this, codes[i])
                toast(tr("Restarting Layby…"))
                Backup.restart(this) // every screen, on the phone and in the car, picks up the new language
            }.setNegativeButton(tr("Cancel"), null).show()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    /** The second page: technical settings, the setup check, questions and answers, diagnostics and backup. */
    private val faq by lazy { intent.getBooleanExtra("faq", false) }
    /** 5.0: everything else moved to the Settings tab; this page is Advanced, or the questions and answers. */
    private val advanced by lazy { !faq }
    /** 6.2: the upkeep half of Advanced (setup check, the Android Auto fix, sound sync, diagnostics) on its own page. */
    private val maintenance by lazy { !faq && intent.getBooleanExtra("maintenance", false) }

    /** Whether the phone is connected to Android Auto now (null = not known yet). */
    private var carConnected: Boolean? = null
    private var watchingCar = false

    private fun render() {
        if (!watchingCar) { watchingCar = true; SetupCheck.watchCar(this, this) { c -> if (c != carConnected) { carConnected = c; window.decorView.post { render() } } } }
        page.removeAllViews()
        val u = ui

        if (faq) {
        // ---- FAQ ----
        val steps = u.card()
        listOf(
            "1. Install with the right app" to "Tap Fix now on Layby's home page, or install the Layby APK with AAAI, UnknownAuto or KingInstaller. Installing it by tapping the file isn't enough: Android Auto hides it.",
            "2. Is \"Unknown sources\" needed?" to "Only if Layby still isn't in the car after Fix now. Android Auto settings › tap Version 10 times › ⋮ › Developer settings › Unknown sources: on. Then reconnect the car.",
            "3. Still not on the car?" to "Uninstall Layby, clear Android Auto's storage (Settings › Apps › Android Auto › Storage › Clear cache), then install again with step 1.",
            "\"Android could not parse this APK\"" to "The file was incomplete or the wrong one. Download it again, wait until it's finished (about 8 MB), and pick it from Downloads.",
            "Sound but no picture?" to "Layby draws with Android Auto's own screen, so it works on Android 15 and 16. If the screen stays black, open Layby on the phone once, then reconnect the car.",
            "Picture hidden while driving" to "That's on purpose: the picture only shows when the car is parked. Sound and the steering-wheel buttons keep working.",
            "The notification access switch is grey" to "Android protects that setting for apps installed from outside a store (\"Controlled by restricted setting\"). Open Settings › Apps › Layby › ⋮ › Allow restricted settings, then turn notification access on.",
            "A panel covers part of the car screen" to "On wide screens Android Auto can show a side panel (music, widgets) next to Layby: Layby moves beside it. Some cars show Android Auto in a window instead of the whole screen: that's the car's choice.",
            "Web pages black on the car, but Layby's buttons work" to "On some phones the screen behind the steering wheel takes what the web page needs. In Explore › Your car › Car screen, turn Screen behind the steering wheel off (or set \"Ask the car: off\"), turn off the moving background in Look and sound, then reconnect the car.",
            "The skip button jumps in the video instead of the next one" to "In Explore › Your car › Car screen › Next/previous buttons in videos, choose \"Next video\". It works on YouTube; other sites keep jumping 30 seconds.",
            "A Live TV channel doesn't play" to "Playlists change often. If a source stops working, the next one takes over by itself; check them in Explore › IPTV playlists. Some channels only work in their own country.",
            "A streaming service doesn't play" to "Some services limit playback inside apps like Layby. In Your services, tap the service › Reset sign-in, then sign in again.",
            "How do I get Layby Premium?" to (if (Premium.timeBased(this)) "Buy 1 month, 12 months or a monthly membership in Layby's Ko-fi shop: the code arrives by email; enter it in Layby Premium. Codes add up, so renewing early keeps your days. Or get it free: share your invite code from Layby Premium, and when 2 friends have used it and opened Layby on their car, Premium unlocks."
                else "Buy it once for €5 in Layby's Ko-fi shop: the code arrives by email; enter it in Layby Premium. Or get it free: share your invite code from Layby Premium, and when 2 friends have used it and opened Layby on their car, Premium unlocks."),
        ).forEach { (t, d) -> u.addRow(steps, u.row(null, tr(t), tr(d))) }
        page.addView(steps)

            page.addView(u.note(tr("More on GitHub: the install guide and the issues other people reported.")))
            return
        }

        if (advanced && !maintenance) {
        // ---- Technical settings ----
        page.addView(u.section(tr("Technical settings")))
        val st = u.card()
        u.addRow(st, u.row(u.icon(res = R.drawable.ms_shield, bg = if (Vpn.active != null) PhoneUi.GREEN else 0xFF2A3F5F.toInt()), tr("VPN for Layby · beta"),
            Vpn.summary(this), { startActivity(Intent(this, VpnActivity::class.java)) }, u.chevron()))
        u.addRow(st, u.row(u.icon(res = R.drawable.ms_shield, bg = 0xFF455A64.toInt()), tr("Block ads and trackers on websites"),
            if (AdBlock.enabled) tr("On · uses a public list of ad and tracking sites") else tr("Off · some sites may look different when on"),
            null,
            u.pill(if (AdBlock.enabled) tr("On") else tr("Off"), if (AdBlock.enabled) PhoneUi.GREEN else PhoneUi.MUTED, filled = AdBlock.enabled) {
                val on = !AdBlock.enabled
                if (on) toast(tr("Downloading the block list…"))
                AdBlock.setEnabled(this, on) { ok ->
                    if (on && !ok) toast(tr("Couldn't download the block list. Check the connection and try again."))
                    else if (on) toast(tr("Ad blocking on (%1\$s sites)", AdBlock.count()))
                    render()
                }
                render()
            }))
        val simple = Prefs.simpleControls(this)
        u.addRow(st, u.row(u.icon(res = R.drawable.ms_list, bg = 0xFF6D4C41.toInt()), tr("Simple controls"),
            tr("For cars with a knob or touchpad: a highlight moves across Layby and inside websites. ▲ ▼ move it, ✓ opens, the menu button shows Android Auto's own lists. In move mode, turning the knob moves it too."), null,
            u.pill(if (simple) tr("On") else tr("Off"), if (simple) PhoneUi.GREEN else PhoneUi.MUTED, filled = simple) {
                Prefs.setSimpleControls(this, !simple)
                toast(tr("Applies the next time Layby opens on the car"))
                render()
            }))
        page.addView(st)

        // ---- Setting up ----
        val again = u.card()
        u.addRow(again, u.row(u.icon(res = R.drawable.ms_update, bg = PhoneUi.ACCENT), tr("Run the set-up guide again"),
            tr("Your car, what you'd like to do, permissions and notifications, from the first step. Nothing already set is lost."),
            { WelcomeActivity.runAgain(this) }, u.chevron()))
        page.addView(again, u.lp(12))

        // ---- Backup and export (6.2: moved here from Settings) ----
        page.addView(u.section(tr("Backup and export")))
        val bk = u.card()
        u.addRow(bk, u.row(u.icon(res = R.drawable.ms_folder, bg = PhoneUi.GREEN), tr("Export everything"),
            tr("Settings, services, tiles, teams, TV sources, the podcasts you follow and where you stopped, retro games and their saves, game progress and records, in one file. Sign-ins aren't included; on another phone, pick your music and photo folders again."), null,
            u.pill(tr("Export"), PhoneUi.GREEN, filled = true) { saveBackup.launch("Layby-backup.zip") }))
        u.addRow(bk, u.row(u.icon(res = R.drawable.ms_folder), tr("Restore a backup"), tr("From a backup file. Layby restarts afterwards."),
            { openBackup.launch(arrayOf("application/zip", "application/octet-stream")) }, u.chevron()))
        u.addRow(bk, u.row(u.icon(res = R.drawable.ms_link), tr("Send to Layby Web"), tr("Your stations, podcasts and playlists to a car without Android Auto, with the code it shows"),
            { startActivity(Intent(this, PairSendActivity::class.java)) }, u.chevron()))
        page.addView(bk)
        // 6.0: the file holds the TV sources as they are, Xtream username and password included.
        page.addView(u.note(tr("The backup file includes your Live TV sources with their usernames and passwords: keep it somewhere safe and don't share it.")))
            return
        }

        if (maintenance) {
        page.addView(u.section(tr("Setup check")))
        // Setup check: one row per thing Layby can see, green / red / grey, with a button to fix the red ones.
        val check = u.card()
        SetupCheck.items(this, carConnected).forEach { it ->
            val color = when (it.ok) { true -> PhoneUi.GREEN; false -> PhoneUi.RED; null -> PhoneUi.MUTED }
            val fix = it.fix
            val right = if (it.fixLabel != null && fix != null) arrayOf<View>(u.pill(it.fixLabel, if (it.ok == false) PhoneUi.RED else PhoneUi.BLUE) { fix(this) }) else emptyArray()
            u.addRow(check, u.row(u.icon(res = R.drawable.ms_shield, bg = color), it.title, it.detail, null, *right))
        }
        page.addView(check)
        // ---- Diagnostics ----
        page.addView(u.section(tr("Diagnostics")))
        val diag = u.card()
        u.addRow(diag, u.row(u.icon(res = R.drawable.ms_web, bg = PhoneUi.BLUE), tr("Report a problem"),
            tr("Opens a GitHub issue with your Layby version, phone, Android and browser details filled in. Add what happened and a screenshot."),
            { openLink(Diagnostics.reportUrl(this)) }, u.chevron()))
        u.addRow(diag, u.row(u.icon(res = R.drawable.ms_list, bg = 0xFF455A64.toInt()), tr("Performance report"),
            tr("If Layby gets slow or freezes on the car: memory, slow frames and screen changes from the last drive. Nothing is sent unless you share it."),
            { showPerfReport() }, u.chevron()))
        u.addRow(diag, u.row(u.icon(res = R.drawable.ms_list, bg = PhoneUi.GREEN), tr("Send full configuration"),
            tr("A file with Layby's settings, your phone, Android, Android Auto and Google app versions and the car's last state, for debugging. No sign-ins, codes, links or history. You choose who gets it."),
            { ConfigReport.share(this) }, u.chevron()))
        page.addView(diag)

        // ---- Android Auto install ----
        val fixCard = u.card()
        u.addRow(fixCard, u.row(u.icon(res = R.drawable.ms_folder), tr("Fix for Android Auto"),
            tr("Installed by %1\$s. Reinstalls Layby (or installs the newest version) so Android Auto lists it. Settings and games are kept.", Diagnostics.installerName(Diagnostics.installer(this))) + " " + tr("Experimental: it may not work on every phone."),
            { AaInstall.startBest(this, "help") }, u.chevron()))
        page.addView(fixCard, u.lp(12))

        // ---- Upkeep (6.2: from Advanced and Settings) ----
        val st = u.card()
        val delay = Prefs.sp(this).getInt("audio_delay_ms", 0)
        u.addRow(st, u.row(u.icon(res = R.drawable.ms_lyrics, bg = 0xFF00897B.toInt()), tr("Sound and picture in sync"),
            if (delay > 0) tr("Sound held back by %1\$s ms on websites", delay) else tr("Off · if the sound on the car comes before the picture, set a delay"),
            { audioDelayDialog() }, u.pill(if (delay > 0) "$delay ms" else tr("Off"), if (delay > 0) PhoneUi.GREEN else PhoneUi.MUTED, filled = delay > 0) { audioDelayDialog() }))
        if (Tiles.on(this, "x:continue") && Tiles.on(this, "x:streaming")) u.addRow(st, u.row(u.icon(res = R.drawable.ms_clear), tr("Clear “Continue watching”"), null, {
            WatchStore.clear(this); toast(tr("Cleared"))
        }))
        page.addView(st, u.lp(12))

        page.addView(u.note(tr("Layby %1\$s · Android %2\$s · %3\$s %4\$s", Updates.current(this), Build.VERSION.RELEASE, Build.MANUFACTURER, Build.MODEL)).apply {
            // Hidden developer menu: tap the version 5 times
            setOnClickListener {
                val now = android.os.SystemClock.elapsedRealtime()
                devTaps = if (now - devTapAt < 1500) devTaps + 1 else 1; devTapAt = now
                if (devTaps >= 5) { devTaps = 0; developerMenu() }
            }
        })
            return
        }


        // ---- Premium ----
        val pr = u.card()
        u.addRow(pr, u.row(u.icon(res = R.drawable.ms_rocket, bg = if (Premium.unlocked(this)) PhoneUi.GREEN else 0xFF5A1050.toInt()), tr("Layby Premium"),
            if (Premium.unlocked(this)) (if (Premium.forever(this)) tr("On · thank you!") else tr("On until %1\$s · thank you!", Premium.untilText(this))) else (Premium.monthPrice(this)?.let { tr("Games, Spaceship mode, lyrics and music videos: from %1\$s a month, or invite 2 friends", it) } ?: tr("Games, Spaceship mode, lyrics and music videos: €5 once, or invite 2 friends")),
            { startActivity(Intent(this, PremiumActivity::class.java)) }, u.chevron()))
        page.addView(pr)

        // ---- On the car ----
        page.addView(u.section(tr("On the car")))
        val st = u.card()
        val lyricsOn = NowPlaying.hasAccess(this)
        u.addRow(st, u.row(u.icon(res = R.drawable.ms_lyrics, bg = 0xFF1DB954.toInt()), tr("Music on the car"),
            if (lyricsOn && Premium.spotifyExtrasIncluded(this)) tr("On · Spotify player, lyrics for Spotify, YouTube Music, Amazon Music…, music videos")
            else if (lyricsOn) tr("On · Spotify player on the car. Lyrics and music videos come with Layby Premium")
            else tr("Tap to allow “notification access”, so Layby can follow what Spotify, YouTube Music or Amazon Music plays"),
            { if (!NowPlaying.openAccessSettings(this)) toast(tr("Open Settings › Notifications › Notification access")) },
            u.pill(if (lyricsOn) tr("On") else tr("Off"), if (lyricsOn) PhoneUi.GREEN else PhoneUi.MUTED, filled = lyricsOn) {
                if (!NowPlaying.openAccessSettings(this)) toast(tr("Open Settings › Notifications › Notification access"))
            }))
        val nm = Night.mode(this)
        u.addRow(st, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF1A237E.toInt()), tr("Night mode on the car"),
            when (nm) { Night.NIGHT -> tr("Always night colours"); Night.DAY -> tr("Always day colours")
                else -> tr("Automatic · follows the car (its lights), else sunset where you are") },
            { Night.setMode(this, (nm + 1) % 3); render() },
            u.pill(when (nm) { Night.NIGHT -> tr("Night"); Night.DAY -> tr("Day"); else -> tr("Auto") }, PhoneUi.BLUE, filled = true) { Night.setMode(this, (nm + 1) % 3); render() }))
        val br = Night.brightness(this)
        val brName = when (br) { 0 -> tr("Dimmer"); 1 -> tr("Normal"); 2 -> tr("Brighter"); else -> tr("Not dimmed") }
        u.addRow(st, u.row(u.icon(emoji = "🔆"), tr("Brightness at night"),
            tr("How much Layby's own screens dim when the car is in night mode (garages and carports too)"), { Night.setBrightness(this, (br + 1) % 4); render() },
            u.pill(brName, PhoneUi.BLUE, filled = true) { Night.setBrightness(this, (br + 1) % 4); render() }))
        val miles = Prefs.miles(this)
        val hap = Haptics.on(this)
        u.addRow(st, u.row(u.icon(emoji = "📳"), tr("Vibration on the phone"),
            tr("A short tick when you press a button for the car or play a game"), null,
            u.pill(if (hap) tr("On") else tr("Off"), if (hap) PhoneUi.GREEN else PhoneUi.MUTED, filled = hap) { Haptics.set(this, !hap); if (!hap) Haptics.tap(this); render() }))
        val mus = Games.musicOn(this)
        u.addRow(st, u.row(u.icon(emoji = "🎵"), tr("Music in games"),
            tr("Music and race commentary while you play"), null,
            u.pill(if (mus) tr("On") else tr("Off"), if (mus) PhoneUi.GREEN else PhoneUi.MUTED, filled = mus) { Games.setMusic(this, !mus); render() }))
        val cov = Radio.coversOn(this)
        u.addRow(st, u.row(u.icon(res = R.drawable.ms_radio), tr("Radio covers"),
            tr("The album cover of the song on the radio, found by its title on Apple's iTunes"), null,
            u.pill(if (cov) tr("On") else tr("Off"), if (cov) PhoneUi.GREEN else PhoneUi.MUTED, filled = cov) { Radio.setCovers(this, !cov); render() }))
        u.addRow(st, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF283593.toInt()), tr("Speed and distances"),
            tr("In Spaceship mode. Tap to switch."), { Prefs.setMiles(this, !miles); render() },
            u.pill(if (miles) "mph" else "km/h", PhoneUi.BLUE, filled = true) { Prefs.setMiles(this, !miles); render() }))
        val next = Prefs.sp(this).getString("skip_mode", "seek") == "next"
        u.addRow(st, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF5E35B1.toInt()), tr("Next/previous buttons in videos"),
            tr("The steering wheel's skip buttons on YouTube: jump 30 seconds, or go to the next video. Other sites always jump."), null,
            u.pill(if (next) tr("Next video") else tr("Jump 30 s"), PhoneUi.BLUE, filled = true) {
                Prefs.sp(this).edit().putString("skip_mode", if (next) "seek" else "next").apply(); render()
            }))
        // The screen behind the steering wheel: on cars that offer it to apps.
        val claim = Prefs.sp(this).getBoolean("cluster_claim", false)
        val cl = Cluster.wanted(this)
        u.addRow(st, u.row(u.icon(res = R.drawable.ms_rocket, bg = if (Cluster.active) PhoneUi.GREEN else 0xFF37474F.toInt()), tr("Screen behind the steering wheel"),
            if (!cl) tr("Off: Google Maps keeps the screen behind the wheel and its turn messages while Layby is open.") +
                (if (Cluster.pending) " " + tr("Changes the next time you connect.") else "")
            else (if (Cluster.active) tr("Shown on the car now.") + " " else "") +
                tr("Layby shows what plays there, on cars that offer it. While Layby is open, Google Maps leaves that screen.") +
                (if (Cluster.pending) " " + tr("Changes the next time you connect.") else ""),
            { Cluster.setWanted(this, !cl); render() },
            u.pill(if (cl) tr("On") else tr("Off"), if (cl) PhoneUi.GREEN else PhoneUi.MUTED, filled = cl) { Cluster.setWanted(this, !cl); render() }))
        if (cl) u.addRow(st, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF37474F.toInt()), tr("Ask the car"),
            tr("If nothing appears behind the wheel: the car then treats Layby as the navigation app, which stops a Google Maps route.") + " " +
                tr("On some phones it makes web pages black on the car: if that happens, turn it off."),
            null,
            u.pill(if (claim) tr("Ask the car: on") else tr("Ask the car: off"), if (claim) PhoneUi.GREEN else PhoneUi.MUTED, filled = claim) {
                Prefs.sp(this).edit().putBoolean("cluster_claim", !claim).apply(); render()
            }))
        page.addView(st)

        // ---- General ----
        page.addView(u.section(tr("General")))
        val gen = u.card()
        val langName = L10n.LANGUAGES[L10n.chosen(this)].takeUnless { it.isNullOrEmpty() } ?: tr("Phone's language")
        u.addRow(gen, u.row(u.icon(res = R.drawable.ms_web, bg = 0xFF3949AB.toInt()), tr("Language"), tr("%1\$s · English, Italiano, Français, Español, Deutsch, Polski, Türkçe, العربية, 简体中文, Português", langName),
            { chooseLanguage() }, u.chevron()))
        val beta = Updates.beta(this)
        if (Updates.fromStore(this)) u.addRow(gen, u.row(u.icon(res = R.drawable.ms_update, bg = 0xFF8E44AD.toInt()), tr("Updates"),
            tr("Updates come from the app you installed Layby with")))
        else u.addRow(gen, u.row(u.icon(res = R.drawable.ms_update, bg = 0xFF8E44AD.toInt()), tr("Beta versions"),
            if (beta) tr("On · you get test versions first. They can have bugs: report them with “Report a problem”.")
            else tr("Off · you only get finished versions"), null,
            u.pill(if (beta) tr("On") else tr("Off"), if (beta) PhoneUi.GREEN else PhoneUi.MUTED, filled = beta) {
                Updates.setBeta(this, !beta)
                Updates.check(this, force = true) { toast(tr("Layby %1\$s is available", it.version)) }
                render()
            }))
        u.addRow(gen, u.row(u.icon(res = R.drawable.ms_order), tr("All versions"), tr("Release notes and downloads on GitHub"),
            { openLink(Updates.ALL_PAGE) }, u.chevron()))
        page.addView(gen)

        // ---- Help ----
        page.addView(u.section(tr("Help and advanced settings")))
        val help = u.card()
        val red = SetupCheck.items(this, carConnected).count { it.ok == false }
        u.addRow(help, u.row(u.icon(res = R.drawable.ms_list, bg = if (red > 0) PhoneUi.RED else 0xFF455A64.toInt()), tr("Advanced settings and help"),
            if (red > 0) tr("%1\$s things to fix in the setup check · VPN, sound sync, ad blocking, questions and answers, backup", red.toString())
            else tr("Setup check, VPN, sound sync, ad blocking, simple controls, questions and answers, backup"),
            { startActivity(Intent(this, HelpActivity::class.java).putExtra("advanced", true)) }, u.chevron()))
        u.addRow(help, u.row(u.icon(res = R.drawable.ms_web, bg = PhoneUi.BLUE), tr("Report a problem"),
            tr("Opens a GitHub issue with your Layby version, phone, Android and browser details filled in. Add what happened and a screenshot."),
            { openLink(Diagnostics.reportUrl(this)) }, u.chevron()))
        page.addView(help)

        // ---- About ----
        page.addView(u.section(tr("About")))
        val about = u.card()
        u.addRow(about, u.row(u.icon(res = R.drawable.ms_favorite, bg = 0xFFFF5E5B.toInt()), tr("Free, no ads"),
            tr("Layby is free, with no ads of its own and no advertising tracking. It sends anonymous usage statistics (which features are used, ") +
            tr("never what you watch or anything personal) that you can turn off below. ") +
            tr("If you'd like to say thanks, you can buy me a coffee."),
            { openLink(KOFI) }, u.pill(tr("Buy me a coffee"), PhoneUi.ACCENT, filled = true) { openLink(KOFI) }))
        val on = Stats.isOn(this)
        u.addRow(about, u.row(u.icon(res = R.drawable.ms_shield, bg = 0xFF455A64.toInt()), tr("Anonymous usage statistics"),
            if (on) tr("On · which features and built-in services are used, car sessions, crashes, versions. No web addresses, titles, sign-ins or location.")
            else tr("Off · nothing is sent"), null,
            u.pill(if (on) tr("On") else tr("Off"), if (on) PhoneUi.GREEN else PhoneUi.MUTED, filled = on) {
                Stats.setOn(this, !on); Stats.setNoticeShown(this); render()
            }))
        u.addRow(about, u.row(u.icon(res = R.drawable.ms_web), tr("Privacy details"), tr("Exactly what is and isn't collected"),
            { openLink("https://github.com/macchinina/layby/blob/main/docs/PRIVACY.md") }, u.chevron()))
        page.addView(about)
        page.addView(u.note(tr("Layby %1\$s · Android %2\$s · %3\$s %4\$s", Updates.current(this), Build.VERSION.RELEASE, Build.MANUFACTURER, Build.MODEL)).apply {
            // Hidden developer menu: tap the version 5 times
            setOnClickListener {
                val now = android.os.SystemClock.elapsedRealtime()
                devTaps = if (now - devTapAt < 1500) devTaps + 1 else 1; devTapAt = now
                if (devTaps >= 5) { devTaps = 0; developerMenu() }
            }
        })
    }

    private var devTaps = 0
    private var devTapAt = 0L

    /** Hidden developer menu (5 taps on the version). Testing aids only: nothing here can show video while moving. */
    private fun developerMenu() {
        val pretend = CarController.pretendDriving
        val items = arrayOf(
            "Pretend to be driving: " + if (pretend) "on" else "off",
            "Car state now",
            "Last crash",
            "Setup check summary",
        )
        AlertDialog.Builder(this).setTitle("Developer menu")
            .setItems(items) { _, i ->
                when (i) {
                    0 -> { CarController.pretendDriving = !pretend
                        toast(if (!pretend) "The car screen now behaves as if moving, until you turn this off or Layby restarts" else "Back to the real speed") }
                    1 -> showText("Car state now", CarController.debugState())
                    2 -> showText("Last crash", CrashLog.last(this) ?: "No crash recorded")
                    3 -> showText("Setup check summary", SetupCheck.summary(this))
                }
            }
            .setNegativeButton("Close", null).show()
    }

    private fun showText(title: String, text: String) {
        val pad = (16 * resources.displayMetrics.density).toInt()
        val body = android.widget.ScrollView(this).apply {
            addView(android.widget.TextView(this@HelpActivity).apply { this.text = text; textSize = 13f; setTextIsSelectable(true); setPadding(pad, pad / 2, pad, 0) })
        }
        AlertDialog.Builder(this).setTitle(title).setView(body)
            .setNeutralButton(tr("Copy")) { _, _ ->
                getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("Layby", text))
                toast(tr("Copied"))
            }
            .setPositiveButton(tr("Close")) { _, _ -> developerMenu() }.show()
    }

    /** The performance report, to copy or share (for example into a GitHub issue). It stays on the phone otherwise. */
    private fun showPerfReport() {
        val text = Perf.report(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val body = android.widget.ScrollView(this).apply {
            addView(android.widget.TextView(this@HelpActivity).apply { this.text = text; textSize = 13f; setTextIsSelectable(true); setPadding(pad, pad / 2, pad, 0) })
        }
        AlertDialog.Builder(this).setTitle(tr("Performance report")).setView(body)
            .setPositiveButton(tr("Share")) { _, _ ->
                try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), tr("Performance report"))) } catch (_: Exception) {}
            }
            .setNeutralButton(tr("Copy")) { _, _ ->
                getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("Layby", text))
                toast(tr("Copied"))
            }
            .setNegativeButton(tr("Close"), null).show()
    }

    private fun confirmRestore(uri: Uri) {
        AlertDialog.Builder(this).setTitle(tr("Restore these settings?"))
            .setMessage(tr("Your current settings are replaced by the ones in the file, and its games and saves are added. Sign-ins stay as they are."))
            .setPositiveButton(tr("Restore")) { _, _ ->
                toast(tr("Restoring…"))
                Backup.importAll(this, uri) { ok ->
                    if (ok) { toast(tr("Restored. Layby is restarting…")); page.postDelayed({ Backup.restart(this) }, 600) }
                    else toast(tr("That file isn't a Layby backup"))
                }
            }
            .setNegativeButton(tr("Cancel"), null).show()
    }

    private fun openLink(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: Exception) { toast(tr("Open %1\$s in your browser", url)) }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
    /** Audio delay: 0–1000 ms in 20 ms steps, applied live to the car screen while you adjust it. */
    private fun audioDelayDialog() {
        val sp = Prefs.sp(this); val start = sp.getInt("audio_delay_ms", 0)
        val label = android.widget.TextView(this).apply { textSize = 22f; gravity = android.view.Gravity.CENTER }
        fun show(ms: Int) { label.text = if (ms == 0) tr("Off") else "$ms ms" }
        val bar = android.widget.SeekBar(this).apply { max = 50; progress = start / 20
            setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: android.widget.SeekBar, p: Int, user: Boolean) { val ms = p * 20; show(ms); sp.edit().putInt("audio_delay_ms", ms).apply(); CarController.applyAudioDelay(ms) }
                override fun onStartTrackingTouch(b: android.widget.SeekBar) {}
                override fun onStopTrackingTouch(b: android.widget.SeekBar) {}
            }) }
        show(start)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(pad, pad / 2, pad, 0); addView(label); addView(bar) }
        AlertDialog.Builder(this).setTitle(tr("Sound and picture in sync"))
            .setMessage(tr("On the car the picture often arrives a little after the sound. Play a video with people talking and slide until their lips match. Works on websites like YouTube; most people need 100–300 ms."))
            .setView(box).setPositiveButton(tr("Done")) { _, _ -> recreate() }
            .setOnCancelListener { recreate() }.show()
    }
}

/** Details for "Report a problem" and the install check. */
object Diagnostics {
    private const val NEW_ISSUE = "https://github.com/macchinina/layby/issues/new"

    fun installer(c: Context): String? = try {
        if (Build.VERSION.SDK_INT >= 30) c.packageManager.getInstallSourceInfo(c.packageName).installingPackageName
        else @Suppress("DEPRECATION") c.packageManager.getInstallerPackageName(c.packageName)
    } catch (e: Exception) { null }

    /** Android Auto lists sideloaded apps only when they look installed by Google Play (what AA Enabler & co. do). */
    fun installerLooksOk(pkg: String?) = pkg == "com.android.vending" || pkg == "com.google.android.feedback"

    fun installerName(pkg: String?) = when (pkg) {
        null -> tr("an unknown app")
        "com.android.vending" -> tr("Google Play (as Android Auto expects)")
        "com.google.android.packageinstaller", "com.android.packageinstaller" -> tr("Android's file installer")
        else -> pkg
    }

    private fun versionOf(c: Context, pkg: String) = try { c.packageManager.getPackageInfo(pkg, 0).versionName ?: "?" } catch (e: Exception) { tr("not installed") }

    fun webViewVersion(): String = try {
        if (Build.VERSION.SDK_INT >= 26) android.webkit.WebView.getCurrentWebViewPackage()?.versionName ?: "?" else "?"
    } catch (e: Exception) { "?" }

    fun text(c: Context): String = buildString {
        appendLine("- Layby: ${Updates.current(c)}${if (Updates.beta(c)) " (beta versions on)" else ""}")
        appendLine("- Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("- Android Auto: ${versionOf(c, "com.google.android.projection.gearhead")}")
        appendLine("- Browser engine (WebView): ${webViewVersion()}")
        appendLine("- Installed by: ${installerName(installer(c))}")
        appendLine("- Setup check: ${SetupCheck.summary(c)}")
        appendLine("- Services: ${Sites.load(c).joinToString { it.name + if (it.desktop) " (computer)" else " (phone)" }.ifBlank { "none" }}")
        CrashLog.last(c)?.let { appendLine("- Last crash: ${it.lines().firstOrNull()?.take(200)}") }
    }

    fun reportUrl(c: Context): String {
        val body = "**What happened?**\n\n\n**What did you expect?**\n\n\n**Screenshots** (drag them here)\n\n\n**Details** (filled in by Layby)\n" + text(c)
        return Uri.parse(NEW_ISSUE).buildUpon()
            .appendQueryParameter("title", "")
            .appendQueryParameter("body", body)
            .build().toString()
    }
}

/** Backup of every setting file as one zip. Sign-ins (cookies) live elsewhere and stay out. */
object Backup {
    private const val PREFS_FILE = "carhub.xml"
    private val SERVERS = Regex("""<string name="media_servers">[^<]*</string>""")
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun dir(c: Context) = File(c.applicationInfo.dataDir, "shared_prefs")

    /** Layby's own settings only: not the update check, nor files Android's browser or Google libraries keep. */
    // Not the anonymous statistics ID (each phone counts once) and not the VPN logins.
    private fun keep(name: String) = name.endsWith(".xml") && name != "updates.xml" && name != "vpn.xml" && name != "stats.xml" &&
        !name.startsWith("WebView") && !name.startsWith("com.google") && !name.startsWith("androidx")

    // ---- Games: retro game files and saves (in Layby's files), and the other games' progress and records,
    // which they keep in their pages' browser storage (one store per address: the games' files, the retro console).
    private val STORES = mapOf("games" to "file:///android_asset/games/", "retro" to "${RetroClient.ORIGIN}/assets/games/retro/")
    private val FILE_DIRS = listOf("roms", "rom-states", "tv-edits")

    /** Reads one store's browser storage with an invisible page at its address; null if it couldn't. */
    private fun readStore(a: android.app.Activity, base: String, done: (String?) -> Unit) = withPage(a, base,
        "(function(){var o={};for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);o[k]=localStorage.getItem(k);}return JSON.stringify(o);})()") { r ->
        done(r?.let { try { org.json.JSONArray("[$it]").optString(0, null) } catch (_: Exception) { null } }?.takeIf { it != "null" && it.startsWith("{") })
    }

    private fun writeStore(a: android.app.Activity, base: String, json: String, done: () -> Unit) = withPage(a, base,
        "(function(o){for(var k in o){try{localStorage.setItem(k,o[k]);}catch(e){}}return 1;})(" + json + ")") { done() }

    private fun withPage(a: android.app.Activity, base: String, js: String, done: (String?) -> Unit) {
        val w = android.webkit.WebView(a)
        var finished = false
        fun end(r: String?) { if (finished) return; finished = true; done(r); try { w.destroy() } catch (_: Exception) {} }
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        @Suppress("DEPRECATION") run { w.settings.allowFileAccess = true; w.settings.allowFileAccessFromFileURLs = true }
        w.webViewClient = object : SafeWebClient({ end(null) }) {
            override fun onPageFinished(v: android.webkit.WebView, url: String?) { v.evaluateJavascript(js) { end(it) } }
        }
        w.postDelayed({ end(null) }, 8000)
        w.loadDataWithBaseURL(base, "<html><body></body></html>", "text/html", "utf-8", null)
    }

    /** Settings, games and saves, in the background (game files can be large); [done] runs on the main thread. */
    fun exportAll(a: android.app.Activity, uri: Uri, done: (Boolean) -> Unit) {
        val stores = HashMap<String, String>()
        val keys = STORES.keys.toList()
        fun next(i: Int) {
            if (i == keys.size) {
                Thread {
                    val ok = export(a, uri, stores)
                    a.runOnUiThread { done(ok) }
                }.start(); return
            }
            readStore(a, STORES.getValue(keys[i])) { r -> if (r != null) stores[keys[i]] = r; next(i + 1) }
        }
        next(0)
    }

    fun importAll(a: android.app.Activity, uri: Uri, done: (Boolean) -> Unit) {
        Thread {
            val stores = HashMap<String, String>()
            val ok = import(a, uri, stores)
            a.runOnUiThread {
                if (!ok) { done(false); return@runOnUiThread }
                val keys = stores.keys.filter { it in STORES }
                fun next(i: Int) {
                    if (i == keys.size) { done(true); return }
                    writeStore(a, STORES.getValue(keys[i]), stores.getValue(keys[i])) { next(i + 1) }
                }
                next(0)
            }
        }.start()
    }

    private fun safeName(n: String) = n.isNotEmpty() && '/' !in n && '\\' !in n && !n.startsWith(".")

    fun export(c: Context, uri: Uri, stores: Map<String, String> = emptyMap()): Boolean = try {
        c.contentResolver.openOutputStream(uri)!!.use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("layby-backup.txt")); zip.write("Layby ${Updates.current(c)}".toByteArray()); zip.closeEntry()
                FILE_DIRS.forEach { d ->
                    File(c.filesDir, d).listFiles()?.filter { it.isFile }?.forEach { f ->
                        zip.putNextEntry(ZipEntry("$d/${f.name}")); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                    }
                }
                stores.forEach { (k, v) -> zip.putNextEntry(ZipEntry("storage/$k.json")); zip.write(v.toByteArray(Charsets.UTF_8)); zip.closeEntry() }
                // 5.0: the podcasts you follow and where you stopped (the episode lists come back from each feed).
                try {
                    val dao = app.layby.core.db.LaybyDb.get(c).podcasts()
                    val json = app.layby.core.db.PodcastBackup.toJson(dao.subscriptions(), dao.withProgress())
                    zip.putNextEntry(ZipEntry("podcasts/podcasts.json")); zip.write(json.toByteArray(Charsets.UTF_8)); zip.closeEntry()
                } catch (_: Exception) {}
                dir(c).listFiles { f -> keep(f.name) }?.forEach { f ->
                    zip.putNextEntry(ZipEntry("prefs/" + f.name))
                    // My media sign-ins (tokens, Kodi's password) stay on the phone, like the VPN logins.
                    if (f.name == PREFS_FILE) zip.write(f.readText().replace(SERVERS, "").toByteArray()) else f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
        true
    } catch (e: Exception) { false }

    // Limits for a restore: a damaged or hostile zip must not fill the phone or run out of memory.
    private const val MAX_ENTRIES = 3000
    private const val MAX_SETTING_BYTES = 2L * 1024 * 1024         // one settings or game-progress file
    private const val MAX_GAME_BYTES = 64L * 1024 * 1024           // one retro game or save (the import limit)
    private const val MAX_TOTAL_BYTES = 2L * 1024 * 1024 * 1024    // everything together

    private class TooBig : Exception()
    private object NullOut : java.io.OutputStream() { override fun write(b: Int) {}; override fun write(b: ByteArray, off: Int, len: Int) {} }

    /** Copies at most [max] bytes of the current zip entry; more = the restore stops. */
    private fun readLimited(zip: ZipInputStream, max: Long, total: LongArray, out: java.io.OutputStream) {
        val buf = ByteArray(64 * 1024)
        var n = 0L
        while (true) {
            val r = zip.read(buf); if (r < 0) break
            n += r; total[0] += r
            if (n > max || total[0] > MAX_TOTAL_BYTES) throw TooBig()
            out.write(buf, 0, r)
        }
    }

    /**
     * Restores in two steps: everything is first unpacked into a private temporary folder, with size limits, and
     * checked (it must be a Layby backup); only then are games and saves moved into place and settings written.
     * Anything wrong, and nothing on the phone has changed.
     */
    fun import(c: Context, uri: Uri, stores: MutableMap<String, String> = HashMap()): Boolean {
        val tmp = File(c.cacheDir, "restore-${System.currentTimeMillis()}").apply { mkdirs() }
        return try { importStaged(c, uri, stores, tmp) } catch (e: Exception) { false } finally { tmp.deleteRecursively() }
    }

    private fun importStaged(c: Context, uri: Uri, stores: MutableMap<String, String>, tmp: File): Boolean {
        val files = HashMap<String, ByteArray>()
        val staged = ArrayList<Pair<File, File>>()   // temporary file -> its final place
        var marked = false
        var podcasts: Pair<List<app.layby.core.db.Feed>, List<app.layby.core.db.Episode>>? = null
        val total = LongArray(1)
        var entries = 0
        c.contentResolver.openInputStream(uri)!!.use { inp ->
            ZipInputStream(inp).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (++entries > MAX_ENTRIES) return false
                    if (e.isDirectory) continue
                    if (e.name == "layby-backup.txt") { marked = true; readLimited(zip, 4096, total, NullOut); continue }
                    val d = e.name.substringBefore('/'); val n = e.name.substringAfter('/', "")
                    // Retro games and their saves: unpacked to the temporary folder first (they can be large).
                    if (d in FILE_DIRS && safeName(n) && n.length <= 160) {
                        val t = File(tmp, "$d-${staged.size}")
                        t.outputStream().use { readLimited(zip, MAX_GAME_BYTES, total, it) }
                        staged += t to File(File(c.filesDir, d), n)
                        continue
                    }
                    if (e.name == "podcasts/podcasts.json") {
                        val b = java.io.ByteArrayOutputStream(); readLimited(zip, 16L * 1024 * 1024, total, b)
                        podcasts = try { app.layby.core.db.PodcastBackup.fromJson(b.toString("UTF-8")) } catch (_: Exception) { null }
                        continue
                    }
                    if (d == "storage" && n.endsWith(".json") && safeName(n) && n.removeSuffix(".json") in STORES) {
                        val b = java.io.ByteArrayOutputStream(); readLimited(zip, MAX_SETTING_BYTES, total, b)
                        val txt = b.toString("UTF-8")
                        // Read as data and written out again: the text goes into a page as script, so a changed
                        // backup must not be able to slip code in after the opening "{".
                        val obj = try { org.json.JSONObject(txt) } catch (_: Exception) { null }
                        if (obj != null) stores[n.removeSuffix(".json")] = obj.toString()
                        continue
                    }
                    val name = e.name.removePrefix("prefs/")
                    // Only plain setting files: no folders, no "../" tricks.
                    if (e.name.startsWith("prefs/") && keep(name) && '/' !in name && !name.startsWith(".")) {
                        val b = java.io.ByteArrayOutputStream(); readLimited(zip, MAX_SETTING_BYTES, total, b)
                        files[name] = b.toByteArray()
                        continue
                    }
                    // 6.0: anything else is read through the same limits and dropped, so a huge unknown entry
                    // can't make the restore unpack it for nothing (the zip stream would otherwise do it unseen).
                    readLimited(zip, MAX_GAME_BYTES, total, NullOut)
                }
            }
        }
        if (!marked || (files.isEmpty() && stores.isEmpty() && staged.isEmpty() && podcasts == null)) return false
        // Enough room for the games? They are already unpacked on the same storage and only moved, so they need no
        // second copy's room (counting it refused restores on nearly full phones); a margin is still kept.
        val sameStorage = try { android.system.Os.stat(c.cacheDir.path).st_dev == android.system.Os.stat(c.filesDir.path).st_dev } catch (_: Exception) { false }
        val needed = (if (sameStorage) 0L else staged.sumOf { it.first.length() }) + 50L * 1024 * 1024
        if (staged.isNotEmpty() && c.filesDir.usableSpace < needed) return false
        staged.forEach { (from, to) ->
            to.parentFile?.mkdirs()
            if (!from.renameTo(to)) { from.copyTo(to, overwrite = true); from.delete() }
        }
        if (staged.any { it.second.parentFile?.name == "tv-edits" }) { app.layby.tv.ChannelEdits.forget(); app.layby.tv.TvRepo.editsChanged(c) }
        return run {
            dir(c).mkdirs()
            // Each phone keeps its own online player ID (friend code): two phones with the same one could never see each other.
            val myId = Prefs.sp(c).getString("online_id", null)
            val myServers = Prefs.sp(c).getString("media_servers", null)
            files.forEach { (n, b) ->
                var bytes = b
                if (n == PREFS_FILE) {
                    val xml = String(b, Charsets.UTF_8)
                    // Removed whatever the backup holds, then this phone's own added back (a backup without one
                    // used to leave the phone with no friend code at all).
                    var cleaned = xml.replace(Regex("""<string name="online_id">[^<]*</string>"""), "")
                    if (myId != null) {
                        cleaned = cleaned.replace(Regex("<map\\s*/>"), "<map></map>")
                        cleaned = cleaned.replace("</map>", "    <string name=\"online_id\">${esc(myId)}</string>\n</map>")
                    }
                    // Keep the servers already added on this phone.
                    cleaned = cleaned.replace(SERVERS, "")
                    if (myServers != null) {
                        cleaned = cleaned.replace(Regex("<map\\s*/>"), "<map></map>") // an empty settings file has no </map> to add to
                        cleaned = cleaned.replace("</map>", "    <string name=\"media_servers\">${esc(myServers)}</string>\n</map>")
                    }
                    bytes = cleaned.toByteArray(Charsets.UTF_8)
                }
                File(dir(c), n).writeBytes(bytes)
            }
            // Podcasts: followed again, progress put back; podcasts already on this phone are kept.
            podcasts?.let { (feeds, eps) ->
                try {
                    val db = app.layby.core.db.LaybyDb.get(c); val dao = db.podcasts()
                    db.runInTransaction {
                        feeds.forEach { f -> val old = dao.feed(f.id); if (old == null) dao.saveFeed(f) else dao.setSubscribed(f.id, true) }
                        dao.addEpisodes(eps)
                        eps.forEach { e -> dao.setProgress(e.id, e.positionMs, e.played) }
                    }
                } catch (_: Exception) {}
            }
            true
        }
    }

    /** Settings are kept in memory while Layby runs: start it again so it reads the restored files. */
    fun restart(c: Context) {
        // Ask Android to open Layby's home screen, then end this process: Android starts a fresh one for it.
        val i = c.packageManager.getLaunchIntentForPackage(c.packageName)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        c.startActivity(i)
        Runtime.getRuntime().exit(0)
    }
}
