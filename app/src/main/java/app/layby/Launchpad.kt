package app.layby

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.session.PlaybackState
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

/**
 * The phone as a launchpad for the car screen. Parked: a small remote, search, continue watching and every tile of the
 * car's home; tap one and it opens on the car. Driving: only a music player, the music apps, the next cockpit look and
 * the driving screen, for the passenger; the rest waits, marked "When parked". The car checks every command again
 * when it runs, so nothing here can open video while moving.
 */
class LaunchpadView(private val a: Activity) : LinearLayout(a) {
    private var p = Look.of(a)
    private var shown = ""          // what the page was built for: off / parked / driving + look
    private var nowTitle: TextView? = null
    private var nowSub: TextView? = null
    private var nowArt: ImageView? = null
    private var nowBar: ProgressBar? = null
    private var nowPlayBtn: ImageView? = null
    private var lastArt: String? = null
    private var nowExtras: LinearLayout? = null
    private var nowSource: TextView? = null
    private var extrasKey = ""
    /** Told whenever the car connects, parks or drives (MainActivity hides its tabs while driving). */
    var onState: ((connected: Boolean, driving: Boolean) -> Unit)? = null

    init {
        orientation = VERTICAL
        setPadding(dp(16), dp(12), dp(16), dp(24))
    }

    private val tick = object : Runnable {
        override fun run() { refresh(); postDelayed(this, 1000) }
    }

    fun start() { removeCallbacks(tick); post(tick) }
    fun stop() { removeCallbacks(tick) }

    /** Rebuilds when the car connects, parks, drives or the look changes; otherwise only the player updates. */
    fun refresh() {
        p = Look.of(a)
        val ui = CarController.ui
        val state = when { ui == null -> "off"; CarController.isDriving -> "driving"; CarController.isSpeedUnknown -> "unknown"; else -> "parked" } + p.dark + WatchStore.version + Tiles.sectionsOff(a).sorted().joinToString()
        (parent as? View)?.setBackgroundColor(p.bg)
        if (state != shown) { shown = state; build(ui); onState?.invoke(ui != null, ui != null && CarController.isDriving) }
        updateNow(ui)
    }

