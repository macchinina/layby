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
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Internet radio on the car screen (parked): your favourites, recent stations, the top stations of your country and
 * genres, and search with the car's keyboard button. Stations come from Radio Browser ([Radio]).
 * The sound is music, so it carries on while driving: the driving screen's player and the steering-wheel buttons
 * control it, and next / previous move through your favourites.
 */
@SuppressLint("ViewConstructor")
class RadioView(ctx: Context) : FrameLayout(ctx) {

    // ---------- the player: [RadioPlayer], shared with the media list and the steering wheel (5.0) ----------

    val station: Radio.Station? get() = RadioPlayer.station
    val isPlaying get() = RadioPlayer.isPlaying
    val nowInfo: NowInfo? get() = RadioPlayer.nowInfo

    fun play(s: Radio.Station, from: List<Radio.Station> = emptyList(), count: Boolean = true) {
        listenMode = false
        RadioPlayer.play(context, s, from, count)
        if (visibility == VISIBLE) render()
    }
    fun playPause() = RadioPlayer.playPause(context)
    fun setPlaying(on: Boolean) = RadioPlayer.setPlaying(context, on)
    fun pause() = RadioPlayer.pause()
    /** The panel's sound stops (another screen takes over): the radio and the podcast or song both pause. */
    fun panelPause() { RadioPlayer.pause(); Listen.pause() }

    /** 5.0: this panel is "Listen": the radio, and your podcasts and music ([Listen]). What the now panel shows. */
    var listenMode = false; private set
    fun showTab(which: String) { tab = if (which == "music") Tab.MUSIC else Tab.PODCASTS; feed = null; if (visibility == VISIBLE) render() }
    fun step(forward: Boolean) { RadioPlayer.step(context, forward); if (visibility == VISIBLE) render() }
    fun playLast() = RadioPlayer.playLast(context)

    /** The car screen closed: the radio stops, unless Android Auto's media list still controls it. */
    fun release() {
        if (!LaybyMediaService.running) RadioPlayer.release()
        removeCallbacks(tick)
    }
    fun destroy() { release(); if (!LaybyMediaService.running) Listen.release(); Listen.unwatch(watcher); RadioPlayer.unwatch(watcher); if (Radio.onChange === changeListener) Radio.onChange = null }
    private val watcher: () -> Unit = { post { updateNow() } }

    // ---------- the screen ----------

    private enum class Tab { FAVOURITES, RECENT, PODCASTS, MUSIC, TOP, GENRE, SEARCH }
    /** The podcast whose episodes are listed (Podcasts tab). */
    private var feed: app.layby.core.db.Feed? = null
    private var tab = Tab.TOP
    private var genre: String? = null
    private var query = ""
    private var list: List<Radio.Station> = emptyList()
    private var loading = false
    private var loadedFor = ""

    private val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val scroll = ScrollView(ctx)
    private val logo = ImageView(ctx)
    private val nowName = TextView(ctx)
    private val nowSong = TextView(ctx)
    private val nowDetails = TextView(ctx)
    private val playBtn = ImageView(ctx)
    private val favBtn = ImageView(ctx)
    private val prevBtn = ImageView(ctx)
    private val nextBtn = ImageView(ctx)
    private val speedBtn = TextView(ctx)
    private val sleepBtn = TextView(ctx)
    private val changeListener: () -> Unit = { if (visibility == VISIBLE) render() }
    private val tick = object : Runnable { override fun run() { updateNow(); postDelayed(this, 2000) } }

    init {
        setBackgroundColor(0xFF0F1220.toInt())
        isClickable = true
        val row = LinearLayout(ctx)
        row.addView(buildNow(), LinearLayout.LayoutParams(dp(280), MATCH))
        scroll.addView(listBox, LayoutParams(MATCH, WRAP))
        row.addView(scroll, LinearLayout.LayoutParams(0, MATCH, 1f))
        addView(row, LayoutParams(MATCH, MATCH))
    }

