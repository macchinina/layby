package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.layby.core.BreakTimer
import app.layby.core.Charging
import java.util.Locale

/**
 * The break screen on the car (5.0, parked only): the break timer, in EV mode the charging card from the car's own
 * battery readings (estimates marked as such, stale numbers hidden), podcasts that fit the time leftCol, original
 * ambience sounds and a photo frame from a folder chosen on the phone.
 */
@SuppressLint("ViewConstructor")
class PauseView(ctx: Context) : FrameLayout(ctx) {
    private val photo = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = GONE }
    private val shade = View(ctx).apply { setBackgroundColor(0x99000000.toInt()); visibility = GONE }
    private val leftCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val rightCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val clock = TextView(ctx)
    private val title = TextView(ctx)
    private val timerRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    private val card = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private var photosOn = false
    private var photoList: List<android.net.Uri> = emptyList()
    private var photoAt = 0
    private var fitsFor = -1
    private var over = false

    private val tick = object : Runnable { override fun run() { update(); postDelayed(this, 1000) } }
    private val nextPhoto = object : Runnable { override fun run() { showPhoto(); postDelayed(this, 12_000) } }

    init {
        setBackgroundColor(0xFF101624.toInt())
        isClickable = true
        addView(photo, LayoutParams(MATCH, MATCH))
        addView(shade, LayoutParams(MATCH, MATCH))
        val row = LinearLayout(ctx)
        leftCol.setPadding(dp(20), dp(14), dp(12), dp(12))
        title.apply { textSize = 18f; setTypeface(typeface, Typeface.BOLD); setTextColor(0xFFFFC46B.toInt()) }
        clock.apply { textSize = 60f; setTypeface(Typeface.DEFAULT_BOLD); setTextColor(Color.WHITE); includeFontPadding = false }
        leftCol.addView(title)
        leftCol.addView(clock, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(4) })
        leftCol.addView(timerRow, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(8) })
        leftCol.addView(card, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(14) })
        row.addView(ScrollView(ctx).apply { addView(leftCol) }, LinearLayout.LayoutParams(0, MATCH, 1f))
        rightCol.setPadding(dp(12), dp(14), dp(20), dp(12))
        row.addView(ScrollView(ctx).apply { addView(rightCol) }, LinearLayout.LayoutParams(0, MATCH, 1f))
        addView(row, LayoutParams(MATCH, MATCH))
    }

    fun start() { over = false; fitsFor = -1; render(); removeCallbacks(tick); post(tick) }
    /** The screen closes (back, home, driving off): the ambience stops with it and the photo frame resets. */
    fun stop() {
        removeCallbacks(tick); removeCallbacks(nextPhoto)
        photosOn = false; photo.visibility = GONE; shade.visibility = GONE; photo.setImageDrawable(null)
        Ambience.stop()
    }

    /** The break ended (alarm): the screen says so; the photos stay. */
    fun overNow() { over = true; render() }

    private fun render() {
        val c = context
        val ev = Pause.kind(c).charging
        title.text = if (ev) tr("Break · charging") else tr("Break")
        renderTimer()
        renderCard(ev)
        renderRight()
        update()
    }

    private fun renderTimer() {
        timerRow.removeAllViews()
        val c = context
        if (Pause.running(c)) {
            timerRow.addView(chip("+${BreakTimer.EXTEND} min", false) { Pause.extend(c); render() })
            timerRow.addView(space())
            timerRow.addView(chip(tr("End break"), false) { Pause.stop(c); over = false; render() })
        } else BreakTimer.CHOICES.forEachIndexed { i, m ->
            if (i > 0) timerRow.addView(space())
            timerRow.addView(chip("$m min", false) { Pause.start(c, m); over = false; fitsFor = -1; render() })
        }
    }

    private fun renderCard(ev: Boolean) {
        card.removeAllViews()
        card.visibility = if (ev) VISIBLE else GONE
        if (!ev) return
        card.background = rounded(0x33FFFFFF, 16); card.setPadding(dp(14), dp(12), dp(14), dp(12))
        card.addView(label("", 22f, bold = true).apply { tag = "pct" })
        card.addView(label("", 14f, color = 0xFFCFD6E6.toInt()).apply { tag = "plug" })
        card.addView(label("", 14f, color = 0xFFCFD6E6.toInt()).apply { tag = "rate" })
        card.addView(label("", 14f, color = 0xFFCFD6E6.toInt()).apply { tag = "kwh" })
        val targets = LinearLayout(context).apply { setPadding(0, dp(8), 0, 0) }
        targets.addView(label(tr("Target"), 14f, color = 0xFFCFD6E6.toInt()).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, dp(8), 0) }, LinearLayout.LayoutParams(WRAP, MATCH))
        Charging.TARGETS.forEach { t ->
            targets.addView(chip("$t%", Pause.target(context) == t, small = true) {
                Prefs.sp(context).edit().putInt(Pause.TARGET, t).apply(); renderCard(true); update()
            }); targets.addView(space(6))
        }
        card.addView(targets)
    }

    private fun renderRight() {
        rightCol.removeAllViews()
        val c = context
        if (Pause.kind(c).fuelPrices) {
            rightCol.addView(head(tr("Cheapest fuel nearby")))
            // Nothing is sent until asked: one tap per visit.
            rightCol.addView(LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL; tag = "fuel"
                addView(chip(tr("Show prices"), false) { loadFuel() })
            })
        }
        rightCol.addView(head(tr("Ambience")))
        val amb = LinearLayout(c)
        Ambience.SOUNDS.forEachIndexed { i, id ->
            if (i > 0) amb.addView(space())
            amb.addView(chip(Ambience.name(id), Ambience.current == id) { Ambience.toggle(c, id); renderRight() })
        }
        rightCol.addView(amb)
        rightCol.addView(head(tr("Photos")))
        if (Photos.folder(c) == null) rightCol.addView(label(tr("Pick a photos folder on the phone: Layby › Explore › Break."), 14f, color = 0xFFCFD6E6.toInt()))
        else rightCol.addView(chip(if (photosOn) tr("Hide photos") else tr("Show photos"), photosOn) { togglePhotos() })
        rightCol.addView(head(tr("Fits your break")).apply { tag = "fitshead" })
        rightCol.addView(LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; tag = "fits" })
        fitsFor = -1
    }

    private fun update() {
        val c = context
        val ms = Pause.remainingMs(c)
        // The alarm can be late (no exact alarms on Android 14+): the screen ends the break on time itself.
        if (Pause.endsAt(c) > 0 && ms == 0L) { Pause.over(c); over = true }
        clock.text = when {
            Pause.running(c) -> BreakTimer.clock(ms)
            over -> tr("Break over")
            else -> tr("How long?")
        }
        clock.textSize = if (Pause.running(c)) 60f else 34f
        if (Pause.running(c) != (timerRow.childCount == 3)) renderTimer()
        if (Pause.kind(c).charging) updateCard()
        val mins = if (Pause.running(c)) ((ms + 59_999) / 60_000).toInt() else 45
        if (fitsFor < 0 || (mins < fitsFor - 4)) loadFits(mins)
    }

    private fun updateCard() {
        val c = context
        val k = Pause.card(c)
        val miles = Prefs.miles(c)
        fun t(tag: String) = card.findViewWithTag<TextView>(tag)
        t("pct")?.text = k.percent?.let { p ->
            val range = k.rangeKm?.let { km -> if (miles) " · %d mi".format((km * 0.621371f).toInt()) else " · %d km".format(km.toInt()) }.orEmpty()
            tr("Battery %1\$s%%", p.toInt().toString()) + range
        } ?: tr("The car isn't sharing its battery level now. The timer still works.")
        t("plug")?.apply {
            text = when (Pause.plugged) { true -> tr("Cable connected"); false -> tr("Cable not connected"); null -> "" }
            visibility = if (Pause.plugged == null) GONE else VISIBLE
        }
        t("rate")?.apply {
            val r = k.rate
            text = if (r == null) tr("Charging speed: shown after two minutes of readings") else {
                val eta = k.minutesToTarget?.let { m -> if (m == 0) tr("Target reached") else tr("%1\$s%% in about %2\$s min", Pause.target(c).toString(), m.toString()) }.orEmpty()
                tr("About +%1\$s%% a minute (estimate)", "%.1f".format(Locale.getDefault(), r)) + if (eta.isEmpty()) "" else " · $eta"
            }
            visibility = if (k.percent == null) GONE else VISIBLE
        }
        t("kwh")?.apply {
            val kwh = k.kwh
            text = if (kwh == null) "" else tr("About %1\$s kWh added (estimate)", "%.1f".format(Locale.getDefault(), kwh)) +
                (k.cost?.let { " · " + tr("about %1\$s", money(it)) }.orEmpty())
            visibility = if (kwh == null) GONE else VISIBLE
        }
    }

    private fun money(v: Float): String = try { java.text.NumberFormat.getCurrencyInstance().format(v) } catch (_: Exception) { "%.2f".format(v) }

    private fun loadFits(mins: Int) {
        fitsFor = mins
        val c = context.applicationContext
        Net.io.execute {
            val f = Pause.fits(c, mins)
            post {
                val box = rightCol.findViewWithTag<LinearLayout>("fits") ?: return@post
                box.removeAllViews()
                rightCol.findViewWithTag<View>("fitshead")?.visibility = if (f.isEmpty()) GONE else VISIBLE
                f.forEach { (fit, item) ->
                    box.addView(LinearLayout(context).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        background = rounded(0x33FFFFFF, 14); setPadding(dp(12), dp(10), dp(12), dp(10))
                        addView(label(fit.title, 15f, bold = true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, WRAP, 1f))
                        addView(label(tr("%1\$s min", fit.minutesLeft.toString()), 14f, color = 0xFFCFD6E6.toInt()).apply { setPadding(dp(10), 0, 0, 0) })
                        setOnClickListener { Listen.play(context, listOf(item)); CarController.ui?.listenStarted() }
                    }, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(8) })
                }
            }
        }
    }

    /** Fuel prices (Italy, MIMIT open data) from the phone's position rounded to about 1 km. */
    private fun loadFuel() {
        val c = context.applicationContext
        val box = rightCol.findViewWithTag<LinearLayout>("fuel") ?: return
        box.removeAllViews()
        val loc = Fuel.here(c)
        if (loc == null) { box.addView(label(tr("Allow location on the phone to see prices near you."), 14f, color = 0xFFCFD6E6.toInt())); return }
        if (!app.layby.core.FuelKinds.covered(loc.latitude, loc.longitude)) { box.addView(label(tr("Prices are for Italy, France and Spain."), 14f, color = 0xFFCFD6E6.toInt())); return }
        box.addView(label(tr("Loading…"), 14f, color = 0xFFCFD6E6.toInt()))
        val kind = Fuel.kind(c); val self = Fuel.self(c)
        Net.io.execute {
            val r = try { Fuel.nearby(loc.latitude, loc.longitude, kind, self, c = context.applicationContext) } catch (_: Exception) { null }
            post {
                val b = rightCol.findViewWithTag<LinearLayout>("fuel") ?: return@post
                b.removeAllViews()
                when {
                    r == null -> b.addView(label(tr("Fuel prices aren't reachable right now."), 14f, color = 0xFFCFD6E6.toInt()))
                    r.stations.isEmpty() -> b.addView(label(tr("No prices within 10 km for this fuel.") + " " + tr("Prices are for Italy, France and Spain."), 14f, color = 0xFFCFD6E6.toInt()))
                    else -> {
                        r.stations.take(4).forEach { st ->
                            b.addView(LinearLayout(context).apply {
                                gravity = Gravity.CENTER_VERTICAL
                                background = rounded(0x33FFFFFF, 14); setPadding(dp(12), dp(8), dp(8), dp(8))
                                addView(LinearLayout(context).apply {
                                    orientation = LinearLayout.VERTICAL
                                    addView(label(Fuel.title(st), 15f, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                                    addView(label(listOfNotNull(st.comune.takeIf { it.isNotBlank() }, "%.1f km".format(st.km), Fuel.day(st)?.let { tr("price of %1\$s", it) }).joinToString(" · "), 13f, color = 0xFFCFD6E6.toInt()).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                                }, LinearLayout.LayoutParams(0, WRAP, 1f))
                                addView(label(Fuel.price(st.price) + " " + Fuel.unit(kind), 16f, bold = true, color = 0xFF7DDE92.toInt()).apply { setPadding(dp(8), 0, dp(8), 0) })
                                if (CarController.navigate != null) addView(chip(tr("Go"), false, small = true) {
                                    if (CarController.navigate?.invoke(st.lat, st.lon, Fuel.title(st)) != true)
                                        android.widget.Toast.makeText(context, tr("No navigation app answered."), android.widget.Toast.LENGTH_SHORT).show()
                                })
                            }, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(8) })
                        }
                        b.addView(label(tr("%1\$s · %2\$s · MIMIT open data, prices as reported", Fuel.names()[kind] ?: kind, if (self) tr("Self-service") else tr("Served")), 12f, color = 0xFF9AA4B8.toInt()))
                    }
                }
            }
        }
    }

    private fun togglePhotos() {
        photosOn = !photosOn
        removeCallbacks(nextPhoto)
        if (!photosOn) { photo.visibility = GONE; shade.visibility = GONE; photo.setImageDrawable(null); renderRight(); return }
        val c = context.applicationContext
        Net.io.execute {
            val l = Photos.list(c)
            post {
                photoList = l
                if (l.isEmpty()) { photosOn = false; android.widget.Toast.makeText(context, tr("No pictures in that folder."), android.widget.Toast.LENGTH_SHORT).show() }
                else post(nextPhoto)
                renderRight()
            }
        }
    }

    private fun showPhoto() {
        if (!photosOn || photoList.isEmpty()) return
        val u = photoList[photoAt++ % photoList.size]
        val w = width.coerceAtLeast(800); val h = height.coerceAtLeast(480)
        val c = context.applicationContext
        Net.io.execute {
            val bm = Photos.decode(c, u, w, h)
            post {
                if (!photosOn || bm == null || !isAttachedToWindow || visibility != VISIBLE) { bm?.recycle(); return@post }
                photo.alpha = 0f; photo.setImageBitmap(bm); photo.visibility = VISIBLE; shade.visibility = VISIBLE
                photo.animate().alpha(1f).setDuration(900).start()
            }
        }
    }

    private fun head(t: String) = label(t, 13f, bold = true, color = 0xFFFFC46B.toInt()).apply { setPadding(0, dp(12), 0, dp(6)) }
    private fun space(w: Int = 8) = View(context).apply { layoutParams = LinearLayout.LayoutParams(dp(w), 1) }
    private fun chip(t: String, on: Boolean, small: Boolean = false, onClick: () -> Unit) = TextView(context).apply {
        text = t; textSize = if (small) 14f else 16f; setTypeface(typeface, Typeface.BOLD)
        setTextColor(if (on) Color.BLACK else Color.WHITE)
        background = rounded(if (on) 0xFFFFC46B.toInt() else 0x33FFFFFF, 999)
        setPadding(dp(if (small) 12 else 16), dp(if (small) 7 else 11), dp(if (small) 12 else 16), dp(if (small) 7 else 11))
        setOnClickListener { onClick() }
    }
    private fun label(t: String, size: Float, bold: Boolean = false, color: Int = Color.WHITE) = TextView(context).apply {
        text = t; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private fun rounded(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        const val MATCH = LayoutParams.MATCH_PARENT
        const val WRAP = LayoutParams.WRAP_CONTENT
    }
}