    private fun build(ui: CarUi?) {
        removeAllViews()
        nowTitle = null; nowSub = null; nowArt = null; nowBar = null; nowPlayBtn = null; lastArt = null
        nowExtras = null; nowSource = null; extrasKey = ""
        val driving = ui != null && CarController.isDriving
        // Header: name and the car's state
        addView(LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text(tr("Layby"), 24f, p.text, bold = true), LayoutParams(0, WRAP, 1f))
            val (label, bg, fg) = when {
                ui == null -> Triple(tr("Car not connected"), p.lockedBg, p.lockedFg)
                driving -> Triple(tr("Driving"), p.drivingBg, p.drivingFg)
                CarController.isSpeedUnknown -> Triple(tr("Speed not available"), p.lockedBg, p.lockedFg)
                else -> Triple(tr("Car connected · parked"), p.parkedBg, p.parkedFg)
            }
            addView(text(label, 13f, fg, bold = true).apply { setPadding(dp(12), dp(6), dp(12), dp(6)); background = round(bg, 99) })
        })
        when {
            ui == null -> buildOff()
            driving -> buildDriving()
            else -> buildParked()
        }
    }

    // ---------- not connected ----------

    private fun buildOff() {
        addView(card().apply {
            setPadding(dp(16), dp(16), dp(16), dp(16))
            addView(text(tr("Open Layby on the car screen, then come back here: tap a tile and it opens on the car."), 15f, p.text))
            addView(text(tr("Your settings are in the Settings tab below."), 13f, p.muted).apply { setPadding(0, dp(8), 0, 0) })
        }, lp(top = 14))
    }

    // ---------- parked ----------

    private fun buildParked() {
        // Remote for the car screen
        addView(LinearLayout(a).apply {
            fun btn(icon: Int, label: String, act: (CarUi) -> Unit) = remoteButton(icon, label) { CarController.ui?.let(act) }
            addView(btn(R.drawable.ic_home, tr("Home")) { it.showHome() }, LayoutParams(0, dp(64), 1f).apply { rightMargin = dp(8) })
            addView(btn(R.drawable.ic_back, tr("Back")) { it.back() }, LayoutParams(0, dp(64), 1f).apply { rightMargin = dp(8) })
            addView(btn(R.drawable.ic_fill, tr("Fill screen")) { it.toggleFill() }, LayoutParams(0, dp(64), 1f).apply { rightMargin = dp(8) })
            addView(btn(R.drawable.ic_playpause, tr("Play/Pause")) { it.mediaPlayPause(null) }, LayoutParams(0, dp(64), 1f).apply { rightMargin = dp(8) })
            addView(btn(R.drawable.ic_touchpad, tr("Touchpad")) { a.startActivity(Intent(a, TouchpadActivity::class.java)) }, LayoutParams(0, dp(64), 1f))
        }, lp(top = 14))

        // Search: typed here, opens on the car
        if (Tiles.on(a, "x:streaming")) addView(LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(14), 0)
            background = round(p.card, 14, stroke = p.line)
            addView(icon(R.drawable.ms_zoom, p.muted), LayoutParams(dp(20), dp(20)).apply { rightMargin = dp(10) })
            addView(text(tr("Find a film or series"), 15f, p.muted))
            isClickable = true; isFocusable = true
            contentDescription = tr("Find a film or series")
            setOnClickListener { Haptics.tap(a); a.startActivity(Intent(a, FindActivity::class.java)) }
        }, lp(top = 12, h = 50))

        // Continue watching
        val watched = if (Tiles.on(a, "x:continue") && Tiles.on(a, "x:streaming")) WatchStore.all(a) else emptyList()
        if (watched.isNotEmpty()) {
            addView(section(tr("Continue watching")))
            val row = LinearLayout(a)
            val sites = Sites.load(a)
            watched.take(12).forEach { e ->
                val site = sites.firstOrNull { it.name == e.platform }
                row.addView(LinearLayout(a).apply {
                    orientation = VERTICAL
                    val frame = FrameLayout(a).apply { background = round(p.card2, 12); clipToOutline = true }
                    frame.addView(ImageView(a).apply { scaleType = ImageView.ScaleType.CENTER_CROP; Images.load(e.poster, this) }, FrameLayout.LayoutParams(MATCH, MATCH))
                    if (e.duration > 0) {
                        val f = (e.position.toFloat() / e.duration).coerceIn(0f, 1f)
                        frame.addView(View(a).apply { setBackgroundColor(p.accent) }, FrameLayout.LayoutParams((dp(148) * f).toInt(), dp(4), Gravity.BOTTOM))
                    }
                    addView(frame, LayoutParams(dp(148), dp(84)))
                    addView(text(e.title, 13f, p.text).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0) }, LayoutParams(dp(148), WRAP))
                    contentDescription = e.title
                    setOnClickListener { Haptics.tap(a); result(CarController.ui?.openUrlFromPhone(e.resumeUrl, site?.desktop ?: true)) }
                }, LayoutParams(WRAP, WRAP).apply { rightMargin = dp(10) })
            }
            addView(HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; addView(row) })
        }

        // Every tile of the car's home
        addView(section(tr("Launchpad")))
        // 6.1: Free TV has no tile on the car's home, so the launchpad adds one: it opens the channel list on the
        // phone, and a channel picked there opens on the car (parked).
        val items = Tiles.visible(a).map { it.key to it.label } + (if (Tiles.on(a, "x:freetv")) listOf("x:freetv" to tr("Free TV")) else emptyList())
        grid(items, cols = 3) { (key, label) ->
            if (key == "x:freetv") bigTile(label, R.drawable.ic_tv, Look.TV, enabled = true) {
                a.startActivity(android.content.Intent(a, FreeTvActivity::class.java))
            } else launchTile(key, label)
        }
    }

    // ---------- driving ----------

    private fun buildDriving() {
        addView(LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = round(p.noteBg, 14)
            addView(text(tr("For the passenger: the driver doesn't use the phone. Video and games wait until you park."), 13f, p.noteFg))
        }, lp(top = 10))

        // The music player
        addView(card().apply {
            // Compact, so the whole driving page fits the phone's screen without scrolling.
            setPadding(dp(14), dp(12), dp(14), dp(12))
            addView(LinearLayout(a).apply {
                gravity = Gravity.CENTER_VERTICAL
                val art = ImageView(a).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = round(p.card2, 12); clipToOutline = true }
                nowArt = art
                addView(art, LayoutParams(dp(64), dp(64)).apply { rightMargin = dp(12) })
                addView(LinearLayout(a).apply {
                    orientation = VERTICAL
                    nowSource = text("", 12f, p.muted, bold = true).apply { maxLines = 1 }
                    addView(nowSource)
                    nowTitle = text("", 17f, p.text, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
                    nowSub = text("", 14f, p.muted).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
                    addView(nowTitle); addView(nowSub)
                }, LayoutParams(0, WRAP, 1f))
            })
            // Progress you can see, not drag (no fiddly seeking on a bumpy road)
            nowBar = ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 1000; progressTintList = ColorStateList.valueOf(p.accent); progressBackgroundTintList = ColorStateList.valueOf(p.line)
            }
            addView(nowBar, LayoutParams(MATCH, dp(5)).apply { topMargin = dp(10) })
            addView(LinearLayout(a).apply {
                gravity = Gravity.CENTER
                addView(roundButton(R.drawable.ms_prev, tr("Previous"), p.card2, p.text, 52) { mediaSkip(false) })
                nowPlayBtn = roundButton(R.drawable.ms_pause, tr("Play/Pause"), p.accentStrong, Color.WHITE, 64) { mediaPlayPause() }
                addView(nowPlayBtn, LayoutParams(dp(64), dp(64)).apply { leftMargin = dp(22); rightMargin = dp(22) })
                addView(roundButton(R.drawable.ms_next, tr("Next"), p.card2, p.text, 52) { mediaSkip(true) })
            }, lp(top = 10))
            // The music app's own buttons (shuffle, repeat, smart shuffle, like…), as the app offers them
            nowExtras = LinearLayout(a).apply { gravity = Gravity.CENTER }
            addView(nowExtras, lp(top = 8))
        }, lp(top = 10))

        // Passenger actions
        val actions = listOfNotNull(
            Triple(tr("Switch music app"), R.drawable.ms_music, Look.MUSIC) to { pickMusicApp() },
            // only while Cockpit is on in Sections
            if (Tiles.on(a, "b:spaceship")) Triple(tr("Next cockpit look"), R.drawable.ms_rocket, Look.COCKPIT) to { CarController.ui?.cockpitNextLook(); Unit } else null,
            Triple(tr("Driving screen"), R.drawable.ic_home, Look.SAVER) to { result(CarController.ui?.openFromPhone("home")) },
        )
        // (What waits until parked is said in the note at the top: a row of locked tiles only made the page scroll.)
        grid(actions, cols = 3, height = 92) { (t, act) -> bigTile(t.first, t.second, t.third, enabled = true, compact = true) { act() } }
    }

    // ---------- the player ----------

    private fun updateNow(ui: CarUi?) {
        val t = nowTitle ?: return
        if (ui == null) { t.text = tr("Nothing playing"); nowSub?.text = ""; setPlaying(false); return }
        ui.soundSource { own, ext ->
            val m = ext?.metadata
            if (own == null && ext != null && m != null) {
                val st = ext.playbackState
                t.text = m.getString(android.media.MediaMetadata.METADATA_KEY_TITLE).orEmpty()
                nowSub?.text = m.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
                val dur = m.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION)
                nowBar?.progress = if (dur > 0 && st != null) ((st.position * 1000) / dur).toInt().coerceIn(0, 1000) else 0
                val artKey = "ext:" + ext.packageName + t.text + nowSub?.text
                if (artKey != lastArt) {
                    lastArt = artKey
                    nowArt?.let { v -> (m.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART))?.let { v.setImageBitmap(it) } ?: v.setImageDrawable(null) }
                }
                setPlaying(st?.state == PlaybackState.STATE_PLAYING)
                nowSource?.text = PhoneApps.label(a, ext.packageName)
                renderExtras(ext, st)
                return@soundSource
            }
            nowSource?.text = if (own != null) "Layby" else ""
            renderExtras(null, null)
            val n = own
            if (n == null) { t.text = tr("Nothing playing"); nowSub?.text = tr("Pick a music app below"); nowBar?.progress = 0; setPlaying(false); return@soundSource }
            t.text = n.title; nowSub?.text = n.subtitle
            nowBar?.progress = if (n.durationMs > 0) ((n.positionMs * 1000) / n.durationMs).toInt().coerceIn(0, 1000) else 0
            if (n.art != lastArt) { lastArt = n.art; nowArt?.let { Images.load(n.art, it) } }
            setPlaying(n.playing)
        }
    }

    /**
     * The app's own buttons from its media session: Spotify's shuffle, smart shuffle, repeat and like, or whatever
     * YouTube Music, Amazon Music, Tidal, Deezer… offer. Each with the app's icon and name. A video in Layby has none:
     * play, pause, back and forward are enough there.
     */
    private fun renderExtras(c: android.media.session.MediaController?, st: PlaybackState?) {
        val row = nowExtras ?: return
        val acts = st?.customActions.orEmpty().take(6)
        val key = (c?.packageName ?: "") + (c?.sessionToken?.hashCode() ?: 0) + acts.joinToString { it.action + it.icon + it.name }
        if (key == extrasKey) return
        extrasKey = key
        row.removeAllViews()
        if (c == null || acts.isEmpty()) { row.visibility = GONE; return }
        row.visibility = VISIBLE
        val pkgCtx = try { a.createPackageContext(c.packageName, 0) } catch (_: Exception) { null }
        acts.forEach { act ->
            row.addView(LinearLayout(a).apply {
                orientation = VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                addView(ImageView(a).apply {
                    val d = try { pkgCtx?.getDrawable(act.icon) } catch (_: Exception) { null }
                    if (d != null) setImageDrawable(d) else setImageResource(R.drawable.ms_music)
                    imageTintList = ColorStateList.valueOf(p.text)
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    setPadding(dp(11), dp(11), dp(11), dp(11)); background = round(p.card2, 99)
                }, LayoutParams(dp(44), dp(44)))
                addView(text(act.name.toString(), 11f, p.muted).apply { gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(3), 0, 0) },
                    LayoutParams(dp(64), WRAP))
                contentDescription = act.name
                isClickable = true; isFocusable = true
                setOnClickListener { Haptics.tap(a); try { c.transportControls.sendCustomAction(act, null) } catch (_: Exception) {}; postDelayed({ extrasKey = ""; refresh() }, 500) }
            }, LayoutParams(0, WRAP, 1f))
        }
    }

    private fun setPlaying(on: Boolean) {
        nowPlayBtn?.setImageResource(if (on) R.drawable.ms_pause else R.drawable.ms_play)
    }

    /** Pause, play, back and forward act on the same sound the player shows (Layby's own video too, picture hidden). */
    private fun mediaPlayPause() {
        CarController.ui?.soundSource { own, ext ->
            if (own == null && ext != null) {
                if (ext.playbackState?.state == PlaybackState.STATE_PLAYING) ext.transportControls.pause() else ext.transportControls.play()
            } else CarController.ui?.mediaPlayPause(null)
        }
        postDelayed({ refresh() }, 300)
    }

    private fun mediaSkip(forward: Boolean) {
        CarController.ui?.soundSource { own, ext ->
            if (own == null && ext != null) { if (forward) ext.transportControls.skipToNext() else ext.transportControls.skipToPrevious() }
            else CarController.ui?.mediaSkip(forward)
        }
        postDelayed({ refresh() }, 500)
    }

    private fun pickMusicApp() {
        val apps = MusicApps.installed(a)
        if (apps.isEmpty()) { Toast.makeText(a, tr("No music app found on this phone"), Toast.LENGTH_SHORT).show(); return }
        AlertDialog.Builder(a)
            .setTitle(tr("Switch music app"))
            .setItems(apps.map { it.label }.toTypedArray()) { _, i -> CarController.playMusicHere(apps[i].pkg); postDelayed({ refresh() }, 1200) }
            .show()
    }

    // ---------- building blocks ----------

    private fun launchTile(key: String, label: String): View {
        val t = Look.tile(key, label)
        val v = bigTile(t.label, t.icon, t.hue, enabled = true) { result(CarController.ui?.openFromPhone(key)) }
        // Sites and phone apps show their own icon over the category's circle, as on the car
        if (key.startsWith("a:")) PhoneApps.info(a, key.removePrefix("a:"))?.icon?.let { d -> (v.tag as? ImageView)?.apply { setImageDrawable(d); imageTintList = null } }
        if (key.startsWith("s:")) Sites.load(a).firstOrNull { it.url == key.removePrefix("s:") }?.let { s ->
            (v.tag as? ImageView)?.let { iv -> Images.load(Sites.iconUrl(s), iv) { _ -> iv.post { iv.imageTintList = null } } }
        }
        return v
    }

    private fun bigTile(label: String, ic: Int, hue: Look.Hue, enabled: Boolean, compact: Boolean = false, onClick: () -> Unit): View = LinearLayout(a).apply {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(6), dp(if (compact) 8 else 12), dp(6), dp(if (compact) 6 else 10))
        background = round(if (enabled) p.card else p.lockedBg, 16, stroke = if (enabled && !p.dark) p.line else 0)
        val circle = FrameLayout(a).apply { background = round(if (enabled) hue.bg(p) else p.lockedBg, 99) }
        val iv = ImageView(a).apply {
            setImageResource(if (enabled) ic else R.drawable.ms_shield)
            imageTintList = ColorStateList.valueOf(if (enabled) hue.fg(p) else p.lockedFg)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        circle.addView(iv, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
        addView(circle, LayoutParams(dp(if (compact) 40 else 48), dp(if (compact) 40 else 48)))
        addView(text(label, 13f, if (enabled) p.text else p.lockedFg, bold = true).apply {
            gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(if (compact) 5 else 8), 0, 0)
        })
        tag = iv
        contentDescription = if (enabled) label else label + ". " + tr("When parked")
        if (enabled) { isClickable = true; isFocusable = true; setOnClickListener { Haptics.tap(a); onClick() } }
    }

    private fun <T> grid(items: List<T>, cols: Int, height: Int = 108, make: (T) -> View) {
        items.chunked(cols).forEach { group ->
            val row = LinearLayout(a)
            group.forEachIndexed { i, it -> row.addView(make(it), LayoutParams(0, dp(height), 1f).apply { if (i < cols - 1) rightMargin = dp(10) }) }
            repeat(cols - group.size) { i -> row.addView(View(a), LayoutParams(0, dp(height), 1f).apply { if (group.size + i < cols - 1) rightMargin = dp(10) }) }
            addView(row, lp(top = 10))
        }
    }

    private fun remoteButton(ic: Int, label: String, onClick: () -> Unit): View = LinearLayout(a).apply {
        orientation = VERTICAL; gravity = Gravity.CENTER
        background = round(p.card, 14, stroke = if (p.dark) 0 else p.line)
        addView(icon(ic, p.text), LayoutParams(dp(22), dp(22)))
        addView(text(label, 12f, p.text).apply { gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(dp(2), dp(4), dp(2), 0) })
        contentDescription = label
        isClickable = true; isFocusable = true
        setOnClickListener { Haptics.tap(a); if (CarController.ui == null) result(tr("Car not connected")) else onClick() }
    }

    private fun roundButton(ic: Int, label: String, bg: Int, fg: Int, size: Int, onClick: () -> Unit) = ImageView(a).apply {
        setImageResource(ic); imageTintList = ColorStateList.valueOf(fg)
        val pad = dp(size / 4); setPadding(pad, pad, pad, pad)
        background = round(bg, 99)
        contentDescription = label
        layoutParams = LayoutParams(dp(size), dp(size))
        setOnClickListener { Haptics.tap(a); onClick() }
    }

    /** Says on the phone why the car didn't open it (e.g. "When parked"); nothing when it worked. */
    private fun result(why: String?) {
        if (CarController.ui == null) { Toast.makeText(a, tr("Car not connected"), Toast.LENGTH_SHORT).show(); refresh(); return }
        if (why != null) Toast.makeText(a, why, Toast.LENGTH_SHORT).show()
    }

    private fun card() = LinearLayout(a).apply { orientation = VERTICAL; background = round(p.card, 18, stroke = if (p.dark) 0 else p.line) }
    private fun section(t: String) = text(t, 17f, p.text, bold = true).apply { setPadding(dp(2), dp(20), 0, dp(2)) }
    private fun icon(res: Int, tint: Int) = ImageView(a).apply { setImageResource(res); imageTintList = ColorStateList.valueOf(tint) }
    private fun text(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(a).apply {
        text = t; textSize = size; setTextColor(color); if (bold) typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private fun round(color: Int, r: Int, stroke: Int = 0) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(r).toFloat(); if (stroke != 0) setStroke(dp(1), stroke)
    }
    private fun lp(top: Int = 0, h: Int = 0) = LayoutParams(MATCH, if (h > 0) dp(h) else WRAP).apply { topMargin = dp(top) }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}