    fun start() {
        Radio.onChange = changeListener
        RadioPlayer.watch(watcher); Listen.watch(watcher)
        if (loadedFor.isEmpty()) tab = if (Radio.favourites(context).isNotEmpty()) Tab.FAVOURITES else Tab.TOP
        render()
        removeCallbacks(tick); post(tick)
    }
    fun stop() { removeCallbacks(tick) }

    private fun allowed(t: Tab) = when (t) {
        Tab.PODCASTS -> Tiles.on(context, "b:podcasts")
        Tab.MUSIC -> Tiles.on(context, "b:music")
        else -> Tiles.on(context, "b:radio")
    }
    private fun firstTab() = when {
        Tiles.on(context, "b:radio") -> if (Radio.favourites(context).isNotEmpty()) Tab.FAVOURITES else Tab.TOP
        Tiles.on(context, "b:podcasts") -> Tab.PODCASTS
        else -> Tab.MUSIC
    }

    /** Back: from a search or a genre to where you were. False when there's nothing to go back to. */
    fun back(): Boolean {
        if (tab == Tab.PODCASTS && feed != null) { feed = null; render(); return true }
        if (tab == Tab.SEARCH || tab == Tab.GENRE) { tab = if (Radio.favourites(context).isNotEmpty()) Tab.FAVOURITES else Tab.TOP; render(); return true }
        return false
    }

    /** Typed with the car keyboard: find a station by name. */
    fun search(q: String) {
        query = q.trim(); if (query.isEmpty()) return
        tab = Tab.SEARCH; render()
    }

