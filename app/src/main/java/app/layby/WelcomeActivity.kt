package app.layby

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import app.layby.core.CarKind
import app.layby.core.Family
import app.layby.core.Permissions
import kotlin.random.Random

/**
 * The first time Layby opens (5.0, 8 steps, Skip on every page; existing users don't see it again):
 * 1 · Welcome. 2 · Safety. 3 · What you'll use and what you drive (EV mode). 4 · What to set up first.
 * 5 · Is Layby installed so Android Auto shows it? 6 · Permissions, one at a time. 7 · Notifications.
 * 8 · Ready: what's set, Premium, and what opens next. Settings › Permissions opens step 6 again ([EXTRA_PAGE]).
 */
class WelcomeActivity : AppCompatActivity() {
    private lateinit var u: PhoneUi
    private var page = 0
    private var picked: Class<*>? = null
    /** Opened from Settings on one step: Next and Back close it instead of moving on. */
    private var alone = false
    private lateinit var content: FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        u = PhoneUi(this)
        content = FrameLayout(this)
        window.decorView.setBackgroundColor(NAVY)
        setContentView(content)
        page = savedInstanceState?.getInt("page") ?: if (intent.hasExtra(EXTRA_PAGE)) intent.getIntExtra(EXTRA_PAGE, 0) else Prefs.sp(this).getInt(AT, 0)
        alone = intent.hasExtra(EXTRA_PAGE)
        picked = savedInstanceState?.getString("picked")?.let { try { Class.forName(it) } catch (_: Exception) { null } }
        // From now on Layby opens on its normal home page. The guide counts as done only once it's finished or
        // skipped: if Layby is reinstalled or closed half way (the Android Auto fix does that), it opens again.
        Sites.save(this, Sites.load(this))
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (page > 0 && !alone) show(page - 1) else finish() }
        })
        show(page)
    }

    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); out.putInt("page", page); picked?.let { out.putString("picked", it.name) } }
    override fun onResume() {
        super.onResume()
        if (page == P_CHECK) { AaInstall.resumePending(this); show(P_CHECK) } // back from Settings or the installer: carry on, check again
        if (page == P_PERMS || page == P_NOTIFY) show(page) // back from Android's settings: read the real state again
    }

    @Deprecated("Android's installer answers here")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == AaInstall.REQ_INSTALL) { AaInstall.onInstallerResult(this, resultCode); if (page == P_CHECK) show(P_CHECK) }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (page == P_PERMS || page == P_NOTIFY) show(page)
    }

    private fun show(p: Int) {
        page = p
        if (!alone) Prefs.sp(this).edit().putInt(AT, p).apply() // a reinstall half way comes back to this page
        content.removeAllViews()
        when (p) {
            P_WELCOME -> welcome()
            P_SAFETY -> safety()
            P_YOU -> you()
            P_CHOOSE -> choose()
            P_CHECK -> check()
            P_PERMS -> perms()
            P_NOTIFY -> notifications()
            else -> premium()
        }
    }

    private fun markDone() { if (!alone) Prefs.sp(this).edit().putBoolean(DONE, true).putBoolean(DONE_5, true).apply() }

    private fun finishWizard() {
        markDone()
        picked?.let { startActivity(Intent(this, it)) }
        finish()
    }

    // ---------- 1 · welcome ----------

    private fun welcome() {
        content.addView(PopcornView(this), FrameLayout.LayoutParams(MATCH, MATCH))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(u.dp(28), u.dp(40), u.dp(28), u.dp(32)) }
        col.addView(FrameLayout(this).apply {
            addView(ImageView(context).apply { setImageResource(R.drawable.layer_background) }, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(ImageView(context).apply { setImageResource(R.drawable.layer_foreground) }, FrameLayout.LayoutParams(MATCH, MATCH))
            background = u.rounded(NAVY, 40); clipToOutline = true
        }, LinearLayout.LayoutParams(u.dp(150), u.dp(150)))
        col.addView(u.text(tr("Welcome to Layby"), 30f, bold = true).apply { gravity = Gravity.CENTER; setPadding(0, u.dp(22), 0, 0) })
        col.addView(u.text(tr("Live TV, radio, your streaming services, games and more on your car screen."), 16f, CREAM).apply { gravity = Gravity.CENTER; setPadding(0, u.dp(8), 0, u.dp(28)) })
        col.addView(u.bigButton(tr("Let's set it up")) { show(P_SAFETY) }, LinearLayout.LayoutParams(MATCH, WRAP))
        col.addView(skip(), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = u.dp(10) })
        content.addView(col, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    // ---------- 2 · installation check ----------

    private fun check() {
        val col = column(step(P_CHECK), tr("Is everything installed?"),
            tr("Android Auto only shows apps that look like they came from Google Play. Here's what Layby sees on this phone."))
        val card = u.card()
        SetupCheck.items(this, null).forEach { item ->
            val mark = when (item.ok) { true -> "✓"; false -> "✗"; else -> "–" }
            val color = when (item.ok) { true -> PhoneUi.GREEN; false -> PhoneUi.RED; else -> PhoneUi.MUTED }
            val label = item.fixLabel; val action = item.fix
            val fix = if (item.ok != true && label != null && action != null) u.pill(label, PhoneUi.BLUE, filled = true) { action(this) } else null
            val icon = u.text(mark, 20f, color, bold = true).apply { gravity = Gravity.CENTER; minWidth = u.dp(28) }
            if (fix != null) u.addRow(card, u.row(icon, item.title, item.detail, null, fix)) else u.addRow(card, u.row(icon, item.title, item.detail))
        }
        col.addView(card)
        col.addView(u.note(tr("You can come back to this any time in Help & settings › Advanced settings and help › Setup check.")))
        nav(col, next = { show(P_PERMS) })
    }

    // ---------- 3 · what to set up first ----------

    private class Choice(val label: String, val note: String, val icon: Int, val color: Int, val target: Class<*>)

    private fun choose() {
        val col = column(step(P_CHOOSE), tr("What would you like to set up first?"),
            tr("Pick one to start with. Everything else stays on Layby's home page for later."))
        val choices = listOf(
            Choice(tr("Live TV"), tr("Your playlists"), R.drawable.ic_tv, 0xFFB92345.toInt(), app.layby.tv.PhoneTvActivity::class.java),
            Choice(tr("Radio"), tr("Stations worldwide"), R.drawable.ms_radio, 0xFF9F1239.toInt(), RadioActivity::class.java),
            Choice(tr("Streaming"), tr("Your services"), R.drawable.ms_video, 0xFF5B3CC4.toInt(), ServicesActivity::class.java),
            Choice(tr("Phone apps"), tr("Apps on the car"), R.drawable.ms_apps, 0xFF3F4556.toInt(), PhoneAppsActivity::class.java),
            Choice(tr("My media"), tr("Plex, Jellyfin, Emby, Kodi"), R.drawable.ms_folder, 0xFF0B5C8A.toInt(), MediaServersActivity::class.java),
            Choice(tr("Sport"), tr("Your teams"), R.drawable.ms_stadium, 0xFF166534.toInt(), TeamsActivity::class.java),
        )
        choices.chunked(2).forEach { pair ->
            val row = LinearLayout(this)
            pair.forEach { ch -> row.addView(box(ch), LinearLayout.LayoutParams(0, u.dp(132), 1f).apply { setMargins(u.dp(6), u.dp(6), u.dp(6), u.dp(6)) }) }
            col.addView(row)
        }
        nav(col, next = { show(P_CHECK) }, nextLabel = tr("Decide later"))
    }

    private fun box(ch: Choice): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        val on = picked == ch.target
        background = u.rounded(if (on) ch.color else PhoneUi.CARD, 18, if (on) Color.WHITE else PhoneUi.LINE)
        addView(ImageView(context).apply { setImageResource(ch.icon); setColorFilter(Color.WHITE) }, LinearLayout.LayoutParams(u.dp(40), u.dp(40)))
        addView(u.text(ch.label, 17f, bold = true).apply { gravity = Gravity.CENTER; setPadding(u.dp(6), u.dp(8), u.dp(6), 0) })
        addView(u.text(ch.note, 12f, if (on) Color.WHITE else PhoneUi.MUTED).apply { gravity = Gravity.CENTER; setPadding(u.dp(6), u.dp(2), u.dp(6), 0) })
        setOnClickListener { picked = ch.target; show(P_CHECK) }
    }

    // ---------- 4 · Premium ----------

    private fun premium() {
        val col = column(step(P_READY), tr("You're ready"),
            tr("Here's how Layby is set up. You can change any of it in Settings."))
        val sum = u.card()
        val granted = Permissions.relevant(Permissions.picked(this)).count { Permissions.status(this, it) == Permissions.Status.GRANTED }
        val total = Permissions.relevant(Permissions.picked(this)).count { Permissions.status(this, it) != Permissions.Status.NOT_NEEDED }
        u.addRow(sum, u.row(null, tr("Your car"), kindLabel(CarKind.from(Prefs.sp(this).getString(CarKind.PREF, null)))))
        u.addRow(sum, u.row(null, tr("Permissions"), tr("%1\$s of %2\$s allowed", granted.toString(), total.toString())))
        u.addRow(sum, u.row(null, tr("Notifications"), if (Permissions.notificationsAllowed(this)) tr("Allowed") else tr("Off")))
        col.addView(sum)
        if (Premium.unlocked(this)) {
            col.addView(u.bigButton(if (picked != null) tr("Start setting up") else tr("Open Layby")) { finishWizard() }, u.lp(16))
            return
        }
        col.addView(u.text(tr("Unlock everything"), 20f, bold = true).apply { setPadding(0, u.dp(20), 0, u.dp(4)) })
        col.addView(u.text(
            tr("Layby is free and stays free. Premium is a thank-you that unlocks the extras, for good."), 14f, PhoneUi.MUTED).apply { setPadding(0, 0, 0, u.dp(10)) })
        val card = u.card()
        listOf(
            Triple(R.drawable.ms_rocket, tr("Painted cockpits"), tr("27 dashboards with live gauges, from classic cars to F1 and spaceships")),
            Triple(R.drawable.ms_games, tr("Games on the car"), tr("Your phone is the controller: racing, card games, board games and more")),
            Triple(R.drawable.ms_retro, tr("Retro console"), tr("Play the classic games you own, with the phone as a controller")),
            Triple(R.drawable.ms_lyrics, tr("Lyrics and music videos"), tr("The song's words and video while your music plays")),
            Triple(R.drawable.ms_folder, tr("My media"), tr("Your own Plex, Jellyfin, Emby or Kodi library on the car")),
        ).forEach { (ic, t, d) -> u.addRow(card, u.row(u.icon(res = ic, bg = 0xFF26304A.toInt()), t, d)) }
        col.addView(card)
        col.addView(u.bigButton((Premium.monthPrice(this)?.let { tr("Get Premium · from %1\$s a month", it) } ?: tr("Get Premium · €5, forever"))) {
            picked?.let { startActivity(Intent(this, it)) } // the set-up waits underneath Premium
            markDone(); startActivity(Intent(this, PremiumActivity::class.java)); finish()
        }, u.lp(16))
        col.addView(u.note(if (Premium.timeBased(this)) tr("1 month, 12 months, or monthly by itself. Or get it free when 2 friends join with your invite code.") else tr("One payment, no subscription. Or get it free when 2 friends join with your invite code.")))
        col.addView(u.bigButton(if (picked != null) tr("Not now · start setting up") else tr("Not now · open Layby"), PhoneUi.BLUE, filled = false) { finishWizard() }, u.lp(12))
    }

    // ---------- helpers ----------

    // ---------- 2 · safety ----------

    private fun safety() {
        val col = column(step(P_SAFETY), tr("Safe on the road"),
            tr("Layby keeps your eyes on the road. What you can use depends on whether the car is moving."))
        val card = u.card()
        u.addRow(card, u.row(u.icon(res = R.drawable.ms_radio, bg = 0xFF26304A.toInt()), tr("While driving"), tr("Radio, books and music keep playing. Pictures, video, games and typing stop.")))
        u.addRow(card, u.row(u.icon(res = R.drawable.ms_video, bg = 0xFF26304A.toInt()), tr("When parked"), tr("Live TV, your services, games, cockpits and the rest.")))
        u.addRow(card, u.row(u.icon(res = R.drawable.ms_apps, bg = 0xFF26304A.toInt()), tr("On the phone"), tr("Set-up, sign-in and typing happen here, never while you drive.")))
        col.addView(card)
        nav(col, next = { show(P_YOU) })
    }

    // ---------- 3 · what you'll use, and what you drive ----------

    private fun you() {
        val col = column(step(P_YOU), tr("What will you use Layby for?"), tr("Pick any. It only changes what Layby suggests first."))
        val picked = Permissions.picked(this).toMutableSet()
        val fams = listOf(Family.LISTEN to tr("Listen"), Family.WATCH to tr("Watch"), Family.PLAY to tr("Play"), Family.RELAX to tr("Relax"))
        val row = LinearLayout(this)
        fams.forEach { (f, label) ->
            val on = f in picked
            row.addView(u.pill(label, PhoneUi.BLUE, filled = on) {
                if (f in picked) picked -= f else picked += f
                Permissions.setPicked(this, picked); show(P_YOU)
            }, LinearLayout.LayoutParams(0, u.dp(48), 1f).apply { setMargins(u.dp(4), 0, u.dp(4), 0) })
        }
        col.addView(row)
        col.addView(u.text(tr("What do you drive?"), 20f, bold = true).apply { setPadding(0, u.dp(22), 0, u.dp(4)) })
        col.addView(u.text(tr("Electric cars get charging tools; the others get fuel prices. Change it any time in Settings › Your car."), 14f, PhoneUi.MUTED).apply { setPadding(0, 0, 0, u.dp(10)) })
        val current = CarKind.from(Prefs.sp(this).getString(CarKind.PREF, null))
        val hint = CarKind.from(Prefs.sp(this).getString(CarKind.HINT, null))
        val card = u.card()
        listOf(CarKind.ELECTRIC, CarKind.PLUG_IN, CarKind.FUEL).forEach { k ->
            val on = current == k || (current == CarKind.UNSET && hint == k)
            val sub = when (k) { CarKind.ELECTRIC -> tr("Charging screen, charge timer, battery glance"); CarKind.PLUG_IN -> tr("Charging tools and fuel prices"); else -> tr("Fuel prices, no charging") }
            u.addRow(card, u.row(u.text(if (on) "●" else "○", 20f, if (on) POPCORN else PhoneUi.MUTED, bold = true).apply { gravity = Gravity.CENTER; minWidth = u.dp(28) },
                kindLabel(k), sub, { Prefs.sp(this).edit().putString(CarKind.PREF, k.id).apply(); show(P_YOU) }))
        }
        col.addView(card)
        if (current == CarKind.UNSET && hint != CarKind.UNSET) col.addView(u.note(tr("Your car told Android Auto what it runs on, so we picked that for you.")))
        nav(col, next = {
            if (current == CarKind.UNSET && hint != CarKind.UNSET) Prefs.sp(this).edit().putString(CarKind.PREF, hint.id).apply()
            show(P_CHOOSE)
        })
    }

    private fun kindLabel(k: CarKind) = when (k) {
        CarKind.ELECTRIC -> tr("Electric"); CarKind.PLUG_IN -> tr("Plug-in hybrid"); CarKind.FUEL -> tr("Petrol, diesel, LPG or CNG"); else -> tr("Not set")
    }

    // ---------- 6 · permissions ----------

    private fun perms() {
        val col = column(step(P_PERMS), tr("Permissions"),
            tr("Allow only what you want: each one opens Android's own screen. Everything else works without them."))
        val card = u.card()
        val list = Permissions.relevant(Permissions.picked(this)).filter { Permissions.status(this, it) != Permissions.Status.NOT_NEEDED }
        list.forEach { p ->
            val st = Permissions.status(this, p)
            val right = when {
                st == Permissions.Status.GRANTED -> u.text(tr("Allowed"), 13f, PhoneUi.GREEN, bold = true)
                p.onCarOnly -> u.text(tr("On the car"), 13f, PhoneUi.MUTED, bold = true)
                else -> u.pill(if (st == Permissions.Status.DENIED) tr("Allow in Settings") else tr("Allow"), PhoneUi.BLUE, filled = true) { Permissions.ask(this, p) }
            }
            u.addRow(card, u.row(null, p.title, p.why, null, right))
        }
        col.addView(card)
        val next = list.firstOrNull { !it.onCarOnly && Permissions.status(this, it) == Permissions.Status.NOT_SET }
        if (next != null) col.addView(u.bigButton(tr("Allow the next one: %1\$s", next.title), PhoneUi.BLUE, filled = false) { Permissions.ask(this, next) }, u.lp(14))
        col.addView(u.note(tr("Change these any time in Settings › Permissions.")))
        nav(col, next = { if (alone) finish() else show(P_NOTIFY) })
    }

    // ---------- 7 · notifications ----------

    private fun notifications() {
        val col = column(step(P_NOTIFY), tr("Notifications"),
            tr("Layby can tell you when something needs you. Pick which ones; you can turn them off later."))
        val allowed = Permissions.notificationsAllowed(this)
        val card = u.card()
        Permissions.kinds().forEach { k ->
            val on = Permissions.kindOn(this, k.id)
            u.addRow(card, u.row(null, k.title, k.sub, null, u.pill(if (on) tr("On") else tr("Off"), if (on) PhoneUi.GREEN else PhoneUi.MUTED, filled = on) {
                Permissions.setKind(this, k.id, !on); show(P_NOTIFY)
            }))
        }
        col.addView(card)
        if (!allowed) col.addView(u.bigButton(tr("Allow notifications"), PhoneUi.BLUE) { Permissions.askNotifications(this) }, u.lp(14))
        else col.addView(u.note(tr("Notifications are allowed for Layby.")))
        Prefs.sp(this).edit().putBoolean(NOTIFY_SEEN, true).apply()
        nav(col, next = { if (alone) finish() else show(P_READY) }, nextLabel = if (allowed) tr("Next") else tr("Continue without notifications"))
    }

    private fun step(p: Int) = tr("Step %1\$s of %2\$s", p.toString(), (P_READY).toString())

    private fun column(step: String, title: String, sub: String): LinearLayout {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(u.dp(18), u.dp(28), u.dp(18), u.dp(24)) }
        col.addView(u.text(step.uppercase(), 12f, POPCORN, bold = true))
        col.addView(u.text(title, 26f, bold = true).apply { setPadding(0, u.dp(6), 0, 0) })
        col.addView(u.text(sub, 14f, PhoneUi.MUTED).apply { setPadding(0, u.dp(6), 0, u.dp(14)) })
        content.addView(ScrollView(this).apply { addView(col) }, FrameLayout.LayoutParams(MATCH, MATCH))
        return col
    }

    private fun nav(col: LinearLayout, next: () -> Unit, nextLabel: String = tr("Next")) {
        col.addView(u.bigButton(nextLabel) { next() }, u.lp(18))
        col.addView(skip(), u.lp(8))
    }

    private fun skip() = u.text(tr("Skip"), 15f, PhoneUi.MUTED, bold = true).apply {
        gravity = Gravity.CENTER; setPadding(0, u.dp(12), 0, u.dp(12))
        setOnClickListener { markDone(); finish() }
    }

    companion object {
        const val DONE = "welcome_done"
        const val EXTRA_PAGE = "page"
        /** The notifications step was shown: Layby no longer asks for notifications by itself when it opens. */
        const val NOTIFY_SEEN = "notify_step_seen"
        const val P_WELCOME = 0; const val P_SAFETY = 1; const val P_YOU = 2; const val P_CHOOSE = 3
        const val P_CHECK = 4; const val P_PERMS = 5; const val P_NOTIFY = 6; const val P_READY = 7
        /** 5.0: the guide opens once for everyone, new or updating from 4.x, to set the car, the permissions and the rest. */
        const val DONE_5 = "welcome_done_5b" // "b": beta2 marked it done as soon as it opened, so beta testers see it once more
        private const val AT = "welcome_page_5"

        /** Settings › Advanced: the whole guide again, from the first page. Nothing already set is lost. */
        fun runAgain(c: Context) {
            Prefs.sp(c).edit().remove(DONE_5).remove(AT).apply()
            c.startActivity(Intent(c, WelcomeActivity::class.java))
        }
        fun shouldShow(c: Context) = !Prefs.sp(c).getBoolean(DONE_5, false)
        private const val NAVY = 0xFF0F1B3D.toInt()
        private const val CREAM = 0xFFF6EBD3.toInt()
        private const val POPCORN = 0xFFFFC94A.toInt()
        private const val MATCH = FrameLayout.LayoutParams.MATCH_PARENT
        private const val WRAP = FrameLayout.LayoutParams.WRAP_CONTENT
    }
}

