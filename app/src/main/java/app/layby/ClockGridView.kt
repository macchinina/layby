package app.layby

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import app.layby.core.ClockGrid
import app.layby.core.DriveModes
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 5.1: the user's own clock screen, a grid of 8 × 4 cells with widgets of fixed size (core.ClockGrid). The car shows
 * it while driving; the phone shows the same view with sample data so the layout can be built there ([demo]).
 * Everything here is for a glance: big text, no video, nothing that needs reading.
 * Written for Layby (MIT).
 */
class ClockGridView(
    ctx: Context,
    private val demo: Boolean,
    private val now: ((String, String, Boolean) -> Unit) -> Unit = {},
    private val playPause: () -> Unit = {},
    private val skip: (Boolean) -> Unit = {},
) : ViewGroup(ctx) {
    private var places: List<ClockGrid.Place> = emptyList()
    private val views = LinkedHashMap<String, Widget>()

    /** Editing on the phone: the grid's lines, the picked widget and taps on cells. */
    var editing = false; set(v) { field = v; setWillNotDraw(!v); invalidate() }
    var selected: String? = null; set(v) { field = v; views.forEach { (id, w) -> w.mark(id == v) }; invalidate() }
    var onCell: ((Int, Int) -> Unit)? = null

    init { setWillNotDraw(true) }

    fun setLayout(l: List<ClockGrid.Place>) {
        places = l
        val ids = l.map { it.id }.toSet()
        views.keys.filter { it !in ids }.forEach { removeView(views.remove(it)) }
        for (p in l) if (p.id !in views) Widget(p.id).let { views[p.id] = it; addView(it) }
        views.forEach { (id, w) -> w.mark(id == selected) }
        refresh(); requestLayout()
    }

    /** Which data the layout needs, so the car view starts the GPS or weather only when a widget uses them. */
    fun uses(vararg ids: String) = places.any { it.id in ids }

    private fun gap() = dp(10)
    private fun cellW() = ((width.takeIf { it > 0 } ?: measuredWidth) - paddingLeft - paddingRight - gap() * (ClockGrid.COLS - 1)).toFloat() / ClockGrid.COLS
    private fun cellH() = ((height.takeIf { it > 0 } ?: measuredHeight) - paddingTop - paddingBottom - gap() * (ClockGrid.ROWS - 1)).toFloat() / ClockGrid.ROWS

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec); val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        val cw = (w - paddingLeft - paddingRight - gap() * (ClockGrid.COLS - 1)).toFloat() / ClockGrid.COLS
        val ch = (h - paddingTop - paddingBottom - gap() * (ClockGrid.ROWS - 1)).toFloat() / ClockGrid.ROWS
        for (p in places) {
            val v = views[p.id] ?: continue
            val pw = (cw * p.w + gap() * (p.w - 1)).toInt().coerceAtLeast(1); val ph = (ch * p.h + gap() * (p.h - 1)).toInt().coerceAtLeast(1)
            v.sizeTo(pw, ph) // text sizes follow the widget's size, set before it is measured
            v.measure(MeasureSpec.makeMeasureSpec(pw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ph, MeasureSpec.EXACTLY))
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val cw = cellW(); val ch = cellH()
        for (p in places) {
            val v = views[p.id] ?: continue
            val x = paddingLeft + ((cw + gap()) * p.col).toInt(); val y = paddingTop + ((ch + gap()) * p.row).toInt()
            v.layout(x, y, x + v.measuredWidth, y + v.measuredHeight)
        }
    }

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FFFFFF; style = Paint.Style.STROKE; strokeWidth = 2f }
    override fun onDraw(canvas: Canvas) {
        if (!editing) return
        val cw = cellW(); val ch = cellH(); val rr = dp(8).toFloat()
        for (r in 0 until ClockGrid.ROWS) for (c in 0 until ClockGrid.COLS) {
            if (ClockGrid.at(places, c, r) != null) continue
            val x = paddingLeft + (cw + gap()) * c; val y = paddingTop + (ch + gap()) * r
            canvas.drawRoundRect(x, y, x + cw, y + ch, rr, rr, line)
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent) = editing
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!editing) return false
        if (ev.action == MotionEvent.ACTION_UP) {
            val c = ((ev.x - paddingLeft) / (cellW() + gap())).toInt().coerceIn(0, ClockGrid.COLS - 1)
            val r = ((ev.y - paddingTop) / (cellH() + gap())).toInt().coerceIn(0, ClockGrid.ROWS - 1)
            onCell?.invoke(c, r)
        }
        return true
    }

    // ---------- the data ----------

    private var firstOdo: Float? = null
    private var odoSession = 0L
    private var lastGoals = HashMap<String, Int>()
    private var flashUntil = 0L

    /** Called every couple of seconds while the screen is on (and once for the phone's preview). */
    fun refresh() {
        val c = context
        views.forEach { (id, w) ->
            try { if (demo) w.showDemo() else w.showLive(c) } catch (_: Exception) { w.blank() }
        }
    }

    private fun km(m: Double): String = if (Prefs.miles(context)) "%.0f mi".format(Locale.getDefault(), m / 1609.34) else "%.0f km".format(Locale.getDefault(), m / 1000)
    private fun hm(ms: Long): String { val m = ms / 60000; return if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min" }
    private fun timeOf(t: Instant) = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a").withZone(ZoneId.systemDefault()).format(t)

    /** The next game or session of what you follow: title and start. */
    private fun nextEvent(c: Context): Pair<String, Instant>? {
        val now = Instant.now()
        val out = ArrayList<Pair<String, Instant>>()
        for (f in Follows.all(c)) {
            if (f.isF1) F1Schedule.next(c) {}?.current()?.let { s -> out += (tr("Formula 1") + " · " + s.name) to s.start }
            else Fixtures.next(c, f) {}?.let { m -> if (m.kickoff.plusSeconds(m.lengthSeconds).isAfter(now)) out += m.title to m.kickoff }
        }
        return out.minByOrNull { it.second }
    }

    private fun startsIn(t: Instant): String {
        val now = Instant.now()
        if (!now.isBefore(t)) return tr("Started")
        val min = (t.epochSecond - now.epochSecond) / 60
        val local = t.atZone(ZoneId.systemDefault()).toLocalDate()
        return when {
            min < 60 -> tr("In %1\$s min", (min + 1).toString())
            local == java.time.LocalDate.now() -> tr("Today %1\$s", timeOf(t))
            else -> DateTimeFormatter.ofPattern("EEE", Locale.getDefault()).withZone(ZoneId.systemDefault()).format(t) + " " + timeOf(t)
        }
    }

    /** A game of yours being played now, with its score (ESPN), else null. */
    private fun liveScore(c: Context): Fixtures.Score? {
        for (f in Follows.all(c)) {
            if (f.isF1) continue
            val m = Fixtures.next(c, f) {} ?: continue
            Fixtures.liveScore(m)?.let { return it }
        }
        return null
    }

    // ---------- one widget ----------

    private inner class Widget(val wid: String) : LinearLayout(context) {
        private val big: TextView = TextView(context).apply { setTextColor(Color.WHITE); maxLines = 1; ellipsize = TextUtils.TruncateAt.END; includeFontPadding = false; setTypeface(typeface, Typeface.BOLD) }
        private val small: TextView = TextView(context).apply { setTextColor(0xFFCFD6E6.toInt()); maxLines = 2; ellipsize = TextUtils.TruncateAt.END }
        private val third: TextView = TextView(context).apply { setTextColor(0xFFCFD6E6.toInt()); maxLines = 2; ellipsize = TextUtils.TruncateAt.END }
        private val icon = ImageView(context)
        private val sky = SkyGlyph(context)
        private var clock: TextClock? = null
        private var playBtn: ImageView? = null
        private val bg = GradientDrawable().apply { setColor(0x40000000); cornerRadius = dp(18).toFloat() }
        private var marked = false

        init {
            orientation = VERTICAL; gravity = Gravity.CENTER_VERTICAL
            background = bg
            setPadding(dp(14), dp(10), dp(14), dp(10))
            when (wid) {
                "clock", "date" -> {
                    gravity = Gravity.CENTER
                    val tc = TextClock(context).apply { setTextColor(if (wid == "clock") Color.WHITE else 0xFFCFD6E6.toInt()); gravity = Gravity.CENTER; includeFontPadding = false; maxLines = 1 }
                    if (wid == "clock") { tc.format24Hour = "HH:mm"; tc.format12Hour = "h:mm"; bg.setColor(0x00000000) }
                    else { val pat = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"); tc.format24Hour = pat; tc.format12Hour = pat; tc.maxLines = 2 }
                    clock = tc; addView(tc, LayoutParams(MATCH, WRAP))
                }
                "weather" -> {
                    gravity = Gravity.CENTER
                    val r = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
                    r.addView(sky, LayoutParams(dp(56), dp(56))); r.addView(big, LayoutParams(WRAP, WRAP).apply { marginStart = dp(10) })
                    addView(r, LayoutParams(WRAP, WRAP)); addView(small.apply { gravity = Gravity.CENTER }, LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
                }
                "turns" -> {
                    val r = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
                    r.addView(icon, LayoutParams(dp(48), dp(48))); r.addView(big, LayoutParams(0, WRAP, 1f).apply { marginStart = dp(10) })
                    addView(r, LayoutParams(MATCH, WRAP)); addView(small.apply { maxLines = 3 }, LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
                }
                "stops" -> {
                    addView(small.apply { setTextColor(0xFF8FB8FF.toInt()); maxLines = 1 }, LayoutParams(MATCH, WRAP))
                    addView(big.apply { maxLines = 2; setTypeface(typeface, Typeface.NORMAL) }, LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) })
                    addView(third, LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
                }
                "music" -> {
                    orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    val col = LinearLayout(context).apply { orientation = VERTICAL; addView(big); addView(small.apply { maxLines = 1 }) }
                    addView(col, LayoutParams(0, WRAP, 1f))
                    fun btn(res: Int, desc: String, click: () -> Unit) = ImageView(context).apply {
                        setImageResource(res); contentDescription = desc; setPadding(dp(8), dp(8), dp(8), dp(8))
                        setOnClickListener { if (!demo) { click(); postDelayed({ refresh() }, 500) } }
                    }
                    addView(btn(R.drawable.ms_prev, tr("Previous")) { skip(false) }, LayoutParams(dp(48), dp(48)))
                    playBtn = btn(R.drawable.ms_pause, tr("Pause")) { playPause() }
                    addView(playBtn, LayoutParams(dp(48), dp(48)))
                    addView(btn(R.drawable.ms_next, tr("Next")) { skip(true) }, LayoutParams(dp(48), dp(48)))
                }
                "temp", "compass" -> { gravity = Gravity.CENTER; addView(big.apply { gravity = Gravity.CENTER }, LayoutParams(MATCH, WRAP)); addView(small.apply { gravity = Gravity.CENTER; maxLines = 1 }, LayoutParams(MATCH, WRAP)) }
                else -> { addView(small.apply { setTextColor(0xFF8FB8FF.toInt()); maxLines = 1 }, LayoutParams(MATCH, WRAP)); addView(big, LayoutParams(MATCH, WRAP).apply { topMargin = dp(2) }); addView(third.apply { maxLines = 1 }, LayoutParams(MATCH, WRAP)) }
            }
        }

        fun mark(on: Boolean) {
            marked = on
            bg.setStroke(if (on) dp(3) else 0, 0xFFFFC46B.toInt())
            if (wid == "clock") bg.setColor(if (editing) 0x22FFFFFF else 0x00000000)
        }

        private var sizedW = -1; private var sizedH = -1
        fun sizeTo(w: Int, h: Int) {
            if (w == sizedW && h == sizedH) return
            sizedW = w; sizedH = h
            val unit = TypedValue.COMPLEX_UNIT_PX
            val rows = ClockGrid.kind(wid)?.h ?: 1
            val cellH = h / rows.toFloat()
            when (wid) {
                "clock" -> clock?.setTextSize(unit, minOf(h * 0.62f, w * 0.30f))
                "date" -> clock?.setTextSize(unit, minOf(cellH * 0.30f, w * 0.10f))
                "temp", "compass" -> { big.setTextSize(unit, minOf(h * 0.38f, w * 0.30f)); small.setTextSize(unit, h * 0.14f) }
                "weather" -> { big.setTextSize(unit, cellH * 0.42f); small.setTextSize(unit, cellH * 0.18f)
                    (sky.layoutParams as? LayoutParams)?.let { it.width = (cellH * 0.6f).toInt(); it.height = it.width } }
                "turns" -> { big.setTextSize(unit, cellH * 0.36f); small.setTextSize(unit, cellH * 0.17f)
                    (icon.layoutParams as? LayoutParams)?.let { it.width = (cellH * 0.55f).toInt(); it.height = it.width } }
                "music" -> { big.setTextSize(unit, h * 0.26f); small.setTextSize(unit, h * 0.18f)
                    for (i in 1 until childCount) (getChildAt(i).layoutParams as? LayoutParams)?.let { it.width = (h * 0.62f).toInt(); it.height = it.width } }
                "stops" -> { small.setTextSize(unit, cellH * 0.15f); big.setTextSize(unit, cellH * 0.19f); third.setTextSize(unit, cellH * 0.17f) }
                else -> { small.setTextSize(unit, h * 0.17f); big.setTextSize(unit, minOf(h * 0.34f, w * 0.11f)); third.setTextSize(unit, h * 0.15f) }
            }
        }

        fun blank() { big.text = ""; small.text = ""; third.text = ""; icon.setImageDrawable(null); if (wid != "clock" && wid != "date") alpha = 0.35f }

        private fun show(label: String, main: String, sub: String = "") {
            alpha = 1f; small.text = label; big.text = main; third.text = sub
            third.visibility = if (sub.isBlank()) GONE else VISIBLE
        }

        /** Sample data for the phone's preview, so each widget shows what it will look like. */
        fun showDemo() {
            alpha = 1f
            when (wid) {
                "clock", "date" -> {}
                "weather" -> { sky.set(DriveModes.Sky.PARTLY, true); big.text = "18°"; small.text = tr("Wind %1\$s", "12 km/h") }
                "temp" -> { big.text = "18°"; small.text = tr("Outside") }
                "turns" -> { icon.setImageResource(R.drawable.ms_next); big.text = "300 m"; small.text = tr("Turn right onto Via Roma") + " · " + tr("example") }
                "stops" -> { small.text = tr("Ahead"); big.text = "⛽  Q8 · 4.2 km · 1.799"; third.text = "🅿  " + tr("Service area") + " · 18 km" }
                "music" -> { big.text = tr("Song title"); small.text = tr("Artist") + " · " + tr("example") }
                "eta" -> show(tr("Arrival"), "18:42", "35 min · 42 km")
                "speed" -> show(tr("Speed"), if (Prefs.miles(context)) "54 mph" else "87 km/h")
                "energy" -> show(tr("Battery"), "64% · 210 km")
                "trip" -> show(tr("This trip"), "1 h 12 min", "84 km")
                "score" -> show(tr("Live") + " · 67'", "Inter 2–1 Milan")
                "match" -> show(tr("Next game"), "Juventus – Roma", tr("In %1\$s min", "15"))
                "compass" -> { big.text = "↗"; small.text = "45°" }
            }
        }

        fun showLive(c: Context) {
            when (wid) {
                "clock", "date" -> alpha = 1f
                "weather", "temp" -> {
                    val w = CockpitData.weather
                    if (w == null || w.tempC.isNaN()) { blank(); return }
                    alpha = 1f
                    val t = if (Prefs.miles(c)) "%d°".format((w.tempC * 9 / 5 + 32).toInt()) else "%d°".format(Math.round(w.tempC).toInt())
                    big.text = t
                    if (wid == "weather") { sky.set(DriveModes.sky(w.code), w.isDay); small.text = tr("Wind %1\$s", if (Prefs.miles(c)) "%.0f mph".format(w.windKmh * 0.621371) else "%.0f km/h".format(w.windKmh)) }
                    else small.text = tr("Outside")
                }
                "turns" -> {
                    val s = NavInfo.current
                    if (s == null || (s.title.isBlank() && s.text.isBlank())) { blank(); return }
                    alpha = 1f
                    big.text = s.trip.nextDistance ?: s.title
                    small.text = s.trip.instruction ?: s.text.takeIf { s.trip.nextDistance == null || it != s.title }.orEmpty()
                    if (s.icon != null) icon.setImageBitmap(s.icon) else icon.setImageDrawable(null)
                }
                "eta" -> {
                    val t = NavInfo.current?.trip
                    if (t == null || !t.hasTrip) { blank(); return }
                    show(tr("Arrival"), t.arrival ?: listOfNotNull(t.timeLeft).joinToString(), listOfNotNull(t.timeLeft.takeIf { t.arrival != null }, t.distanceLeft).joinToString(" · "))
                }
                "stops" -> {
                    AheadFeed.tick(c)
                    val l = AheadFeed.shown()
                    if (l.isEmpty()) { blank(); return }
                    fun line(s: app.layby.core.Ahead.Shown): String {
                        val d = if (Prefs.miles(c)) "%.1f mi".format(Locale.getDefault(), s.km * 0.621371) else "%.1f km".format(Locale.getDefault(), s.km)
                        val price = s.stop.price?.let { " · " + "%.3f".format(Locale.getDefault(), it) }.orEmpty()
                        return (if (s.stop.motorway) "🅿  " else "⛽  ") + s.stop.title + " · " + d + price
                    }
                    alpha = 1f; small.text = tr("Ahead"); big.text = line(l[0]); third.text = l.getOrNull(1)?.let { line(it) }.orEmpty()
                    third.visibility = if (third.text.isNullOrBlank()) GONE else VISIBLE
                }
                "music" -> now show@{ t, s, playing ->
                    if (t.isBlank()) { blank(); return@show }
                    alpha = 1f; big.text = t; small.text = s
                    playBtn?.setImageResource(if (playing) R.drawable.ms_pause else R.drawable.ms_play)
                    playBtn?.contentDescription = if (playing) tr("Pause") else tr("Play")
                }
                "speed" -> {
                    val v = CarController.freshCarSpeed() ?: run { blank(); return }
                    show(tr("Speed"), if (Prefs.miles(c)) "%.0f mph".format(v * 2.23694f) else "%.0f km/h".format(v * 3.6f))
                }
                "energy" -> {
                    val pct = CarController.energyPercent; val range = CarController.rangeMeters
                    if (pct == null && range == null) { blank(); return }
                    val label = if (Pause.kind(c).charging) tr("Battery") else tr("Fuel")
                    show(label, listOfNotNull(pct?.let { "${it.toInt()}%" }, range?.let { km(it.toDouble()) }).joinToString(" · "))
                }
                "trip" -> {
                    val start = CarController.sessionStartedAt
                    if (start <= 0) { blank(); return }
                    val odo = CarController.odometerMeters
                    if (start != odoSession) { odoSession = start; firstOdo = odo }
                    if (firstOdo == null && odo != null) firstOdo = odo
                    val dist = if (odo != null && firstOdo != null) km((odo - firstOdo!!).toDouble().coerceAtLeast(0.0)) else ""
                    show(tr("This trip"), hm(System.currentTimeMillis() - start), dist)
                }
                "score" -> {
                    val s = liveScore(c)
                    if (s == null) {
                        val n = nextEvent(c) ?: run { blank(); return }
                        show(tr("Next game"), n.first, startsIn(n.second)); return
                    }
                    // A goal: the widget lights up for a few seconds (no sound, nothing to read).
                    val goals = (s.homeScore.toIntOrNull() ?: 0) + (s.awayScore.toIntOrNull() ?: 0)
                    val k = s.home + s.away
                    if ((lastGoals[k] ?: goals) < goals) flashUntil = System.currentTimeMillis() + 6000
                    lastGoals[k] = goals
                    show((if (s.live) tr("Live") else "") + (if (s.clock.isNotBlank()) " · " + s.clock else ""), "${s.home} ${s.homeScore}–${s.awayScore} ${s.away}")
                    bg.setColor(if (System.currentTimeMillis() < flashUntil) 0xAA1E7A3E.toInt() else 0x40000000)
                }
                "match" -> {
                    val n = nextEvent(c) ?: run { blank(); return }
                    show(tr("Next game"), n.first, startsIn(n.second))
                }
                "compass" -> {
                    val b = CockpitData.course()?.third ?: run { blank(); return }
                    val arrows = listOf("↑", "↗", "→", "↘", "↓", "↙", "←", "↖")
                    alpha = 1f; big.text = arrows[(((b % 360) + 360 + 22.5) / 45).toInt() % 8]; small.text = "${b.toInt()}°"
                }
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private companion object { const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT; const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT }
}