    private fun buildNow(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(18), dp(16), dp(12), dp(12))
        background = GradientDrawable().apply { setColor(0xFF161A2C.toInt()) }
        addView(logo.apply { scaleType = ImageView.ScaleType.FIT_CENTER; background = rounded(0xFF22283F.toInt(), 16); clipToOutline = true; setPadding(dp(10), dp(10), dp(10), dp(10)) },
            LinearLayout.LayoutParams(dp(124), dp(124)))
        addView(nowName.apply { textSize = 18f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(10), 0, 0) },
            LinearLayout.LayoutParams(MATCH, WRAP))
        addView(nowSong.apply { textSize = 14f; setTextColor(0xFFFFC46B.toInt()); gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0) },
            LinearLayout.LayoutParams(MATCH, WRAP))
        addView(nowDetails.apply { textSize = 12f; setTextColor(0xFF9AA0B8.toInt()); gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0) },
            LinearLayout.LayoutParams(MATCH, WRAP))
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0)
            addView(prevBtn.also { style(it, R.drawable.ms_prev, false); it.setOnClickListener { if (listenMode) Listen.skip(false) else step(false) } })
            addView(playBtn.also { style(it, R.drawable.ms_play, true); it.setOnClickListener { if (listenMode) Listen.playPause() else playPause() } })
            addView(nextBtn.also { style(it, R.drawable.ms_next, false); it.setOnClickListener { if (listenMode) Listen.skip(true) else step(true) } })
        })
        addView(favBtn.also {
            style(it, R.drawable.ic_heart, false)
            it.contentDescription = tr("Favourite")
            it.setOnClickListener { station?.let { s -> Radio.setFavourite(context, s, !Radio.isFavourite(context, s)); updateNow() } }
        }, LinearLayout.LayoutParams(dp(56), dp(56)).apply { topMargin = dp(10) })
        // Podcast speed: 0.75× → 2×.
        addView(speedBtn.apply {
            textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; visibility = GONE
            background = rounded(0x33FFFFFF, 999); setPadding(dp(14), dp(10), dp(14), dp(10)); minHeight = dp(48)
            setOnClickListener { Listen.nextSpeed(); updateNow() }
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(8) })
        // Sleep timer (5.0): Off → 15 → 30 → 45 → 60 minutes, then the sound pauses.
        addView(sleepBtn.apply {
            textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = rounded(0x33FFFFFF, 999); setPadding(dp(14), dp(10), dp(14), dp(10)); minHeight = dp(48)
            setOnClickListener { app.layby.core.SleepTimer.set(app.layby.core.SleepTimer.next(app.layby.core.SleepTimer.minutes.takeIf { app.layby.core.SleepTimer.minutesLeft() > 0 } ?: 0)); updateNow() }
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(8) })
    }

    private fun updateNow() {
        if (listenMode && Listen.current != null) { updateListenNow(); return }
        prevBtn.setImageResource(R.drawable.ms_prev); nextBtn.setImageResource(R.drawable.ms_next); speedBtn.visibility = GONE
        val s = station
        nowName.text = s?.name ?: tr("Radio")
        nowSong.text = RadioPlayer.errorText ?: RadioPlayer.song ?: if (s == null) tr("Pick a station on the right") else ""
        nowDetails.text = s?.details.orEmpty()
        if (s != null && logo.tag != s.logo) { logo.tag = s.logo; if (s.logo.isNotBlank()) Images.load(s.logo, logo) else logo.setImageResource(R.drawable.ms_radio) }
        if (s == null && logo.tag != "none") { logo.tag = "none"; logo.setImageResource(R.drawable.ms_radio) }
        val on = RadioPlayer.isOn
        playBtn.setImageResource(if (on) R.drawable.ms_pause else R.drawable.ms_play)
        favBtn.visibility = if (s == null) INVISIBLE else VISIBLE
        val left = app.layby.core.SleepTimer.minutesLeft()
        sleepBtn.text = if (left > 0) tr("Sleep timer: %1\$s min", left.toString()) else tr("Sleep timer: off")
        sleepBtn.visibility = if (s == null) GONE else VISIBLE
        favBtn.setImageResource(if (s != null && Radio.isFavourite(context, s)) R.drawable.ic_heart_filled else R.drawable.ic_heart)
    }

    private fun updateListenNow() {
        val it = Listen.current ?: return
        val pod = it.id.startsWith(Listen.PODCAST)
        nowName.text = it.title
        nowSong.text = it.subtitle
        val pos = Listen.positionMs / 1000; val dur = Listen.durationMs / 1000
        nowDetails.text = if (dur > 0) "%d:%02d / %d:%02d".format(pos / 60, pos % 60, dur / 60, dur % 60) else ""
        if (logo.tag != it.art) { logo.tag = it.art; if (it.art != null) Images.load(it.art, logo) else logo.setImageResource(if (pod) R.drawable.ms_mic else R.drawable.ms_music) }
        playBtn.setImageResource(if (Listen.isOn) R.drawable.ms_pause else R.drawable.ms_play)
        prevBtn.setImageResource(if (pod) R.drawable.ms_replay30 else R.drawable.ms_prev)
        nextBtn.setImageResource(if (pod) R.drawable.ms_forward30 else R.drawable.ms_next)
        favBtn.visibility = INVISIBLE
        speedBtn.visibility = if (pod) VISIBLE else GONE
        speedBtn.text = tr("Speed %1\$s×", if (Listen.speed % 1f == 0f) Listen.speed.toInt().toString() else Listen.speed.toString())
        val left = app.layby.core.SleepTimer.minutesLeft()
        sleepBtn.text = if (left > 0) tr("Sleep timer: %1\$s min", left.toString()) else tr("Sleep timer: off")
        sleepBtn.visibility = VISIBLE
    }

    /** Set by the car screen: opens a web page (a podcast's YouTube video) when parked. */
    var onOpenLink: ((String) -> Unit)? = null

    /** Set by the car screen: plays a podcast video (episode id, url, title, podcast, start); false = play its sound. */
    var onPlayVideo: ((String, String, String, String, Long) -> Boolean)? = null

    private fun playListen(items: List<Listen.Item>, i: Int) {
        listenMode = true
        Listen.play(context, items, i)
        updateNow(); if (visibility == VISIBLE) render()
    }

    /** Podcasts and your music come from the phone's database: read off the main thread ([fetch]), then drawn. */
    private fun <T> showDb(key: String, fetch: () -> T, build: (T) -> List<View>, empty: String) {
        val ready = dbData
        if (key == loadedFor && ready != null) {
            @Suppress("UNCHECKED_CAST") val rows = try { build(ready as T) } catch (_: Exception) { emptyList() }
            if (rows.isEmpty()) listBox.addView(label(empty, 15f, color = 0xFFDDDDDD.toInt()))
            rows.forEach { listBox.addView(it, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(6) }) }
            return
        }
        listBox.addView(label(tr("Loading…"), 15f, color = 0xFF9AA0B8.toInt()))
        loadedFor = key; dbData = null
        Net.io.execute {
            val d: Any = try { fetch() as Any } catch (_: Exception) { emptyList<Any>() }
            Net.main.post { if (loadedFor == key) { dbData = d; if (visibility == VISIBLE) render() } }
        }
    }
    private var dbData: Any? = null

    private fun itemRow(title: String, sub: String, art: String?, icon: Int, current: Boolean, extra: Pair<String, () -> Unit>? = null, onClick: () -> Unit): View = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(64)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = rounded(if (current) 0xFF2B3354.toInt() else 0xFF181C2E.toInt(), 12)
        addView(ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(0xFF22283F.toInt(), 10); clipToOutline = true
            if (art != null) Images.load(art, this) else { setImageResource(icon); setColorFilter(Color.WHITE); setPadding(dp(10), dp(10), dp(10), dp(10)) }
        }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { rightMargin = dp(12) })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(label(title, 16f, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            if (sub.isNotBlank()) addView(label(sub, 12f, color = 0xFF9AA0B8.toInt()).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (extra != null) addView(chipView(extra.first, false) { extra.second() }, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(8) })
        setOnClickListener { onClick() }
    }

    private fun renderPodcasts() {
        val f = feed
        val c = context
        if (f == null) {
            showDb("pods", { Podcasts.subscriptions(c) }, { subs: List<app.layby.core.db.Feed> ->
                subs.map { sub -> itemRow(sub.title, sub.author, sub.art.ifBlank { null }, R.drawable.ms_mic, false) { feed = sub; render() } }
            }, tr("No podcasts yet. On the phone: Layby › Explore › Podcasts, then Follow."))
        } else {
            listBox.addView(label("‹  " + f.title, 17f, bold = true).apply { setPadding(0, dp(4), 0, dp(8)); setOnClickListener { feed = null; render() } })
            showDb("pod:" + f.id, { Podcasts.episodes(c, f.id) }, { eps: List<app.layby.core.db.Episode> ->
                val items = eps.map { Podcasts.asItem(it, f) }
                eps.mapIndexed { i, e ->
                    val d = e.durationMs?.let { " · " + (it / 60_000) + " min" }.orEmpty()
                    val state = if (e.played) tr("Played") else if (e.positionMs > 0) tr("Started") else ""
                    val date = if (e.pubDate > 0) java.text.DateFormat.getDateInstance().format(java.util.Date(e.pubDate)) else ""
                    val video = Podcasts.isVideo(e)
                    itemRow(e.title, listOf(if (video) "▶ " + tr("Video") else "", date + d, state).filter { it.isNotBlank() }.joinToString(" · "), null,
                        R.drawable.ms_mic, Listen.current?.id == items[i].id,
                        // 6.1: the episode's own YouTube video, when its description links one (opens YouTube's page, parked only).
                        // otherwise a YouTube search for this episode (feeds like Tintoria's carry only the audio).
                        onOpenLink?.let { open -> Podcasts.youtubeFor(e, f.title).let { (yt, own) -> (if (own) tr("YouTube") else tr("Find on YouTube")) to { open(yt) } } }) {
                        val play = onPlayVideo
                        // 6.1: a video episode opens in the video player (the car screen only allows it when parked).
                        if (video && play != null && play(e.id, e.audioUrl, e.title, f.title, if (e.played) 0 else e.positionMs)) Unit else playListen(items, i)
                    }
                }
            }, tr("No episodes in this podcast."))
        }
    }

    private fun renderMusic() {
        val c = context
        showDb("music", { LocalMusic.all(c) }, { tracks: List<app.layby.core.db.Track> ->
            val items = tracks.map { LocalMusic.asItem(it) }
            tracks.mapIndexed { i, t -> itemRow(t.title, listOf(t.artist, t.album).filter { it.isNotBlank() }.joinToString(" · "), null, R.drawable.ms_music,
                Listen.current?.id == items[i].id) { playListen(items, i) } }
        }, tr("No music yet. On the phone: Layby › Explore › My music, then Add a folder."))
    }

    private fun render() {
        updateNow()
        val c = context
        listBox.removeAllViews()
        listBox.setPadding(dp(18), dp(14), dp(18), dp(20))
        listBox.addView(label(tr("Listen"), 22f, bold = true))
        listBox.addView(label(tr("Radio stations from around the world (Radio Browser), your podcasts and your music. Search stations with the keyboard button on the left."), 13f, color = 0xFF9AA0B8.toInt())
            .apply { setPadding(0, dp(4), 0, dp(6)) })

        val home = Radio.homeCountry()
        val chips = LinearLayout(c)
        fun chip(t: String, on: Boolean, click: () -> Unit) = chips.addView(chipView(t, on, click), LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(8) })
        // Each part follows its own switch in Sections.
        val radioOn = Tiles.on(c, "b:radio")
        if (!allowed(tab)) tab = firstTab()
        if (radioOn) chip(tr("Favourites"), tab == Tab.FAVOURITES) { tab = Tab.FAVOURITES; render() }
        if (radioOn) chip(tr("Recent"), tab == Tab.RECENT) { tab = Tab.RECENT; render() }
        if (Tiles.on(c, "b:podcasts")) chip(tr("Podcasts"), tab == Tab.PODCASTS) { tab = Tab.PODCASTS; feed = null; loadedFor = ""; render() }
        if (Tiles.on(c, "b:music")) chip(tr("My music"), tab == Tab.MUSIC) { tab = Tab.MUSIC; loadedFor = ""; render() }
        if (radioOn) chip(tr("Top in %1\$s", Radio.countryName(home)), tab == Tab.TOP) { tab = Tab.TOP; render() }
        if (radioOn) Radio.GENRES.forEach { g -> chip(g, tab == Tab.GENRE && genre == g) { tab = Tab.GENRE; genre = g; render() } }
        if (tab == Tab.SEARCH) chip("“$query”", true) {}
        listBox.addView(HorizontalScrollView(c).apply { isHorizontalScrollBarEnabled = false; addView(chips) }, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(8) })

        when (tab) {
            Tab.FAVOURITES -> show(Radio.favourites(c), tr("No favourites yet: tap ♥ on a station to keep it here. Next and previous on the steering wheel move through your favourites."))
            Tab.RECENT -> show(Radio.recent(c), tr("Stations you play show up here."))
            Tab.PODCASTS -> renderPodcasts()
            Tab.MUSIC -> renderMusic()
            else -> {
                val key = when (tab) { Tab.TOP -> "top:$home"; Tab.GENRE -> "genre:$genre:$home"; else -> "search:$query" }
                if (key == loadedFor && !loading) { show(list, if (tab == Tab.SEARCH) tr("No station found. Try fewer words or another spelling.") else tr("No stations found.")); return }
                listBox.addView(label(tr("Loading stations…"), 15f, color = 0xFF9AA0B8.toInt()))
                if (loading && key == loadedFor) return
                loading = true; loadedFor = key
                val t = tab; val g = genre; val q = query
                Net.io.execute {
                    val r = when (t) {
                        Tab.TOP -> Radio.top(home)
                        Tab.GENRE -> Radio.genre(g ?: "pop", home).ifEmpty { Radio.genre(g ?: "pop", null) }
                        else -> Radio.search(q)
                    }
                    Net.main.post { if (loadedFor == key) { list = r; loading = false; if (visibility == VISIBLE) render() } }
                }
            }
        }
    }

    private fun show(stations: List<Radio.Station>, empty: String) {
        if (stations.isEmpty()) { listBox.addView(label(empty, 15f, color = 0xFFDDDDDD.toInt())); return }
        stations.forEach { s -> listBox.addView(stationRow(s, stations), LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(6) }) }
    }

    private fun stationRow(s: Radio.Station, from: List<Radio.Station>): View = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(64)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        val current = s.id == station?.id
        background = rounded(if (current) 0xFF2B3354.toInt() else 0xFF181C2E.toInt(), 12)
        addView(ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER; background = rounded(0xFF22283F.toInt(), 10); clipToOutline = true
            setPadding(dp(4), dp(4), dp(4), dp(4))
            if (s.logo.isNotBlank()) Images.load(s.logo, this) else setImageResource(R.drawable.ms_radio)
        }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { rightMargin = dp(12) })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(label(s.name, 16f, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            if (s.hasVideo || s.details.isNotBlank()) addView(label("", 12f, color = 0xFF9AA0B8.toInt()).apply {
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                // 6.1: a green "Video" mark for stations that also have a picture.
                text = if (!s.hasVideo) s.details else android.text.SpannableStringBuilder().apply {
                    append("▶ " + tr("Video"), android.text.style.ForegroundColorSpan(0xFF4AC07A.toInt()), 0)
                    if (s.details.isNotBlank()) append(" · " + s.details)
                }
            })
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        val fav = Radio.isFavourite(context, s)
        addView(ImageView(context).apply {
            setImageResource(if (fav) R.drawable.ic_heart_filled else R.drawable.ic_heart)
            setColorFilter(if (fav) 0xFFFF6B81.toInt() else 0xFFB0B4C8.toInt())
            setPadding(dp(14), dp(14), dp(14), dp(14))
            contentDescription = tr("Favourite")
            setOnClickListener { Radio.setFavourite(context, s, !fav) }
        }, LinearLayout.LayoutParams(dp(56), dp(56)))
        setOnClickListener {
            if (current && isPlaying) return@setOnClickListener
            // 6.1: a station with a picture opens in the video player when parked; otherwise its sound plays.
            val pv = onPlayVideo
            if (s.hasVideo && pv != null && pv("radio_" + s.id, s.url, s.name, tr("Radio"), 0)) { RadioPlayer.pause(); return@setOnClickListener }
            play(s, from)
        }
    }

    // ---------- small helpers ----------

    private fun chipView(t: String, on: Boolean, onClick: () -> Unit) = TextView(context).apply {
        text = t; textSize = 15f; setTypeface(typeface, Typeface.BOLD)
        setTextColor(if (on) Color.BLACK else Color.WHITE)
        background = rounded(if (on) 0xFFFFC46B.toInt() else 0x33FFFFFF, 999)
        setPadding(dp(16), dp(10), dp(16), dp(10))
        setOnClickListener { onClick() }
    }

    private fun roundBtn(res: Int, big: Boolean, onClick: () -> Unit) = ImageView(context).apply { style(this, res, big); setOnClickListener { onClick() } }

    private fun style(v: ImageView, res: Int, big: Boolean) {
        v.setImageResource(res)
        v.setColorFilter(Color.WHITE)
        val s = if (big) 72 else 56
        v.layoutParams = LinearLayout.LayoutParams(dp(s), dp(s)).apply { setMargins(dp(6), 0, dp(6), 0) }
        v.background = rounded(if (big) 0xFFE94560.toInt() else 0x33FFFFFF, 999)
        v.setPadding(dp(if (big) 18 else 14), dp(if (big) 18 else 14), dp(if (big) 18 else 14), dp(if (big) 18 else 14))
    }

    private fun label(t: String, size: Float, bold: Boolean = false, color: Int = Color.WHITE) = TextView(context).apply {
        text = t; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private fun rounded(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private companion object {
        const val MATCH = LayoutParams.MATCH_PARENT
        const val WRAP = LayoutParams.WRAP_CONTENT
    }
}
