package app.layby

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.addCallback
import android.view.View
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
    companion object {
        private const val KOFI = "https://ko-fi.com/macchinina"
        /** On the update notification: install straight away (AaInstall, as if from Google Play). */
        const val EXTRA_INSTALL_UPDATE = "install_update"
    }
    private lateinit var list: LinearLayout
    private var pad: LaunchpadView? = null
    private var padScroll: ScrollView? = null
    private var settingsScroll: ScrollView? = null
    /** 5.0: Explore and Library, between Home (the launchpad) and Settings. */
    private var exploreScroll: ScrollView? = null
    private var libraryScroll: ScrollView? = null
    private var exploreList: LinearLayout? = null
    private var libraryList: LinearLayout? = null
    private var tabs: PhoneTabs? = null
    /** 0 Home · 1 Explore · 2 Library · 3 Settings. */
    private var tab = 0
    private var nav: LinearLayout? = null
    private var onPad = false
    private lateinit var ui: PhoneUi
    private var carUi: CarUi? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AaInstall.reportResult(this)
        CrashLog.install(this)
        AdBlock.init(this)
        Vpn.init(this)
        if (isOnCarDisplay()) { showCarScreen(); return }
        title = tr("Layby")
        window.decorView.post { CrashLog.showIfAny(this) }
        // Allow the "source about to expire" alerts, and start the background checks.
        // 5.0: asked in the welcome steps instead; only installs that never saw them are still asked here.
        if (Build.VERSION.SDK_INT >= 33 && !Prefs.sp(this).getBoolean(WelcomeActivity.NOTIFY_SEEN, false) && !WelcomeActivity.shouldShow(this)) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)
        app.layby.tv.TvHealthWorker.schedule(this)
        ui = PhoneUi(this)
        buildTabs()
        // 6.0: the popcorn opening at every start (not when the welcome opens: it has its own popcorn)
        if (savedInstanceState == null && !WelcomeActivity.shouldShow(this)) LaunchSplash.show(this)
    }

    /** Two tabs: Launchpad (the phone as the car's remote) and Settings (everything that was here before). */
    private fun buildTabs() {
        supportActionBar?.hide()
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(40)) }
        val settings = ScrollView(this).apply { setBackgroundColor(PhoneUi.BG); addView(list) }
        val lp = LaunchpadView(this)
        val lps = ScrollView(this).apply { addView(lp) }
        pad = lp; padScroll = lps; settingsScroll = settings
        fun tabList() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(40)) }
        exploreList = tabList(); libraryList = tabList()
        exploreScroll = ScrollView(this).apply { setBackgroundColor(PhoneUi.BG); addView(exploreList) }
        libraryScroll = ScrollView(this).apply { setBackgroundColor(PhoneUi.BG); addView(libraryList) }
        tabs = PhoneTabs(this, ui) { renderTab() }
        val content = android.widget.FrameLayout(this).apply {
            addView(lps, android.widget.FrameLayout.LayoutParams(-1, -1))
            addView(exploreScroll, android.widget.FrameLayout.LayoutParams(-1, -1))
            addView(libraryScroll, android.widget.FrameLayout.LayoutParams(-1, -1))
            addView(settings, android.widget.FrameLayout.LayoutParams(-1, -1))
        }
        val bar = LinearLayout(this)
        nav = bar
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(buildInstallerBanner().also { banner = it }, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(bar, LinearLayout.LayoutParams(-1, ui.dp(60)))
        })
        lp.onState = { connected, driving ->
            // While driving there are no tabs: settings wait until you park, and the launchpad stays in front.
            bar.visibility = if (driving) android.view.View.GONE else android.view.View.VISIBLE
            if (driving && !onPad) showTab(true)
            if (connected && !driving && !userPicked) showTab(true)
            styleNav(); refreshInstallerBanner()
        }
        // Someone who just updated from 4.x (no car connected) first sees Explore, with the "what's new" card.
        if (CarController.ui == null && !intent.getBooleanExtra("launchpad", false) && Prefs.sp(this).getBoolean(app.layby.core.Migrate5.WHATS_NEW, false)) showTabN(1)
        else showTab(CarController.ui != null || intent.getBooleanExtra("launchpad", false))
        intent.getIntExtra("tab", -1).takeIf { it in 0..3 }?.let { showTabN(it) } // a tab to open on (guide pictures, links)
        installFromNotification(intent)
    }

    private fun renderTab() {
        when (tab) { 1 -> exploreList?.let { tabs?.explore(it) }; 2 -> libraryList?.let { tabs?.library(it) } }
    }

    private var userPicked = false

    /**
     * Hidden only when the user taps "It works, hide": per installer and (6.0) per version, so it comes back after an
     * update that left Layby installed the wrong way (Android Auto then hides it again).
     */
    private fun installerHideKey() = "installer_warn_hidden_" + (Diagnostics.installer(this) ?: "none") + "_" + Updates.current(this)

    /** The update notification's tap: install the new version at once, the way Android Auto expects. Once per tap. */
    private fun installFromNotification(i: Intent?) {
        if (i?.getBooleanExtra(EXTRA_INSTALL_UPDATE, false) != true) return
        i.removeExtra(EXTRA_INSTALL_UPDATE)
        if (i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return // reopened from Recents: not a new tap
        if (Updates.available(this) != null) AaInstall.startUpdate(this)
    }

    private fun installerWarning() = !XposedState.active() && !Diagnostics.installerLooksOk(Diagnostics.installer(this)) &&
        !getSharedPreferences("ui", MODE_PRIVATE).getBoolean(installerHideKey(), false)

    private fun allTexts(v: View): List<TextView> = when (v) {
        is TextView -> listOf(v)
        is ViewGroup -> (0 until v.childCount).flatMap { allTexts(v.getChildAt(it)) }
        else -> emptyList()
    }

    private var banner: LinearLayout? = null

    /** The same warning, short, above both tabs: many people never open Settings. Hidden while driving and on
     *  the Settings tab (the full card is there). */
    private fun refreshInstallerBanner() {
        val b = banner ?: return
        val show = installerWarning() && onPad && !(CarController.ui != null && CarController.isDriving)
        b.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun buildInstallerBanner(): LinearLayout = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(0xFF3A2A06.toInt())
        setPadding(ui.dp(16), ui.dp(10), ui.dp(12), ui.dp(10))
        addView(TextView(this@MainActivity).apply {
            text = "⚠️  " + tr("Android Auto is hiding Layby"); textSize = 14f
            setTextColor(0xFFFFE08A.toInt()); setTypeface(typeface, android.graphics.Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(ui.pill(tr("How to fix"), PhoneUi.GREEN, filled = true) { userPicked = true; showTab(false); settingsScroll?.scrollTo(0, 0) })
        setOnClickListener { userPicked = true; showTab(false); settingsScroll?.scrollTo(0, 0) }
    }

    /** On the Settings tab the launchpad doesn't tick: this checks once a second whether the car started moving. */
    private val drivingWatch = object : Runnable {
        override fun run() {
            if (!onPad && CarController.ui != null && CarController.isDriving) { showTab(true); pad?.refresh() }
            else window.decorView.postDelayed(this, 1000)
        }
    }

    /** Home from the games list: back to the Launchpad tab. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent); setIntent(intent)
        if (intent.getBooleanExtra("launchpad", false)) showTab(true)
        installFromNotification(intent)
    }

    private fun showTab(launchpad: Boolean) = showTabN(if (launchpad) 0 else 3)

    private fun showTabN(n: Int) {
        tab = n
        val launchpad = n == 0
        onPad = launchpad
        padScroll?.visibility = if (n == 0) android.view.View.VISIBLE else android.view.View.GONE
        exploreScroll?.visibility = if (n == 1) android.view.View.VISIBLE else android.view.View.GONE
        libraryScroll?.visibility = if (n == 2) android.view.View.VISIBLE else android.view.View.GONE
        settingsScroll?.visibility = if (n == 3) android.view.View.VISIBLE else android.view.View.GONE
        if (launchpad) pad?.start() else pad?.stop()
        renderTab()
        refreshInstallerBanner()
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
            addView(TextView(this@MainActivity).apply { text = label; textSize = 12f; setTextColor(c); gravity = Gravity.CENTER; ui.fit(this, 8) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            contentDescription = label
            setOnClickListener { userPicked = true; go() }
        }
        bar.addView(item(tr("Home"), R.drawable.ms_tiles, tab == 0) { showTabN(0) }, LinearLayout.LayoutParams(0, -1, 1f))
        bar.addView(item(tr("Explore"), R.drawable.ms_web, tab == 1) { showTabN(1) }, LinearLayout.LayoutParams(0, -1, 1f))
        bar.addView(item(tr("Library"), R.drawable.ms_favorite, tab == 2) { showTabN(2) }, LinearLayout.LayoutParams(0, -1, 1f))
        bar.addView(item(tr("Settings"), R.drawable.ms_edit, tab == 3) { showTabN(3) }, LinearLayout.LayoutParams(0, -1, 1f))
    }

    /** The cockpit's look: grouped like on the car; the car's cockpit switches to it at once if it's open. */
    /** The team radio messages: tap one to play it on the car. */
    @Deprecated("Android's installer answers here")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == AaInstall.REQ_INSTALL) { AaInstall.onInstallerResult(this, resultCode); render() }
    }

    override fun onResume() {
        super.onResume()
        if (::ui.isInitialized) renderTab() // favourites or history may have changed
        // First time: the welcome and set-up wizard (it marks the first run as done, even if skipped).
        // Back from "allow installing apps" with the Android Auto fix still to do: the fix carries on and the guide
        // waits, so it doesn't open behind the reinstall; it opens when Layby comes back reinstalled.
        val fixPending = getSharedPreferences("ui", MODE_PRIVATE).getString("aa_pending", null) != null
        if (carUi == null && installCheckFirst()) Unit // the wizard follows when this is closed
        else if (carUi == null && !fixPending && WelcomeActivity.shouldShow(this)) startActivity(Intent(this, WelcomeActivity::class.java))
        else if (carUi == null && Sites.isFirstRun(this)) Sites.save(this, Sites.load(this))
        if (carUi == null) AaInstall.resumePending(this)
        if (carUi == null) render()
        if (carUi == null && onPad) pad?.start()
        if (carUi == null && !onPad) { window.decorView.removeCallbacks(drivingWatch); window.decorView.post(drivingWatch) }
        if (carUi == null) { showStatsNoticeOnce(); Stats.daily(this); Stats.flush(this) }
        if (carUi == null) Updates.check(this) { render() } // a quick look on GitHub, at most every 6 hours
        // 6.0: once, without Premium and with more than 3 streaming services, ask which 3 stay free from 1 January.
        if (carUi == null && !fixPending && !Sites.isFirstRun(this) && !WelcomeActivity.shouldShow(this) && Premium.needsFreePick(this))
            startActivity(Intent(this, StreamingPickActivity::class.java))
        else if (carUi == null && !Sites.isFirstRun(this) && !WelcomeActivity.shouldShow(this) && !installerWarning()) Premium.maybeRemind(this)
        if (carUi == null) Referral.refreshDaily(this)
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
        statsNotice?.dismiss(); statsNotice = null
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
        list.addView(u.title(tr("Settings"), tr("Your car, how Layby works on it, and your preferences")))

        // Installed (or updated) without one of the installers: Android Auto then hides Layby. First thing on the
        // page, with the fix right there: Layby reinstalls itself through Android's installer as if from Google Play.
        val inst = Diagnostics.installer(this)
        val hideKey = installerHideKey()
        refreshInstallerBanner()
        if (AaInstall.confirmedCardPending(this)) {
            val card = u.card()
            u.addRow(card, u.row(u.icon(emoji = "🚗"), tr("Layby opened in Android Auto"), tr("The fix worked: Layby is on the car screen."), null))
            u.addRow(card, LinearLayout(this).apply {
                setPadding(u.dp(12), u.dp(4), u.dp(12), u.dp(12))
                addView(u.pill(tr("Done"), PhoneUi.MUTED) { AaInstall.confirmedCardDone(this@MainActivity); render() },
                    LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))
            })
            list.addView(card, u.lp(4))
        }
        if (!installerWarning() && AaInstall.nextStepPending(this)) {
            val card = u.card()
            u.addRow(card, u.row(u.icon(emoji = "✅"), tr("Fixed: one last step in Android Auto"),
                tr("Open Android Auto › Customize launcher and check that Layby is ticked. Then connect the car and open Layby there: this card confirms it once it has opened."), null))
            u.addRow(card, LinearLayout(this).apply {
                setPadding(u.dp(12), u.dp(4), u.dp(12), u.dp(12))
                addView(u.pill(tr("Open Android Auto"), PhoneUi.GREEN, filled = true) { AaInstall.openAndroidAuto(this@MainActivity) },
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = u.dp(8) })
                addView(u.pill(tr("Done"), PhoneUi.MUTED) { AaInstall.nextStepDone(this@MainActivity); render() },
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            })
            // 6.1: the fix isn't enough on every phone: say so here, and show Android Auto's own switch.
            u.addRow(card, LinearLayout(this).apply {
                setPadding(u.dp(12), 0, u.dp(12), u.dp(12))
                addView(u.pill(tr("Not in the car?"), PhoneUi.BLUE) { AaInstall.reportNotVisible(this@MainActivity); AaInstall.showPlanB(this@MainActivity) },
                    LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))
            })
            list.addView(card, u.lp(4))
        }
        if (installerWarning()) {
            val failed = AaInstall.triedAndFailed(this)
            val risk = AaInstall.brandRisk()
            val skipFix = failed || risk == 2 // on these phones the fix is usually ignored: lead with what works
            val card = u.card()
            u.addRow(card, u.row(u.icon(emoji = "⚠️"), tr("Android Auto is hiding Layby"),
                if (!failed && risk != 2 && AaInstall.fixCancelled(this)) tr("Installation cancelled: nothing changed. Tap Fix now to try again.")
                else if (failed) tr("The automatic fix didn't work on this phone: Android kept the old installer. Install Layby with the free AAAI app instead (or AA Enabler, UnknownAuto, KingInstaller): it installs Layby the way Android Auto expects and tells you about updates.")
                else if (risk == 2) tr("On %1\$s phones, Android usually ignores Layby's automatic fix. Fix it with the free Shizuku app instead: Layby reinstalls itself the way Android Auto expects, and nothing is lost. The installer apps below work too.", AaInstall.brandName())
                else tr("Installed by %1\$s, so Layby doesn't show up in the car. Tap Fix now: Layby reinstalls itself the way Android Auto expects. Nothing is lost.",
                    Diagnostics.installerName(inst)) + " " + (if (risk == 1) tr("On some %1\$s phones it doesn't work: then use the free AAAI app.", AaInstall.brandName())
                    else tr("Experimental: it may not work on every phone.")), null))
            (card.getChildAt(card.childCount - 1) as? ViewGroup)?.let { allTexts(it).forEach { t -> t.maxLines = 12 } }
            u.addRow(card, LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(u.dp(12), u.dp(4), u.dp(12), u.dp(12))
                // Phones where "Fix now" is usually ignored lead with Shizuku (Layby reinstalls itself as Google Play).
                addView((if (skipFix) u.pill(tr("Fix with Shizuku"), PhoneUi.GREEN, filled = true) { ShizukuInstall.start(this@MainActivity) }
                    else u.pill(tr("Fix now"), PhoneUi.GREEN, filled = true) { AaInstall.start(this@MainActivity) }).apply {
                    textSize = 15f; setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12))
                }, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))
                if (!skipFix && risk == 1) addView(u.pill(tr("Fix with Shizuku"), PhoneUi.BLUE) { ShizukuInstall.start(this@MainActivity) },
                    LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = u.dp(8) })
                if (skipFix) addView(LinearLayout(this@MainActivity).apply {
                    setPadding(0, u.dp(8), 0, 0)
                    addView(u.pill("AAAI", PhoneUi.BLUE) { openLink(AaInstall.AAAI) },
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = u.dp(8) })
                    addView(u.pill("UnknownAuto", PhoneUi.BLUE) { openLink(AaInstall.UNKNOWN_AUTO) },
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = u.dp(8) })
                    addView(u.pill("KingInstaller", PhoneUi.BLUE) { openLink(AaInstall.KING_INSTALLER) },
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                })
                addView(LinearLayout(this@MainActivity).apply {
                    setPadding(0, u.dp(8), 0, 0)
                    if (skipFix && !(failed && !AaInstall.retryAllowed(this@MainActivity))) addView(u.pill(tr(if (failed) "Try the fix again" else "Try the fix anyway"), PhoneUi.BLUE) { AaInstall.start(this@MainActivity) },
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = u.dp(8) })
                    else addView(u.pill(tr("How to"), PhoneUi.BLUE) { AaInstall.openGuide(this@MainActivity) }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = u.dp(8) })
                    addView(u.pill(tr("It works, hide"), PhoneUi.MUTED) {
                        getSharedPreferences("ui", MODE_PRIVATE).edit().putBoolean(hideKey, true).apply(); render()
                    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                })
            })
            list.addView(card, u.lp(4))
        }

        // Premium (5.0): a slim banner that stays until Premium is on, and its own section below.
        if (!Premium.unlocked(this)) {
            val card = u.card()
            u.addRow(card, u.row(u.icon(res = R.drawable.ms_rocket, bg = PhoneUi.GREEN), tr("Layby Premium"),
                Premium.cardLine(this) + " · " + Premium.shortOffer(this),
                { startActivity(Intent(this, PremiumActivity::class.java)) },
                u.pill(tr("Get it"), PhoneUi.GREEN, filled = true) { startActivity(Intent(this, PremiumActivity::class.java)) }))
            list.addView(card, u.lp(12))
        }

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
                // Downloads it and installs it the way Android Auto expects (as if from Google Play), over this one.
                addView(u.pill(tr("Install"), PhoneUi.GREEN, filled = true) { AaInstall.startUpdate(this@MainActivity) })
            })
            list.addView(card, u.lp(4))
        }

        // ---- Your car (5.0): first, because it changes which screens Layby has ----
        list.addView(u.section(tr("Your car")))
        val yc = u.card()
        val kind = app.layby.core.CarKind.from(Prefs.sp(this).getString(app.layby.core.CarKind.PREF, null))
        u.addRow(yc, u.row(u.icon(res = if (kind.charging) R.drawable.ms_bolt else R.drawable.ms_local_gas, bg = PhoneUi.ACCENT), tr("What do you drive?"),
            when (kind) {
                app.layby.core.CarKind.ELECTRIC -> tr("Electric · charging on the break screen, no fuel prices")
                app.layby.core.CarKind.PLUG_IN -> tr("Plug-in hybrid · charging and fuel prices")
                app.layby.core.CarKind.FUEL -> tr("Petrol, diesel, LPG or CNG · fuel prices, no charging")
                else -> tr("Not set · choose it: Layby shows different screens for electric and fuel cars")
            }, null))
        val kinds = listOf(app.layby.core.CarKind.ELECTRIC to tr("Electric"), app.layby.core.CarKind.PLUG_IN to tr("Plug-in"), app.layby.core.CarKind.FUEL to tr("Fuel"))
        u.addRow(yc, LinearLayout(this).apply {
            setPadding(u.dp(12), u.dp(2), u.dp(12), u.dp(12))
            kinds.forEachIndexed { i, (k, name) ->
                addView(u.pill(name, PhoneUi.BLUE, filled = k == kind) {
                    Prefs.sp(this@MainActivity).edit().putString(app.layby.core.CarKind.PREF, k.id).apply(); render()
                }.apply { textSize = 15f; gravity = Gravity.CENTER; setPadding(u.dp(8), u.dp(12), u.dp(8), u.dp(12)); u.fit(this) },
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (i < kinds.size - 1) rightMargin = u.dp(8) })
            }
        })
        // 5.0: what the car screen shows while driving (music bar, cockpit, clock) and the clock's pieces.
        val dm = app.layby.core.DriveModes.valid(Prefs.sp(this).getString(app.layby.core.DriveModes.PREF, null), Tiles.on(this, "b:spaceship"))
        u.addRow(yc, u.row(u.icon(res = R.drawable.ms_timer, bg = 0xFF263A5E.toInt()), tr("While driving"),
            tr("Shows: %1\$s · music bar, cockpit or clock, with stops ahead, weather and music controls", when (dm) { "home" -> tr("Home"); "cockpit" -> tr("Cockpit"); "clock" -> tr("Clock"); else -> tr("Music") }),
            { startActivity(Intent(this, ClockScreenActivity::class.java)) }, u.chevron()))
        // 6.0 (experimental): an OBD-II adapter for the engine's own readings in the cockpits.
        u.addRow(yc, u.row(u.icon(res = R.drawable.ms_bolt, bg = 0xFF263A5E.toInt()), tr("OBD adapter"),
            Prefs.sp(this).getString(Obd.PREF_NAME, null)?.let { tr("In use: %1\$s", it) } ?: tr("Experimental · engine revs, coolant and battery in the cockpits"),
            { startActivity(Intent(this, ObdActivity::class.java)) }, u.chevron()))
        if (kind.charging) u.addRow(yc, u.row(u.icon(res = R.drawable.ms_bolt), tr("Charging details"),
            tr("Battery size, charging target and price, for the estimates"), { startActivity(Intent(this, PauseActivity::class.java)) }, u.chevron()))
        list.addView(yc)

        // ---- Settings: what changes how Layby works on the car ----
        list.addView(u.section(tr("Settings")))
        val car = u.card()
        val off = Tiles.SECTIONS.count { !Tiles.on(this, it.key) }
        u.addRow(car, u.row(u.icon(res = R.drawable.ms_order, bg = PhoneUi.ACCENT), tr("Sections"),
            if (off == 0) tr("Choose what Layby shows: Live TV, games, sport and more") else tr("%1\$s turned off · tap to change", off),
            { startActivity(Intent(this, SectionsActivity::class.java)) }, u.chevron()))
        u.addRow(car, u.row(u.icon(res = R.drawable.ms_order), tr("Car screen tiles"), tr("Put the tiles in your order, hide the ones you don't use"),
            { startActivity(Intent(this, TilesActivity::class.java)) }, u.chevron()))
        u.addRow(car, u.row(u.icon(res = R.drawable.ms_apps), tr("Permissions"), tr("Location, car data, phone videos and more, one at a time"),
            { startActivity(Intent(this, WelcomeActivity::class.java).putExtra(WelcomeActivity.EXTRA_PAGE, WelcomeActivity.P_PERMS)) }, u.chevron()))
        u.addRow(car, u.row(u.icon(res = R.drawable.ms_apps), tr("Notifications"), tr("Which ones Layby sends"),
            { startActivity(Intent(this, WelcomeActivity::class.java).putExtra(WelcomeActivity.EXTRA_PAGE, WelcomeActivity.P_NOTIFY)) }, u.chevron()))
        val lyricsOn = NowPlaying.hasAccess(this)
        u.addRow(car, u.row(u.icon(res = R.drawable.ms_lyrics, bg = 0xFF1DB954.toInt()), tr("Music on the car"),
            if (lyricsOn) tr("On · follows what Spotify, YouTube Music or Amazon Music plays") else tr("Tap to allow “notification access”, so Layby can follow what Spotify, YouTube Music or Amazon Music plays"),
            { if (!NowPlaying.openAccessSettings(this)) toast(tr("Open Settings › Notifications › Notification access")) },
            u.pill(if (lyricsOn) tr("On") else tr("Off"), if (lyricsOn) PhoneUi.GREEN else PhoneUi.MUTED, filled = lyricsOn) {
                if (!NowPlaying.openAccessSettings(this)) toast(tr("Open Settings › Notifications › Notification access"))
            }))
        val mc = LaybyMediaService.enabled(this)
        u.addRow(car, u.row(u.icon(res = R.drawable.ic_fill), tr("Layby in Android Auto's media list"),
            tr("Radio, podcasts and your music in Android Auto's own media screen, also while driving, and what plays in Layby on the media card next to Waze or Maps. Reconnect the car after switching."), null,
            u.pill(if (mc) tr("On") else tr("Off"), if (mc) PhoneUi.GREEN else PhoneUi.MUTED, filled = mc) { LaybyMediaService.setEnabled(this, !mc); render() }))
        list.addView(car)

        list.addView(u.section(tr("Car screen")))
        val scr = u.card()
        val pct = (Prefs.carScale(this) * 100).toInt()
        u.addRow(scr, u.row(u.icon(res = R.drawable.ms_zoom), tr("Size: %1\$s%%", pct), tr("Applies the next time you connect to the car"), null,
            u.pill("−", PhoneUi.BLUE) { changeScale(-0.1f) }, u.pill("+", PhoneUi.BLUE) { changeScale(0.1f) }))
        val mg = Prefs.carMargins(this)
        u.addRow(scr, u.row(u.icon(res = R.drawable.ms_screen), tr("Car screen margins"),
            if (mg.all { it == 0 }) tr("If Android Auto covers part of Layby, move it inward") else tr("Left %1\$s · top %2\$s · right %3\$s · bottom %4\$s", mg[0], mg[1], mg[2], mg[3]),
            { pickMargins() }, u.chevron()))
        u.addRow(scr, u.row(u.icon(res = R.drawable.ic_touchpad), tr("Touchpad"),
            tr("Move a pointer on the car screen with this phone, when parked. Handy on cars with a knob."),
            { startActivity(android.content.Intent(this, TouchpadActivity::class.java)) }, u.chevron()))
        val vf = Prefs.sp(this).getBoolean("video_fill", true)
        u.addRow(scr, u.row(u.icon(res = R.drawable.ic_fill), tr("Videos fill the screen"),
            tr("When a programme starts, it takes the whole car screen. ✕ or Back brings the buttons back."), null,
            u.pill(if (vf) tr("On") else tr("Off"), if (vf) PhoneUi.GREEN else PhoneUi.MUTED, filled = vf) { Prefs.sp(this).edit().putBoolean("video_fill", !vf).apply(); render() }))
        val next = Prefs.sp(this).getString("skip_mode", "seek") == "next"
        u.addRow(scr, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF5E35B1.toInt()), tr("Next/previous buttons in videos"),
            tr("The steering wheel's skip buttons on YouTube: jump 30 seconds, or go to the next video. Other sites always jump."), null,
            u.pill(if (next) tr("Next video") else tr("Jump 30 s"), PhoneUi.BLUE, filled = true) {
                Prefs.sp(this).edit().putString("skip_mode", if (next) "seek" else "next").apply(); render()
            }))
        u.addRow(scr, u.row(u.icon(res = SideButton.icon(this)), tr("Second side button"), SideButton.label(this), {
            val ch = SideButton.choices(this); val cur = SideButton.get(this)
            android.app.AlertDialog.Builder(this).setTitle(tr("Second side button"))
                .setSingleChoiceItems(ch.map { it.second }.toTypedArray(), ch.indexOfFirst { it.first == cur }) { d, i -> SideButton.set(this, ch[i].first); d.dismiss(); render() }
                .setNegativeButton(tr("Cancel"), null).show()
        }, u.chevron()))
        val nm = Night.mode(this)
        u.addRow(scr, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF1A237E.toInt()), tr("Night mode on the car"),
            when (nm) { Night.NIGHT -> tr("Always night colours"); Night.DAY -> tr("Always day colours")
                else -> tr("Automatic · follows the car (its lights), else sunset where you are") },
            { Night.setMode(this, (nm + 1) % 3); render() },
            u.pill(when (nm) { Night.NIGHT -> tr("Night"); Night.DAY -> tr("Day"); else -> tr("Auto") }, PhoneUi.BLUE, filled = true) { Night.setMode(this, (nm + 1) % 3); render() }))
        val br = Night.brightness(this)
        val brName = when (br) { 0 -> tr("Dimmer"); 1 -> tr("Normal"); 2 -> tr("Brighter"); else -> tr("Not dimmed") }
        u.addRow(scr, u.row(u.icon(emoji = "🔆"), tr("Brightness at night"),
            tr("How much Layby's own screens dim when the car is in night mode (garages and carports too)"), { Night.setBrightness(this, (br + 1) % 4); render() },
            u.pill(brName, PhoneUi.BLUE, filled = true) { Night.setBrightness(this, (br + 1) % 4); render() }))
        val tb = Prefs.sp(this).getBoolean("turn_banner", true)
        u.addRow(scr, u.row(u.icon(emoji = "↱"), tr("Next turn on the car screen"),
            tr("While you drive, the next turn of Google Maps or Waze at the top of Layby's screen. Needs notification access."),
            { Prefs.sp(this).edit().putBoolean("turn_banner", !tb).apply(); render() },
            u.pill(if (tb) tr("On") else tr("Off"), if (tb) PhoneUi.GREEN else PhoneUi.MUTED, filled = tb) {
                Prefs.sp(this).edit().putBoolean("turn_banner", !tb).apply(); render()
            }))
        val claim = Prefs.sp(this).getBoolean("cluster_claim", false)
        val cl = Cluster.wanted(this)
        u.addRow(scr, u.row(u.icon(res = R.drawable.ms_rocket, bg = if (Cluster.active) PhoneUi.GREEN else 0xFF37474F.toInt()), tr("Screen behind the steering wheel"),
            if (!cl) tr("Off: Google Maps keeps the screen behind the wheel and its turn messages while Layby is open.") +
                (if (Cluster.pending) " " + tr("Changes the next time you connect.") else "")
            else (if (Cluster.active) tr("Shown on the car now.") + " " else "") +
                tr("Layby shows what plays there, on cars that offer it. While Layby is open, Google Maps leaves that screen.") +
                (if (Cluster.pending) " " + tr("Changes the next time you connect.") else ""),
            { Cluster.setWanted(this, !cl); render() },
            u.pill(if (cl) tr("On") else tr("Off"), if (cl) PhoneUi.GREEN else PhoneUi.MUTED, filled = cl) { Cluster.setWanted(this, !cl); render() }))
        if (cl) u.addRow(scr, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF37474F.toInt()), tr("Ask the car"),
            tr("If nothing appears behind the wheel: the car then treats Layby as the navigation app, which stops a Google Maps route.") + " " +
                tr("On some phones it makes web pages black on the car: if that happens, turn it off."),
            null,
            u.pill(if (claim) tr("Ask the car: on") else tr("Ask the car: off"), if (claim) PhoneUi.GREEN else PhoneUi.MUTED, filled = claim) {
                Prefs.sp(this).edit().putBoolean("cluster_claim", !claim).apply(); render()
            }))
        list.addView(scr)

        // ---- Preferences: how Layby looks and talks to you ----
        list.addView(u.section(tr("Preferences")))
        val pref = u.card()
        val langName = L10n.LANGUAGES[L10n.chosen(this)].takeUnless { it.isNullOrEmpty() } ?: tr("Phone's language")
        u.addRow(pref, u.row(u.icon(res = R.drawable.ms_web, bg = 0xFF3949AB.toInt()), tr("Language"), langName, { chooseLanguage() }, u.chevron()))
        val miles = Prefs.miles(this)
        u.addRow(pref, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF283593.toInt()), tr("Speed and distances"), if (miles) "mph · miles" else "km/h · km",
            { Prefs.setMiles(this, !miles); render() },
            u.pill(if (miles) "mph" else "km/h", PhoneUi.BLUE, filled = true) { Prefs.setMiles(this, !miles); render() }))
        val moving = AmbientView.isOn(this)
        u.addRow(pref, u.row(u.icon(res = R.drawable.ms_landscape, bg = 0xFF2A2F6B.toInt()), tr("Moving background"),
            tr("Soft waves of light behind the car's home screen"), null,
            u.pill(if (moving) tr("On") else tr("Off"), if (moving) PhoneUi.GREEN else PhoneUi.MUTED, filled = moving) { AmbientView.setOn(this, !moving); render() }))
        val hap = Haptics.on(this)
        u.addRow(pref, u.row(u.icon(emoji = "📳"), tr("Vibration on the phone"),
            tr("A short tick when you press a button for the car or play a game"), null,
            u.pill(if (hap) tr("On") else tr("Off"), if (hap) PhoneUi.GREEN else PhoneUi.MUTED, filled = hap) { Haptics.set(this, !hap); if (!hap) Haptics.tap(this); render() }))
        val mus = Games.musicOn(this)
        u.addRow(pref, u.row(u.icon(emoji = "🎵"), tr("Music in games"),
            tr("Music and race commentary while you play"), null,
            u.pill(if (mus) tr("On") else tr("Off"), if (mus) PhoneUi.GREEN else PhoneUi.MUTED, filled = mus) { Games.setMusic(this, !mus); render() }))
        val cov = Radio.coversOn(this)
        u.addRow(pref, u.row(u.icon(res = R.drawable.ms_radio), tr("Radio covers"),
            tr("The album cover of the song on the radio, found by its title on Apple's iTunes"), null,
            u.pill(if (cov) tr("On") else tr("Off"), if (cov) PhoneUi.GREEN else PhoneUi.MUTED, filled = cov) { Radio.setCovers(this, !cov); render() }))
        val beta = Updates.beta(this)
        if (Updates.fromStore(this)) u.addRow(pref, u.row(u.icon(res = R.drawable.ms_update, bg = 0xFF8E44AD.toInt()), tr("Updates"),
            tr("Updates come from the app you installed Layby with")))
        else u.addRow(pref, u.row(u.icon(res = R.drawable.ms_update, bg = 0xFF8E44AD.toInt()), tr("Beta versions"),
            if (beta) tr("On · you get test versions first. They can have bugs: report them with “Report a problem”.") else tr("Off · you only get finished versions"), null,
            u.pill(if (beta) tr("On") else tr("Off"), if (beta) PhoneUi.GREEN else PhoneUi.MUTED, filled = beta) {
                Updates.setBeta(this, !beta)
                Updates.check(this, force = true) { toast(tr("Layby %1\$s is available", it.version)) }
                render()
            }))
        val stats = Stats.isOn(this)
        u.addRow(pref, u.row(u.icon(res = R.drawable.ms_shield, bg = 0xFF455A64.toInt()), tr("Anonymous usage statistics"),
            if (stats) tr("On · which features and built-in services are used, car sessions, crashes, versions. No web addresses, titles, sign-ins or location.") else tr("Off · nothing is sent"), null,
            u.pill(if (stats) tr("On") else tr("Off"), if (stats) PhoneUi.GREEN else PhoneUi.MUTED, filled = stats) { Stats.setOn(this, !stats); Stats.setNoticeShown(this); render() }))
        if (Tiles.on(this, "x:continue") && Tiles.on(this, "x:streaming")) u.addRow(pref, u.row(u.icon(res = R.drawable.ms_clear), tr("Clear “Continue watching”"), null, {
            WatchStore.clear(this); toast(tr("Cleared"))
        }))
        list.addView(pref)

        // ---- Premium: its own clear place ----
        list.addView(u.section(tr("Layby Premium")))
        val pr = u.card()
        if (Premium.unlocked(this)) u.addRow(pr, u.row(u.icon(res = R.drawable.ms_rocket, bg = PhoneUi.GREEN), tr("Premium is on"), tr("Thank you! Games, every cockpit, lyrics and music videos are unlocked."), null))
        else {
            u.addRow(pr, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF5A1050.toInt()), tr("Unlock Premium"),
                tr("All games, every cockpit look, lyrics and music videos. Layby itself stays free."), null))
            u.addRow(pr, LinearLayout(this).apply {
                setPadding(u.dp(12), u.dp(2), u.dp(12), u.dp(12))
                addView(u.pill((Premium.monthPrice(this@MainActivity)?.let { tr("Buy · from %1\$s a month", it) } ?: tr("Buy · €5 once")), PhoneUi.GREEN, filled = true) { startActivity(Intent(this@MainActivity, PremiumActivity::class.java)) },
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = u.dp(8) })
                addView(u.pill(tr("Free: invite 2 friends"), PhoneUi.BLUE) { startActivity(Intent(this@MainActivity, PremiumActivity::class.java)) },
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            })
        }
        // Premium for good needs no code; a timed plan keeps the row, to add more time with a new code.
        if (!Premium.forever(this)) u.addRow(pr, u.row(u.icon(res = R.drawable.ms_rocket), tr("I have a code"), tr("Enter a Premium or invite code"),
            { startActivity(Intent(this, PremiumActivity::class.java)) }, u.chevron()))
        list.addView(pr)

        // ---- Backup and export ----
        list.addView(u.section(tr("Backup and export")))
        val bk = u.card()
        u.addRow(bk, u.row(u.icon(res = R.drawable.ms_folder, bg = PhoneUi.GREEN), tr("Export everything"),
            tr("Settings, services, tiles, teams, TV sources, the podcasts you follow and where you stopped, retro games and their saves, game progress and records, in one file. Sign-ins aren't included; on another phone, pick your music and photo folders again."), null,
            u.pill(tr("Export"), PhoneUi.GREEN, filled = true) { saveBackup.launch("Layby-backup.zip") }))
        u.addRow(bk, u.row(u.icon(res = R.drawable.ms_folder), tr("Restore a backup"), tr("From a backup file. Layby restarts afterwards."),
            { openBackup.launch(arrayOf("application/zip", "application/octet-stream")) }, u.chevron()))
        u.addRow(bk, u.row(u.icon(res = R.drawable.ms_link), tr("Send to Layby Web"), tr("Your stations, podcasts and playlists to a car without Android Auto, with the code it shows"),
            { startActivity(android.content.Intent(this, PairSendActivity::class.java)) }, u.chevron()))
        list.addView(bk)
        // 6.0: the file holds the TV sources as they are, Xtream username and password included.
        list.addView(u.note(tr("The backup file includes your Live TV sources with their usernames and passwords: keep it somewhere safe and don't share it.")))

        // ---- Help ----
        list.addView(u.section(tr("Help")))
        val help = u.card()
        u.addRow(help, u.row(u.icon(res = R.drawable.ms_list, bg = PhoneUi.ACCENT), tr("Questions and answers"), tr("Installing, the car screen, sound, Premium"),
            { startActivity(Intent(this, HelpActivity::class.java).putExtra("faq", true)) }, u.chevron()))
        u.addRow(help, u.row(u.icon(res = R.drawable.ms_web, bg = PhoneUi.BLUE), tr("Report a problem"),
            tr("Opens a GitHub issue with your Layby version, phone, Android and browser details filled in. Add what happened and a screenshot."),
            { openLink(Diagnostics.reportUrl(this)) }, u.chevron()))
        val red = SetupCheck.items(this, null).count { it.ok == false }
        u.addRow(help, u.row(u.icon(res = R.drawable.ms_list, bg = if (red > 0) PhoneUi.RED else 0xFF455A64.toInt()), tr("Advanced"),
            if (red > 0) tr("%1\$s things to fix in the setup check · fix for Android Auto, VPN, sound sync, ad blocking, diagnostics", red.toString())
            else tr("Setup check, fix for Android Auto, VPN, sound sync, ad blocking, simple controls, diagnostics"),
            { startActivity(Intent(this, HelpActivity::class.java).putExtra("advanced", true)) }, u.chevron()))
        list.addView(help)

        // ---- About ----
        list.addView(u.section(tr("About")))
        val about = u.card()
        u.addRow(about, u.row(u.icon(res = R.drawable.ms_favorite, bg = 0xFFFF5E5B.toInt()), tr("Free, no ads"),
            tr("If you'd like to say thanks, you can buy me a coffee."), { openLink(KOFI) }, u.pill(tr("Buy me a coffee"), PhoneUi.ACCENT, filled = true) { openLink(KOFI) }))
        u.addRow(about, u.row(u.icon(res = R.drawable.ms_web), tr("Privacy details"), tr("Exactly what is and isn't collected"),
            { openLink("https://github.com/macchinina/layby/blob/main/docs/PRIVACY.md") }, u.chevron()))
        u.addRow(about, u.row(u.icon(res = R.drawable.ms_order), tr("All versions"), tr("Release notes and downloads on GitHub"),
            { openLink(Updates.ALL_PAGE) }, u.chevron()))
        list.addView(about)
        list.addView(u.note(tr("Layby %1\$s · Android %2\$s · %3\$s %4\$s", Updates.current(this), Build.VERSION.RELEASE, Build.MANUFACTURER, Build.MODEL)))
        list.addView(u.note(tr("In the car, the picture is hidden while the car is moving; sound keeps playing.")))
    }

    private val saveBackup = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) { toast(tr("Saving the backup…")); Backup.exportAll(this, uri) { ok -> toast(if (ok) tr("Backup saved") else tr("Couldn't save the backup")) } }
    }
    private val openBackup = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) AlertDialog.Builder(this).setTitle(tr("Restore these settings?"))
            .setMessage(tr("Your current settings are replaced by the ones in the file, and its games and saves are added. Sign-ins stay as they are."))
            .setPositiveButton(tr("Restore")) { _, _ ->
                toast(tr("Restoring…"))
                Backup.importAll(this, uri) { ok ->
                    if (ok) { toast(tr("Restored. Layby is restarting…")); window.decorView.postDelayed({ Backup.restart(this) }, 600) }
                    else toast(tr("That file isn't a Layby backup"))
                }
            }.setNegativeButton(tr("Cancel"), null).show()
    }

    private fun chooseLanguage() {
        val codes = L10n.LANGUAGES.keys.toList()
        val names = codes.map { L10n.LANGUAGES[it].takeUnless { n -> n.isNullOrEmpty() } ?: tr("Phone's language") }.toTypedArray()
        AlertDialog.Builder(this).setTitle(tr("Language"))
            .setSingleChoiceItems(names, codes.indexOf(L10n.chosen(this))) { d, i ->
                d.dismiss()
                if (codes[i] == L10n.chosen(this)) return@setSingleChoiceItems
                L10n.set(this, codes[i])
                toast(tr("Restarting Layby…"))
                Backup.restart(this)
            }.setNegativeButton(tr("Cancel"), null).show()
    }

    /**
     * After an update (or any start) with Layby installed in a way Android Auto hides: the first thing on screen,
     * before the set-up guide, once per version.
     */
    private fun installCheckFirst(): Boolean {
        if (!installerWarning()) return false
        val sp = getSharedPreferences("ui", MODE_PRIVATE)
        val v = Updates.current(this)
        if (sp.getString("install_warned_version", null) == v) return false
        sp.edit().putString("install_warned_version", v).apply()
        val risk = AaInstall.brandRisk()
        var fixing = false
        AlertDialog.Builder(this).setTitle(tr("Android Auto is hiding Layby"))
            .setMessage(tr("This version was installed in a way Android Auto doesn't accept, so Layby won't show up in the car. Fix it now: Layby reinstalls itself the way Android Auto expects, and nothing is lost."))
            .setPositiveButton(if (risk == 2) tr("Fix with Shizuku") else tr("Fix now")) { _, _ -> fixing = true; if (risk == 2) ShizukuInstall.start(this) else AaInstall.start(this) }
            .setNeutralButton(tr("See the options")) { _, _ -> showTab(false); settingsScroll?.scrollTo(0, 0) }
            .setNegativeButton(tr("Later"), null)
            // After Fix the guide waits: Layby reinstalls itself and opens again, and the guide then starts.
            .setOnDismissListener { if (!fixing && WelcomeActivity.shouldShow(this)) startActivity(Intent(this, WelcomeActivity::class.java)) }
            .show()
        return true
    }

    /** Once, after the update that added statistics: say what's collected, with a way to turn it off. */
    private var statsNotice: AlertDialog? = null

    private fun showStatsNoticeOnce() {
        if (Stats.noticeShown(this) || Sites.isFirstRun(this)) return
        // 6.1 (stress test): onResume can run again while it's still open (a permission prompt on top, rotation):
        // one notice at a time, and closed with the screen instead of leaking its window.
        if (statsNotice?.isShowing == true || isFinishing || isDestroyed) return
        statsNotice = AlertDialog.Builder(this)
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

    /** Four sliders, applied live on the car while you move them. */
    private fun pickMargins() {
        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((20 * d).toInt(), (8 * d).toInt(), (20 * d).toInt(), 0) }
        val names = listOf(tr("Left"), tr("Top"), tr("Right"), tr("Bottom"))
        val now = Prefs.carMargins(this)
        names.forEachIndexed { i, n ->
            val label = android.widget.TextView(this).apply { textSize = 15f; text = "$n: ${now[i]}" }
            box.addView(label)
            box.addView(android.widget.SeekBar(this).apply {
                max = 160; progress = now[i]
                setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: android.widget.SeekBar, p: Int, user: Boolean) {
                        if (!user) return
                        label.text = "$n: $p"; Prefs.setCarMargin(this@MainActivity, i, p); CarController.refreshMargins()
                    }
                    override fun onStartTrackingTouch(sb: android.widget.SeekBar) {}
                    override fun onStopTrackingTouch(sb: android.widget.SeekBar) {}
                })
            })
        }
        android.app.AlertDialog.Builder(this).setTitle(tr("Car screen margins"))
            .setMessage(tr("Use this only if Android Auto's own buttons cover part of Layby. You can watch the car screen while you move the sliders."))
            .setView(box)
            .setPositiveButton(tr("Done")) { _, _ -> render() }
            .setNeutralButton(tr("Reset")) { _, _ -> (0..3).forEach { Prefs.setCarMargin(this, it, 0) }; CarController.refreshMargins(); render() }
            .show()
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