/** Popcorn falling slowly behind the welcome: little clusters of cream and yellow puffs, turning as they fall. */
private class PopcornView(c: Context) : View(c) {
    private class Kernel(var x: Float, var y: Float, val speed: Float, val size: Float, var angle: Float, val spin: Float, val warm: Boolean)
    private val kernels = ArrayList<Kernel>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rnd = Random(7)
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { step(); invalidate() }
    }
    private var last = 0L

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        kernels.clear()
        val d = resources.displayMetrics.density
        repeat(22) { kernels += Kernel(rnd.nextFloat() * w, rnd.nextFloat() * h, (30 + rnd.nextFloat() * 50) * d, (7 + rnd.nextFloat() * 8) * d,
            rnd.nextFloat() * 360f, (rnd.nextFloat() - 0.5f) * 90f, rnd.nextBoolean()) }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); last = 0L; anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    private fun step() {
        val now = System.nanoTime(); val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f); last = now
        for (k in kernels) {
            k.y += k.speed * dt; k.angle += k.spin * dt
            if (k.y - k.size * 2 > height) { k.y = -k.size * 2; k.x = rnd.nextFloat() * width }
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0xFF0F1B3D.toInt())
        for (k in kernels) {
            canvas.save(); canvas.translate(k.x, k.y); canvas.rotate(k.angle)
            val s = k.size
            paint.color = if (k.warm) 0x55FFC94A else 0x55F6EBD3
            canvas.drawCircle(-s * 0.55f, 0f, s * 0.7f, paint)
            canvas.drawCircle(s * 0.55f, -s * 0.15f, s * 0.75f, paint)
            canvas.drawCircle(0f, -s * 0.6f, s * 0.65f, paint)
            paint.color = if (k.warm) 0x88FFE3A0.toInt() else 0x88FFFFFF.toInt()
            canvas.drawCircle(0f, s * 0.15f, s * 0.45f, paint)
            canvas.restore()
        }
    }
}
