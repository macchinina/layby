package app.layby

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.addCallback
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** Phone screen: the launchpad for the car, and the settings (sign in to each service, send pages to the car, manage the list). */
class MainActivity : AppCompatActivity() {
    private lateinit var list: LinearLayout
    private var pad: LaunchpadView? = null
    private var padScroll: ScrollView? = null
    private var settingsScroll: ScrollView? = null
    private var nav: LinearLayout? = null
    private var onPad = false
    private lateinit var ui: PhoneUi
    private var carUi: CarUi? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        AdBlock.init(this)
        Vpn.init(this)
        if (isOnCarDisplay()) { showCarScreen(); return }
        title = tr("Layby")
        window.decorView.post { CrashLog.showIfAny(this) }
        // Allow the "source about to expire" alerts, and start the background checks.
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)
        app.layby.tv.TvHealthWorker.schedule(this)
        ui = PhoneUi(this)
        buildTabs()
    }

    /** Two tabs: Launchpad (the phone as the car's remote) and Settings (everything that was here before). */
    private fun buildTabs() {
        supportActionBar?.hide()
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(40)) }
        val settings = ScrollView(this).apply { setBackgroundColor(PhoneUi.BG); addView(list) }
        val lp = LaunchpadView(this)
        val lps = ScrollView(this).apply { addView(lp) }
        pad = lp; padScroll = lps; settingsScroll = settings
        val content = android.widget.FrameLayout(this).apply {
            addView(lps, android.widget.FrameLayout.LayoutParams(-1, -1))
            addView(settings, android.widget.FrameLayout.LayoutParams(-1, -1))
        }
        val bar = LinearLayout(this)
        nav = bar
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(bar, LinearLayout.LayoutParams(-1, ui.dp(60)))
        })
        lp.onState = { connected, driving ->
            // While driving there are no tabs: settings wait until you park, and the launchpad stays in front.
            bar.visibility = if (driving) android.view.View.GONE else android.view.View.VISIBLE
            if (driving && !onPad) showTab(true)
            if (connected && !driving && !userPicked) showTab(true)
            styleNav()
        }
        showTab(CarController.ui != null)
    }

    private var userPicked = false

    /** On the Settings tab the launchpad doesn't tick: this checks once a second whether the car started moving. */
    private val drivingWatch = object : Runnable {
        override fun run() {
            if (!onPad && CarController.ui != null && CarController.isDriving) { showTab(true); pad?.refresh() }
            else window.decorView.postDelayed(this, 1000)
        }
    }

    private fun showTab(launchpad: Boolean) {
        onPad = launchpad
        padScroll?.visibility = if (launchpad) android.view.View.VISIBLE else android.view.View.GONE
        settingsScroll?.visibility = if (launchpad) android.view.View.GONE else android.view.View.VISIBLE
        if (launchpad) pad?.start() else pad?.stop()
        window.decorView.removeCallbacks(drivingWatch)
        if (!launchpad && carUi == null) window.decorView.postDelayed(drivingWatch, 1000)
        styleNav()
    }

    private fun styleNav() {
        val bar = nav ?: return
        val p = if (onPad) Look.of(this) else Look.DARK
        bar.removeAllViews()
        bar.setBackgroundColor(if (onPad) p.card else 0xFF12121B.toInt())
        window.decorView.setBackgroundColor(if (onPad) p.bg else PhoneUi.BG)
        fun item(label: String, icon: Int, active: Boolean, go: () -> Unit) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            val c = if (active) p.accentStrong.let { if (p.dark) p.accent else it } else p.muted
            addView(android.widget.ImageView(this@MainActivity).apply { setImageResource(icon); imageTintList = android.content.res.ColorStateList.valueOf(c) }, LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)))
            addView(TextView(this@MainActivity).apply { text = label; textSize = 12f; setTextColor(c); gravity = Gravity.CENTER })
            contentDescription = label
            setOnClickListener { userPicked = true; go() }
        }
        bar.addView(item(tr("Launchpad"), R.drawable.ms_tiles, onPad) { showTab(true) }, LinearLayout.LayoutParams(0, -1, 1f))
        bar.addView(item(tr("Settings"), R.drawable.ms_edit, !onPad) { showTab(false) }, LinearLayout.LayoutParams(0, -1, 1f))
    }

    /** The cockpit's look: grouped like on the car; the car's cockpit switches to it at once if it's open. */
    private fun pickCockpit() {
        val looks = CockpitLooks.all(this)
        if (looks.isEmpty()) return
        val now = CockpitLooks.chosen(this)
        val labels = looks.map { (if (it.id == now) "✓  " else "     ") + CockpitLooks.catName(it.cat) + " · " + it.name }.toTypedArray()
        android.app.AlertDialog.Builder(this).setTitle(tr("Cockpit look"))
            .setItems(labels) { _, i ->
                CockpitLooks.choose(this, looks[i].id)
                toast(if (CarController.ui != null) tr("Shown on the car's cockpit") else tr("Saved: the car's cockpit will use it"))
                render()
            }
            .setNegativeButton(tr("Close"), null).show()
    }

    override fun onResume() {
        super.onResume()
        if (carUi == null && Sites.isFirstRun(this)) { startActivity(Intent(this, ServicesActivity::class.java)); Sites.save(this, Sites.load(this)) }
        if (carUi == null) render()
        if (carUi == null && onPad) pad?.start()
        if (carUi == null && !onPad) { window.decorView.removeCallbacks(drivingWatch); window.decorView.post(drivingWatch) }
        if (carUi == null) { showStatsNoticeOnce(); Stats.daily(this); Stats.flush(this) }
        if (carUi == null) Updates.check(this) { render() } // a quick look on GitHub, at most every 6 hours
        if (carUi == null && !Sites.isFirstRun(this)) Premium.maybeRemind(this)
    }

    /** Android Auto opens us on its own display; the phone screen is the default display. */
    private fun isOnCarDisplay(): Boolean {
        @Suppress("DEPRECATION")
        val d: Display? = if (Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay
        return d != null && d.displayId != Display.DEFAULT_DISPLAY
    }

    private fun showCarScreen() {
        supportActionBar?.hide()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val ui = CarUi(this, withToolbar = true)
        carUi = ui
        CarController.activityUi = ui
        setContentView(ui)
        CarMedia.start(this)
        onBackPressedDispatcher.addCallback(this) { if (!ui.handleBack()) finish() }
    }

    override fun onPause() {
        pad?.stop()
        window.decorView.removeCallbacks(drivingWatch)
        super.onPause()
    }

    override fun onDestroy() {
        carUi?.let { ui ->
            if (CarController.activityUi === ui) CarController.activityUi = null
            ui.destroy()
        }
        super.onDestroy()
    }

    private fun render() {
        if (!::list.isInitialized) return // opened on the car display: no phone page to draw
        list.removeAllViews()
        val u = ui
        list.addView(u.title(tr("Settings"), tr("Sign in once here: the car uses the same sign-ins.")))

        // A new version is out
        Updates.available(this)?.let { up ->
            val card = u.card()
            u.addRow(card, u.row(u.icon(res = R.drawable.ms_update, bg = PhoneUi.GREEN), tr("Layby %1\$s is out", up.version),
                tr("You have %1\$s.", Updates.current(this)) + (if (up.notes.isNotBlank()) "\n" + up.notes else ""), null))
            u.addRow(card, LinearLayout(this).apply {
                gravity = Gravity.END
                setPadding(u.dp(12), u.dp(4), u.dp(12), u.dp(10))
                addView(u.pill(tr("Later"), PhoneUi.MUTED) { Updates.dismiss(this@MainActivity); render() },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = u.dp(8) })
                addView(u.pill(tr("What's new"), PhoneUi.BLUE) { openLink(Updates.PAGE) },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = u.dp(8) })
                addView(u.pill(tr("Download"), PhoneUi.GREEN, filled = true) {
                    toast(tr("Install it the same way as before (AA Enabler, UnknownAuto or KingInstaller) so Android Auto keeps showing Layby"))
                    openLink(up.apkUrl)
                })
            })
            list.addView(card, u.lp(4))
        }

        // Installed (or updated) without one of the installers: Android Auto then hides Layby. The usual cause is
        // tapping the downloaded update file instead of opening it with AA Enabler, UnknownAuto or KingInstaller.
        val inst = Diagnostics.installer(this)
        val hideKey = "installer_warn_hidden_" + (inst ?: "none") + "_" + Updates.current(this)
        if (!Diagnostics.installerLooksOk(inst) && !getSharedPreferences("ui", MODE_PRIVATE).getBoolean(hideKey, false)) {
            val card = u.card()
            u.addRow(card, u.row(u.icon(emoji = "⚠️"), tr("Android Auto is hiding Layby"),
                tr("This version was installed by %1\$s, so Layby doesn't show up in the car. Install the same file again with AA Enabler, UnknownAuto or KingInstaller, over this one: no need to uninstall, nothing is lost.",
                    Diagnostics.installerName(inst)), null))
            u.addRow(card, LinearLayout(this).apply {
                gravity = Gravity.END
                setPadding(u.dp(12), u.dp(4), u.dp(12), u.dp(10))
                addView(u.pill(tr("It works, hide"), PhoneUi.MUTED) {
                    getSharedPreferences("ui", MODE_PRIVATE).edit().putBoolean(hideKey, true).apply(); render()
                }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = u.dp(8) })
                addView(u.pill(tr("How to"), PhoneUi.BLUE, filled = true) {
                    val l = L10n.lang.ifBlank { java.util.Locale.getDefault().language }.take(2)
                    val f = if (l in setOf("it", "de", "es", "fr", "pl", "tr", "ar")) "INSTALL.$l.md" else "INSTALL.md"
                    openLink("https://github.com/macchinina/layby/blob/main/docs/$f")
                })
            })
            list.addView(card, u.lp(4))
        }

        // Team radio: a soundboard while a Formula One cockpit is chosen
        if (TeamRadio.f1Look(this)) {
            list.addView(u.section(tr("Team radio")))
            val rc = u.card()
            val m = TeamRadio.mode(this)
            u.addRow(rc, u.row(u.icon(emoji = "🎧"), tr("F1 team radio"),
                when (m) { TeamRadio.AUTO -> tr("Messages now and then on the car, and these buttons"); TeamRadio.BUTTONS -> tr("Only when you press a button"); else -> tr("Off") },
                null, u.pill(when (m) { TeamRadio.AUTO -> tr("Auto"); TeamRadio.BUTTONS -> tr("Buttons"); else -> tr("Off") }, PhoneUi.BLUE, filled = m != TeamRadio.OFF) {
                    TeamRadio.setMode(this, (m + 2) % 3); render() // Auto → Buttons → Off
                }))
            if (m != TeamRadio.OFF) TeamRadio.BOARD.chunked(2).forEach { pair ->
                u.addRow(rc, LinearLayout(this).apply {
                    setPadding(u.dp(12), u.dp(4), u.dp(12), u.dp(4))
                    pair.forEach { l ->
                        addView(u.pill("▶ " + l.text, PhoneUi.ACCENT) { TeamRadio.press(this@MainActivity, l)?.let { toast(it) } },
                            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(u.dp(4), 0, u.dp(4), 0) })
                    }
                })
            }
            list.addView(rc)
        }

        // Live TV
        list.addView(u.section(tr("Live TV")))
        val tvCard = u.card()
        val channels = app.layby.tv.TvRepo.channels.size
        u.addRow(tvCard, u.row(u.icon(bg = PhoneUi.ACCENT, res = R.drawable.ic_tv), tr("Watch Live TV"),
            if (channels > 0) tr("%1\$s channels · guide, favourites, recordings", channels) else tr("Your playlists, with automatic backups"),
            { startActivity(Intent(this, app.layby.tv.PhoneLiveTvActivity::class.java)) }, u.chevron()))
        u.addRow(tvCard, u.row(u.icon(res = app.layby.R.drawable.ms_folder), tr("Sources & folders"), tr("Playlists, backup order, expiry, folders"),
            { startActivity(Intent(this, app.layby.tv.PhoneTvActivity::class.java)) }, u.chevron()))
        list.addView(tvCard)

        // Streaming services
        list.addView(u.section(tr("Streaming services")))
        val svc = u.card()
        u.addRow(svc, u.row(u.icon(emoji = "🔎"), tr("Find a film or series"), tr("Which of your services has it, or which other one does"),
            { startActivity(Intent(this, FindActivity::class.java)) }, u.chevron()))
        Sites.load(this).forEach { s ->
            u.addRow(svc, u.row(u.icon(url = Sites.iconUrl(s)), s.name, Site.shownHost(s.url), null,
                u.pill(tr("Sign in"), PhoneUi.BLUE) { openOnPhone(s) },
                u.pill(tr("On car"), PhoneUi.ACCENT, filled = true) {
                    toast(CarController.openFromPhone(s.url, s.desktop) ?: tr("Opened on the car screen"))
                }))
        }
        u.addRow(svc, u.row(u.icon(res = app.layby.R.drawable.ms_edit), tr("Edit streaming services"), tr("Add, remove or reorder"),
            { startActivity(Intent(this, ServicesActivity::class.java)) }, u.chevron()))
        list.addView(svc)

        // My media: Plex, Jellyfin, Emby and Kodi
        list.addView(u.section(tr("My media")))
        val mm = u.card()
        val servers = MediaServers.all(this)
        u.addRow(mm, u.row(u.icon(emoji = "🎬", bg = 0xFF5B2C83.toInt()), tr("Plex, Jellyfin, Emby and Kodi"),
            if (servers.isEmpty()) tr("Sign in to your own media server to watch it on the car") else servers.joinToString(" · ") { it.name },
            { startActivity(Intent(this, MediaServersActivity::class.java)) }, u.chevron()))
        list.addView(mm)

        // Sport
        list.addView(u.section(tr("Sport")))
        val sp = u.card()
        val follows = Follows.all(this)
        u.addRow(sp, u.row(u.icon(res = app.layby.R.drawable.ms_stadium), tr("My teams"),
            if (follows.isEmpty()) tr("Pick teams or competitions (football, F1, NBA…) to see their next game on the car") else follows.joinToString(" · ") { it.name },
            { startActivity(Intent(this, TeamsActivity::class.java)) }, u.chevron()))
        list.addView(sp)

        // Extras
        list.addView(u.section(tr("Extras")))
        val ex = u.card()
        u.addRow(ex, u.row(u.icon(res = app.layby.R.drawable.ms_landscape, bg = 0xFF1F4E79.toInt()), tr("Screensaver"), tr("Aerial videos, day or night by the clock"),
            { startActivity(Intent(this, ScreensaverActivity::class.java)) },
            u.pill(tr("Videos"), PhoneUi.BLUE) { startActivity(Intent(this, ScreensaverSettingsActivity::class.java)) }))
        u.addRow(ex, u.row(u.icon(res = app.layby.R.drawable.ms_screen, bg = 0xFF00439C.toInt()),
            if (Mirror.isRunning) tr("Stop showing the phone on the car") else tr("Phone screen on the car"),
            tr("Use the car display as a monitor for any phone app, e.g. game streaming with a Bluetooth controller (parked only)"),
            {
                if (Mirror.isRunning) { Mirror.stop(); toast(tr("Stopped showing the phone on the car screen")); render() }
                else Mirror.start(this)
            }, u.chevron()))
        val vidsOn = VideosView.hasAccess(this)
        u.addRow(ex, u.row(u.icon(res = app.layby.R.drawable.ms_video, bg = 0xFF00695C.toInt()), tr("Phone videos on the car"),
            if (vidsOn) tr("On · the Phone videos tile plays the videos saved on this phone")
            else tr("Tap Allow so the Phone videos tile can show the videos saved on this phone"),
            null,
            u.pill(if (vidsOn) tr("On") else tr("Allow"), if (vidsOn) PhoneUi.GREEN else PhoneUi.BLUE, filled = vidsOn) {
                if (!vidsOn) {
                    // Asked before and refused: Android won't ask again, so open Layby's settings page instead.
                    val asked = Prefs.sp(this).getBoolean("asked_videos", false)
                    if (asked && !shouldShowRequestPermissionRationale(VideosView.PERMISSION)) {
                        toast(tr("Allow Photos and videos for Layby here"))
                        startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName")))
                    } else {
                        Prefs.sp(this).edit().putBoolean("asked_videos", true).apply()
                        requestPermissions(arrayOf(VideosView.PERMISSION), 8)
                    }
                }
            }))
        val nApps = PhoneApps.chosen(this).size
        u.addRow(ex, u.row(u.icon(res = app.layby.R.drawable.ms_apps, bg = 0xFF2E7D32.toInt()), tr("Phone apps on the car"),
            if (nApps == 0) tr("Add any app from your phone as a tile on the car screen") else tr("%1\$s app%2\$s on the car screen", nApps, if (nApps == 1) "" else "s"),
            { startActivity(Intent(this, PhoneAppsActivity::class.java)) }, u.chevron()))
        list.addView(ex)

        // Car screen
        list.addView(u.section(tr("Car screen")))
        val car = u.card()
        val pct = (Prefs.carScale(this) * 100).toInt()
        u.addRow(car, u.row(u.icon(res = app.layby.R.drawable.ms_zoom), tr("Size: %1\$s%%", pct), tr("Applies the next time you connect to the car"), null,
            u.pill("−", PhoneUi.BLUE) { changeScale(-0.1f) }, u.pill("+", PhoneUi.BLUE) { changeScale(0.1f) }))
        val moving = AmbientView.isOn(this)
        u.addRow(car, u.row(u.icon(res = app.layby.R.drawable.ms_landscape, bg = 0xFF2A2F6B.toInt()), tr("Moving background"),
            tr("Soft waves of light behind the car's home screen"), null,
            u.pill(if (moving) tr("On") else tr("Off"), if (moving) PhoneUi.GREEN else PhoneUi.MUTED, filled = moving) {
                AmbientView.setOn(this, !moving); render()
            }))
        u.addRow(car, u.row(u.icon(res = app.layby.R.drawable.ms_order), tr("Car screen tiles"), tr("Put the tiles in your order, hide the ones you don't use"),
            { startActivity(Intent(this, TilesActivity::class.java)) }, u.chevron()))
        u.addRow(car, u.row(u.icon(res = app.layby.R.drawable.ms_clear), tr("Clear “Continue watching”"), null, {
            WatchStore.all(this).forEach { WatchStore.remove(this, it.platform) }; toast(tr("Cleared"))
        }))
        list.addView(car)
        // Help
        list.addView(u.section(tr("Just for fun")))
        val fun_ = u.card()
        // The cockpit runs on the car: here you only choose its look (the car shows it when it's open there).
        u.addRow(fun_, u.row(u.icon(res = app.layby.R.drawable.ms_rocket, bg = 0xFF5A1050.toInt()), tr("Cockpit look"),
            tr("%1\$s · speed, G-force, weather and more on the car screen. Tap to choose; open it on the car with the Cockpit tile.", CockpitLooks.chosenName(this)),
            { pickCockpit() }, u.chevron()))
        u.addRow(fun_, u.row(u.icon(res = app.layby.R.drawable.ms_games, bg = 0xFF1F3FA8.toInt()), tr("Games · phone as controller"),
            tr("Layby Grand Prix, Burraco, Briscola, the retro console and more on the car screen, played with this phone. Parked only."),
            { startActivity(Intent(this, ControllerActivity::class.java)) }, u.chevron()))
        u.addRow(fun_, u.row(u.icon(res = app.layby.R.drawable.ic_handheld, bg = 0xFF4B2A8A.toInt()), tr("Retro console"),
            tr("Your own NES, Game Boy and GBA games."),
            { startActivity(Intent(this, RetroLibraryActivity::class.java)) }, u.chevron()))
        list.addView(fun_)
        list.addView(u.section(tr("Help")))
        val help = u.card()
        u.addRow(help, u.row(u.icon(res = app.layby.R.drawable.ms_link, bg = PhoneUi.ACCENT), tr("Send links to the car"),
            tr("In YouTube, a browser or any app, tap Share › Layby: the video opens on the car screen"), null))
        u.addRow(help, u.row(u.icon(res = app.layby.R.drawable.ms_shield), tr("Help & settings"),
            tr("Premium, music on the car, language, updates, advanced settings, questions and answers"), { startActivity(Intent(this, HelpActivity::class.java)) }, u.chevron()))
        list.addView(help)
        list.addView(u.note(tr("In the car, the picture is hidden while the car is moving; sound keeps playing.")))
    }

    /** Once, after the update that added statistics: say what's collected, with a way to turn it off. */
    private fun showStatsNoticeOnce() {
        if (Stats.noticeShown(this) || Sites.isFirstRun(this)) return
        AlertDialog.Builder(this)
            .setTitle(tr("Anonymous usage statistics"))
            .setMessage(tr("To see which features are used and fix what breaks, Layby now sends anonymous statistics: ") +
                tr("which features and built-in services are opened, how long it's used on the car, crashes, and the app, ") +
                tr("Android and phone version.\n\nNever sent: web addresses, what you watch, playlists, sign-ins, what you type, ") +
                tr("or your location. You can change this any time in Help & settings."))
            .setCancelable(false)
            .setPositiveButton("OK") { _, _ -> Stats.setNoticeShown(this); Stats.daily(this) }
            .setNegativeButton(tr("Turn off")) { _, _ -> Stats.setOn(this, false); Stats.setNoticeShown(this) }
            .setNeutralButton(tr("Details")) { _, _ -> openLink("https://github.com/macchinina/layby/blob/main/docs/PRIVACY.md"); }
            .show()
    }

    private fun openLink(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) } catch (e: Exception) { toast(tr("Open %1\$s in your browser", url)) }
    }

    private fun openOnPhone(s: Site) {
        startActivity(
            Intent(this, PhoneWebActivity::class.java)
                .putExtra("url", s.url).putExtra("desktop", s.desktop).putExtra("name", s.name)
        )
    }

    private fun changeScale(delta: Float) {
        Prefs.setCarScale(this, Prefs.carScale(this) + delta)
        render()
    }

    private fun text(t: String, size: Float) = TextView(this).apply { text = t; textSize = size; setPadding(0, dp(4), 0, dp(4)) }
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
