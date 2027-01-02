package app.layby.tv

import app.layby.tr
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import androidx.media3.common.C
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import app.layby.CarLog
import app.layby.Images
import app.layby.Net
import app.layby.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Live TV, used both on the car screen and in the phone app.
 * Home: continue watching, favourites, folders, then countries. Inside: lists with back and home buttons.
 * Player: full screen in landscape; in portrait the picture sits on top with details and channels below.
 */
@SuppressLint("ViewConstructor")
class TvView(ctx: Context, private val openWeb: (String, Boolean) -> Unit) : FrameLayout(ctx) {

    // ----- browsing -----
    private val browse = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val header = LinearLayout(ctx)
    private val headerTitle = TextView(ctx)
    private val headerCount = TextView(ctx)
    private val chipsScroll = HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false }
    private val homeScroll = ScrollView(ctx)
    private val homeCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val pageList = ListView(ctx)

    // ----- player -----
    private val playerArea = FrameLayout(ctx).apply { setBackgroundColor(BG); visibility = GONE }
    private val videoBox = FrameLayout(ctx).apply { setBackgroundColor(Color.BLACK) }
    private val texture = TextureView(ctx)
    private val subtitleView = SubtitleView(ctx)
    private val fullOverlay = FrameLayout(ctx)
    private val miniOverlay = FrameLayout(ctx)
    private val fullTitle = TextView(ctx)
    private val fullSub = TextView(ctx)
    private val fullButtons = LinearLayout(ctx).apply { gravity = Gravity.CENTER }
    // 6.0 (#50): the timeline of films and episodes in full screen (declared before the player is built)
    private var seekRow: LinearLayout? = null
    private val seekBar = android.widget.SeekBar(ctx)
    private val seekNow = TextView(ctx)
    private val seekLength = TextView(ctx)
    private var seeking = false
    private val statusLine = TextView(ctx)
    private val panel = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BG) }
    private val panelHead = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val zapList = ListView(ctx)
    private val sheet = FrameLayout(ctx).apply { visibility = GONE }
    private var player: TvPlayer? = null
    private var videoW = 16; private var videoH = 9

    // ----- hooks for the phone app (null in the car) -----
    /** 0 = browsing, 1 = picture on top (portrait), 2 = full screen. */
    var onPlayerMode: ((Int) -> Unit)? = null
    /** Ask the phone to turn sideways (true) or back upright (false). */
    var onFullScreen: ((Boolean) -> Unit)? = null
    var onCast: ((Channel, String) -> Unit)? = null
    var onExternal: ((Channel, String) -> Unit)? = null
    var onOpenRecording: ((Recording) -> Unit)? = null
    var onNeedExactAlarms: (() -> Unit)? = null

    private var playList: List<Channel> = emptyList()
    private var fullRequested = false
    private var mode = 0
    /** The player fills the whole car screen (mode 2), not a window beside the list. */
    val isPlayerFull: Boolean get() = mode == 2

    /** null = home; "country:IT", "folder:<name>", "fav", "recent", "search:<q>", "recordings" */
    private var page: String? = null
    private var group: String? = null

    private val listener: () -> Unit = { if (!isPlaying) render() }
    private val vodListener: () -> Unit = { if (!isPlaying && (page == null || page!!.startsWith("vod"))) render() }
    /** 5.1 Films & series: sort of the list ("added", "az", "rating", "year"). */
    private var vodSort = "added"
    private var lastVodSig = ""
    /** On the phone: open Layby Premium (on the car the phone is asked). */
    var onPremium: (() -> Unit)? = null
    private val recListener: () -> Unit = { if (!isPlaying && (page == "recordings" || page == null)) render() }
    private val ticker = object : Runnable {
        override fun run() { if (!isPlaying && page?.startsWith("vod") != true) render(); postDelayed(this, 60_000) }
    }
    private val hideOverlays = Runnable { fullOverlay.visibility = GONE; miniOverlay.visibility = GONE }
    /** Updates the timeline once a second while the full-screen controls show a film or an episode. */
    private val seekTick: Runnable = Runnable {
        val row = seekRow ?: return@Runnable
        val ex = player?.player
        val vod = player?.channel?.key?.startsWith("vod:") == true
        val d = try { ex?.duration ?: 0L } catch (_: Exception) { 0L }
        val show = vod && mode == 2 && fullOverlay.visibility == VISIBLE && d > 0 && d != androidx.media3.common.C.TIME_UNSET
        row.visibility = if (show) VISIBLE else GONE
        if (!show) return@Runnable
        if (!seeking) {
            val pos = try { ex?.currentPosition ?: 0L } catch (_: Exception) { 0L }
            seekBar.progress = ((pos * 1000) / d).toInt().coerceIn(0, 1000)
            seekNow.text = clock(pos)
        }
        seekLength.text = clock(d)
        postDelayed(seekTick, 1000)
    }


    init {
        setBackgroundColor(BG)
        buildHeader()
        browse.addView(header, LinearLayout.LayoutParams(MATCH, WRAP))
        browse.addView(chipsScroll, LinearLayout.LayoutParams(MATCH, WRAP))
        homeScroll.addView(homeCol, FrameLayout.LayoutParams(MATCH, WRAP))
        browse.addView(homeScroll, LinearLayout.LayoutParams(MATCH, 0, 1f))
        pageList.apply { divider = null; dividerHeight = 0; selector = rounded(0x14FFFFFF, 0f); visibility = GONE; setPadding(0, 0, 0, dp(24)); clipToPadding = false }
        browse.addView(pageList, LinearLayout.LayoutParams(MATCH, 0, 1f))
        addView(browse, FrameLayout.LayoutParams(MATCH, MATCH))
        buildPlayer()
        addView(playerArea, FrameLayout.LayoutParams(MATCH, MATCH))
        addView(sheet, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        TvRepo.addListener(listener)
        TvRecorder.listeners.add(recListener)
        TvRepo.ensureLoaded(context)
        VodRepo.addListener(vodListener)
        if (app.layby.Premium.unlocked(context)) VodRepo.ensureLoaded(context)
        render()
        postDelayed(ticker, 60_000)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        post { if (isPlaying) layoutPlayer() }
    }

    override fun onDetachedFromWindow() {
        TvRepo.removeListener(listener)
        TvRecorder.listeners.remove(recListener)
        VodRepo.removeListener(vodListener)
        removeCallbacks(ticker)
        player?.release(); player = null
        super.onDetachedFromWindow()
    }

    // ---------- public ----------

    val isPlaying get() = playerArea.visibility == VISIBLE

    /** The channel on screen for the car's displays: its name, what's on now, its logo. */
    val nowInfo: app.layby.NowInfo? get() {
        val ch = player?.channel ?: return null
        if (!isPlaying) return null
        val prog = try { Epg.now(ch)?.title } catch (_: Exception) { null }
        return app.layby.NowInfo(player?.isPaused == false, prog ?: ch.name, if (prog != null) ch.name else app.layby.tr("Live TV"), ch.logo.ifBlank { null })
    }

    /** Returns false when there is nothing to go back to inside TV. */
    fun back(): Boolean {
        app.layby.CarLog.add(context, "tv back (playing=$isPlaying, mode=$mode, page=${page != null})")
        if (sheet.visibility == VISIBLE) { sheet.visibility = GONE; return true }
        if (isPlaying) {
            if (mode == 2 && fullRequested && onFullScreen != null) setFull(false) else closePlayer()
            return true
        }
        if (page != null) {
            // 5.1: a films & series page opened from the "Films & series" hub goes back to the hub
            page = if (vodHub && page != "vod" && page!!.startsWith("vod")) "vod" else null
            if (page == null) vodHub = false
            group = null; render(); return true
        }
        return false
    }

    /** 5.1: the country picked among the films and series (null = all). */
    private var vodCountry: String? = null

    /** 5.1: the page opened from the car home's "Films & series" tile, so its pages go back to it. */
    private var vodHub = false

    /** Opens Films & series on their own (the car home's tile, the phone's launchpad). */
    fun openVod() { if (isPlaying) closePlayer(); sheet.visibility = GONE; vodHub = true; page = "vod"; group = null; render() }

    /** A film or series picked on the phone (Find a film or series): its page in Films & series. False when it's gone. */
    fun openVodItem(key: String): Boolean {
        val v = VodRepo.find(key) ?: return false
        openVod(); vodSheet(v); return true
    }

    fun home() { app.layby.CarLog.add(context, "tv home (playing=$isPlaying)"); sheet.visibility = GONE; if (isPlaying) closePlayer(); page = null; vodHub = false; group = null; render() }

    fun openPage(p: String) { if (isPlaying) closePlayer(); page = p; group = null; render() }

    fun search(q: String) = openPage("search:$q")


    /** Simple controls: play a channel picked in the car's own list, and step through that list. */
    fun playFrom(ch: Channel, list: List<Channel>) = play(ch, list)
    fun stepChannel(delta: Int) = step(delta)

    fun playPause() { player?.togglePause() }
    /** Explicit play or pause from the car (a toggle would start what the car asked to stop). */
    fun setPlaying(on: Boolean) { val p = player ?: return; if (p.isPaused == on) p.togglePause() }
    fun pause() { player?.pause() }

    /** Live TV was left (another screen, the app closed, the car disconnected): close the stream for real. */
    fun leave() { player?.park() }

    // ---------- browsing ----------

    private fun buildHeader() {
        header.apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(18), dp(10))
            addView(iconButton(R.drawable.ic_back) { post { back() } }, LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(iconButton(R.drawable.ic_home) { home() }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { leftMargin = dp(8) })
            addView(headerTitle.apply {
                textSize = 21f; setTextColor(TEXT); typeface = Typeface.DEFAULT_BOLD; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(14), 0, dp(8), 0)
            }, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(headerCount.apply { textSize = 13f; setTextColor(MUTED) })
        }
    }

    fun render() {
        if (page == "vod") {
            header.visibility = VISIBLE; chipsScroll.visibility = GONE; pageList.visibility = GONE
            homeScroll.visibility = VISIBLE
            headerTitle.text = tr("Films & series"); headerCount.text = ""; headerCount.setOnClickListener(null)
            homeCol.removeAllViews()
            renderVodHome(standalone = true)
            homeCol.addView(View(context), LinearLayout.LayoutParams(1, dp(28)))
        } else if (page == null) {
            header.visibility = GONE; chipsScroll.visibility = GONE; pageList.visibility = GONE
            homeScroll.visibility = VISIBLE
            renderHome()
        } else {
            header.visibility = VISIBLE; homeScroll.visibility = GONE; pageList.visibility = VISIBLE
            renderPage(page!!)
        }
    }

    private fun renderHome() {
        val c = context
        homeCol.removeAllViews()
        val sources = TvSources.all(c)
        val chans = TvRepo.channels
        homeCol.addView(statusChip(), LinearLayout.LayoutParams(WRAP, WRAP).apply { setMargins(dp(20), dp(16), dp(20), 0) })

        if (sources.isEmpty() || chans.isEmpty()) {
            homeCol.addView(emptyState(sources.isEmpty()), LinearLayout.LayoutParams(MATCH, WRAP))
            return
        }
        val byKey = chans.associateBy { it.key }
        val recents = TvRepo.recents(c).mapNotNull { byKey[it] }
        val favs = TvRepo.favourites(c).mapNotNull { byKey[it] }
        if (recents.isNotEmpty()) homeCol.addView(row(tr("Continue watching"), recents) { openPage("recent") })
        if (favs.isNotEmpty()) homeCol.addView(row(tr("Favourites"), favs) { openPage("fav") })
        TvRepo.folders(c).forEach { (name, keys) ->
            val list = keys.mapNotNull { byKey[it] }
            if (list.isNotEmpty()) homeCol.addView(row(name, list) { openPage("folder:$name") })
        }

        val recs = TvRecorder.all(c)
        val busy = recs.count { it.status == TvRecorder.RECORDING }
        val planned = recs.count { it.status == TvRecorder.SCHEDULED }
        val saved = recs.count { it.status == TvRecorder.DONE }
        if (recs.isNotEmpty()) {
            homeCol.addView(sectionTitle("Recordings"))
            homeCol.addView(listRow("⏺", "Recordings", listOfNotNull(
                if (busy > 0) tr("%1\$s recording now", busy) else null, if (planned > 0) "$planned planned" else null, if (saved > 0) "$saved saved" else null,
            ).joinToString(" · ")) { openPage("recordings") })
        }

        renderVodHome()

        homeCol.addView(sectionTitle("Countries"))
        TvRepo.byCountry().forEach { (code, list) ->
            homeCol.addView(listRow(Countries.flag(code), Countries.name(code), "${list.size} channels") { openPage("country:$code") })
        }
        homeCol.addView(View(c), LinearLayout.LayoutParams(1, dp(28)))
    }

    private fun statusChip(): View = text(sourcesSummary(), 12f, color = 0xFFC9CAD4.toInt()).apply {
        val bad = TvSources.status(context).values.any { !it.ok }
        setCompoundDrawablesRelativeWithIntrinsicBounds(GradientDrawable().apply {
            shape = GradientDrawable.OVAL; setColor(if (TvRepo.loading) 0xFFE0B64A.toInt() else if (bad) 0xFFE0794A.toInt() else 0xFF4AC07A.toInt()); setSize(dp(8), dp(8))
        }, null, null, null)
        compoundDrawablePadding = dp(8)
        background = rounded(CARD, dp(999).toFloat()); setPadding(dp(12), dp(7), dp(14), dp(7))
    }

    /** On the phone: a button straight to the IPTV playlists (on the car the text says where to find them). */
    var onAddSources: (() -> Unit)? = null

    private fun emptyState(noSources: Boolean): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(28), dp(24), dp(24))
        addView(text(if (noSources) tr("Add your playlists to start") else if (TvRepo.loading) tr("Loading your channels…") else tr("No channels found"), 24f, bold = true))
        addView(text(
            if (noSources) (if (onAddSources != null) tr("Only playlists you have the rights to (M3U link or Xtream login). If one stops working, the next takes over by itself.")
                else tr("On your phone, open Layby → Explore → IPTV playlists, and add a playlist you have the rights to (M3U link or Xtream login). If one stops working, the next takes over by itself."))
            else if (TvRepo.loading) tr("Downloading channels, logos and the TV guide. The first time can take a minute.")
            else tr("Check your sources on the phone: %1\$s", TvRepo.lastError),
            15f, color = MUTED).apply { setPadding(0, dp(10), 0, dp(20)) })
        val add = onAddSources
        if (noSources && add != null) addView(text("+  " + tr("Add a playlist"), 17f, bold = true).apply {
            gravity = Gravity.CENTER; setPadding(dp(20), dp(14), dp(20), dp(14))
            background = rounded(0xFFE5445F.toInt(), dp(16).toFloat()); setOnClickListener { add() }
        }, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    /** A row of small logo squares; "See all" opens the full list. */
    private fun row(title: String, list: List<Channel>, seeAll: () -> Unit): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(sectionTitle(title), LinearLayout.LayoutParams(0, WRAP, 1f))
            if (list.size > 4) addView(text(tr("See all"), 13f, bold = true, color = MUTED).apply {
                setPadding(dp(12), dp(18), dp(20), dp(8)); setOnClickListener { seeAll() }
            })
        })
        val r = LinearLayout(context).apply { setPadding(dp(20), 0, dp(12), 0) }
        list.take(30).forEach { ch -> r.addView(smallTile(ch, list), LinearLayout.LayoutParams(dp(96), WRAP).apply { rightMargin = dp(12) }) }
        addView(HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(r) })
    }

    private fun smallTile(ch: Channel, list: List<Channel>): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(logoSquare(ch, 96), LinearLayout.LayoutParams(dp(96), dp(96)))
        addView(text(ch.name, 12f, bold = true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(6), 0, 0) })
        Epg.now(ch)?.let { addView(text(it.title, 11f, color = MUTED).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }) }
        setOnClickListener { play(ch, list) }
        setOnLongClickListener { TvRepo.toggleFavourite(context, ch.key); render(); true }
    }

    /** One line with an emoji (flag) or icon, a title, a detail and a chevron. */
    private fun listRow(emoji: String, title: String, sub: String, onClick: () -> Unit): View = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(20), dp(10), dp(16), dp(10))
        addView(text(emoji, 24f).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(40), WRAP))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0)
            addView(text(title, 16f, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            if (sub.isNotBlank()) addView(text(sub, 13f, color = MUTED).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        addView(ImageView(context).apply { setImageResource(R.drawable.ic_chevron); alpha = 0.5f }, LinearLayout.LayoutParams(dp(22), dp(22)))
        isClickable = true
        background = rounded(0x00000000, 0f)
        setOnClickListener { onClick() }
    }

    private fun renderPage(p: String) {
        val c = context
        headerCount.setOnClickListener(null)
        if (p == "recordings") { renderRecordings(); return }
        if (p.startsWith("vod")) { renderVodPage(p); return }
        val (title, list) = when {
            p.startsWith("country:") -> p.removePrefix("country:").let { code -> "${Countries.flag(code)}  ${Countries.name(code)}" to TvRepo.channels.filter { it.country == code } }
            p.startsWith("folder:") -> p.removePrefix("folder:").let { n -> n to TvRepo.folders(c)[n].orEmpty().mapNotNull { TvRepo.find(it) } }
            p == "fav" -> "Favourites" to TvRepo.favourites(c).mapNotNull { TvRepo.find(it) }
            p == "recent" -> tr("Continue watching") to TvRepo.recents(c).mapNotNull { TvRepo.find(it) }
            p.startsWith("search:") -> p.removePrefix("search:").let { q -> "“$q”" to TvRepo.search(q) }
            else -> "Channels" to emptyList()
        }
        headerTitle.text = title
        val groups = list.flatMap { it.groups }.distinct()
        if (p.startsWith("country:") && groups.size > 1) {
            val chips = LinearLayout(c).apply { setPadding(dp(16), dp(2), dp(16), dp(10)) }
            (listOf("All") + groups).forEach { g ->
                val selected = (g == "All" && group == null) || g == group
                chips.addView(text(g, 13f, bold = selected, color = if (selected) BG else 0xFFC9CAD4.toInt()).apply {
                    background = rounded(if (selected) TEXT else CARD, dp(10).toFloat())
                    setPadding(dp(14), dp(9), dp(14), dp(9))
                    setOnClickListener { group = if (g == "All") null else g; render() }
                }, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(8) })
            }
            chipsScroll.removeAllViews(); chipsScroll.addView(chips); chipsScroll.visibility = VISIBLE
        } else chipsScroll.visibility = GONE
        val shown = list.filter { group == null || group in it.groups }
        headerCount.text = "${shown.size} channels"
        if (p.startsWith("search:") && app.layby.Premium.unlocked(c)) {
            val q = p.removePrefix("search:")
            val n = vodSearch(q).size
            if (n > 0) headerCount.text = "${shown.size} channels · " + tr("%1\$s films and series", n) + " ›"
            headerCount.setOnClickListener(if (n > 0) View.OnClickListener { openPage("vod:search:$q") } else null)
        } else headerCount.setOnClickListener(null)
        pageList.adapter = ChannelAdapter(shown, null, showWhere = !p.startsWith("country:")) { ch -> play(ch, shown) }
    }

    // ---------- channel list rows ----------

    private inner class ChannelAdapter(val items: List<Channel>, val currentKey: (() -> String?)?, val showWhere: Boolean = false, val onPick: (Channel) -> Unit) : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(p: Int) = items[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, convert: View?, parent: ViewGroup?): View {
            val ch = items[p]
            val v = (convert as? ChannelRow) ?: ChannelRow()
            v.bind(ch, currentKey?.invoke() == ch.key, showWhere)
            v.setOnClickListener { onPick(ch) }
            v.setOnLongClickListener { TvRepo.toggleFavourite(context, ch.key); notifyDataSetChanged(); true }
            return v
        }
    }

    private inner class ChannelRow : LinearLayout(context) {
        val logo = logoSquare(null, 56)
        val name = text("", 15f, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        val sub = text("", 13f, color = MUTED).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        val loc = text("", 12f, color = 0xFF7FA7E8.toInt()).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        val bar = FrameLayout(context).apply { background = rounded(0xFF2E3040.toInt(), dp(2).toFloat()) }
        val fill = View(context).apply { background = rounded(ACCENT, dp(2).toFloat()) }
        val heart = ImageView(context).apply { setImageResource(R.drawable.ic_heart_filled); alpha = 0.8f }

        init {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            addView(logo, LinearLayout.LayoutParams(dp(56), dp(56)))
            bar.addView(fill, FrameLayout.LayoutParams(0, MATCH))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(8), 0)
                addView(name); addView(sub); addView(loc)
                addView(bar, LinearLayout.LayoutParams(dp(120), dp(3)).apply { topMargin = dp(6) })
            }, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(heart, LinearLayout.LayoutParams(dp(18), dp(18)))
        }

        fun bind(ch: Channel, current: Boolean, showWhere: Boolean) {
            loc.visibility = if (showWhere) VISIBLE else GONE
            if (showWhere) loc.text = where(ch)
            setLogo(logo, ch)
            name.text = ch.name
            name.setTextColor(if (current) ACCENT else TEXT)
            val now = Epg.now(ch)
            sub.text = now?.let { tr("%1\$s · until %2\$s", it.title, hm(it.stop)) } ?: ch.group
            bar.visibility = if (now != null) VISIBLE else GONE
            if (now != null) fill.layoutParams = FrameLayout.LayoutParams((dp(120) * now.progress()).toInt(), MATCH)
            heart.visibility = if (TvRepo.isFavourite(context, ch.key)) VISIBLE else GONE
            setBackgroundColor(if (current) 0x1AE94560 else 0)
        }
    }

    // ---------- logos ----------

    /** A rounded square holding the channel logo, on a light or dark backdrop depending on the logo. */
    private inner class LogoBox(sizeDp: Int) : FrameLayout(context) {
        val initials = text("", if (sizeDp > 70) 18f else 14f, bold = true, color = MUTED).apply { gravity = Gravity.CENTER }
        val img = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        val plate = rounded(PLATE_DARK, dp(if (sizeDp > 70) 16 else 12).toFloat())
        init {
            background = plate
            clipToOutline = true
            addView(initials, FrameLayout.LayoutParams(MATCH, MATCH))
            val pad = dp(sizeDp) / 8
            img.setPadding(pad, pad, pad, pad)
            addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
        }
    }

    private fun logoSquare(ch: Channel?, sizeDp: Int): LogoBox = LogoBox(sizeDp).also { if (ch != null) setLogo(it, ch) }

    private fun setLogo(box: LogoBox, ch: Channel) {
        box.initials.text = ch.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.uppercase()
        box.initials.visibility = VISIBLE
        box.plate.setColor(PLATE_DARK)
        val url = Logos.forChannel(ch)
        Images.load(url, box.img) { bmp ->
            box.initials.visibility = GONE
            box.plate.setColor(plateFor(url, bmp))
        }
    }

    /** Dark logos on transparent backgrounds get a light plate; everything else stays dark. */
    private fun plateFor(url: String, b: Bitmap): Int = PLATES.getOrPut(url) {
        if (!b.hasAlpha()) return@getOrPut PLATE_DARK
        var lum = 0.0; var n = 0; var transparent = 0; var total = 0
        val sx = maxOf(1, b.width / 24); val sy = maxOf(1, b.height / 24)
        var y = 0
        while (y < b.height) {
            var x = 0
            while (x < b.width) {
                val p = try { b.getPixel(x, y) } catch (e: Exception) { 0 }
                total++
                if (Color.alpha(p) > 140) { lum += (0.299 * Color.red(p) + 0.587 * Color.green(p) + 0.114 * Color.blue(p)) / 255; n++ }
                else transparent++
                x += sx
            }
            y += sy
        }
        if (n == 0 || transparent < total / 10) PLATE_DARK else if (lum / n < 0.42) PLATE_LIGHT else PLATE_DARK
    }

    // ---------- 5.1 Films & series (from the playlists that offer them; Premium) ----------

    private fun renderVodHome(standalone: Boolean = false) {
        val c = context
        if (!app.layby.Premium.unlocked(c)) {
            if (!standalone) homeCol.addView(sectionTitle(tr("Films & series")))
            homeCol.addView(listRow("🎬", tr("Films & series from your playlists"), tr("Part of Layby Premium: genres, ratings, watch later and downloads")) { askPremium() })
            return
        }
        val movies = VodRepo.movies; val series = VodRepo.series
        val saved = VodDownloads.all(c)
        if (movies.isEmpty() && series.isEmpty() && saved.isEmpty()) {
            if (VodRepo.loading) { if (!standalone) homeCol.addView(sectionTitle(tr("Films & series"))); homeCol.addView(listRow("⏳", tr("Loading films and series…"), "") {}) }
            else if (standalone) homeCol.addView(listRow("🎬", tr("No films or series yet"),
                tr("They come from IPTV playlists that offer them. On the phone: Live TV › IPTV playlists › Films & series to load.")) {})
            return
        }
        val byKey = (movies + series).associateBy { it.key }
        val recent = VodRepo.recents(c).mapNotNull { byKey[it] }
        val later = VodRepo.later(c).mapNotNull { byKey[it] }
        if (recent.isNotEmpty()) homeCol.addView(posterRow(tr("Keep watching"), recent) { openPage("vod:recent") })
        if (later.isNotEmpty()) homeCol.addView(posterRow(tr("Watch later"), later) { openPage("vod:later") })
        if (!standalone) homeCol.addView(sectionTitle(tr("Films & series")))
        if (movies.isNotEmpty()) homeCol.addView(listRow("🎬", tr("Films"), tr("%1\$s films", movies.size)) { openPage("vod:movie") })
        if (series.isNotEmpty()) homeCol.addView(listRow("📺", tr("Series"), tr("%1\$s series", series.size)) { openPage("vod:series") })
        val favs = VodRepo.favourites(c).count { it in byKey }
        if (favs > 0) homeCol.addView(listRow("♥", tr("Favourite films and series"), "$favs") { openPage("vod:fav") })
        if (saved.isNotEmpty()) homeCol.addView(listRow("⬇", tr("Downloads"), tr("%1\$s saved on the phone", saved.size)) { openPage("vod:downloads") })
    }

    private fun askPremium() { val p = onPremium; if (p != null) p() else app.layby.Premium.askOnPhone(context) }

    private fun vodSearch(q: String): List<VodItem> {
        val n = q.trim().lowercase(); if (n.isEmpty()) return emptyList()
        return VodRepo.all().filter { it.name.lowercase().contains(n) || it.category.lowercase().contains(n) }
    }

    private fun posterRow(title: String, list: List<VodItem>, seeAll: () -> Unit): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(sectionTitle(title), LinearLayout.LayoutParams(0, WRAP, 1f))
            if (list.size > 4) addView(text(tr("See all"), 13f, bold = true, color = MUTED).apply { setPadding(dp(12), dp(18), dp(20), dp(8)); setOnClickListener { seeAll() } })
        })
        val r = LinearLayout(context).apply { setPadding(dp(20), 0, dp(12), 0) }
        list.take(30).forEach { v ->
            r.addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                val img = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(CARD, dp(10).toFloat()); clipToOutline = true }
                addView(img, LinearLayout.LayoutParams(dp(96), dp(140)))
                Images.load(v.poster.ifBlank { null }, img)
                addView(text(VodRepo.cleanName(v.name), 12f, bold = true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(6), 0, 0) })
                setOnClickListener { vodSheet(v) }
            }, LinearLayout.LayoutParams(dp(96), WRAP).apply { rightMargin = dp(12) })
        }
        addView(HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(r) })
    }

    private fun renderVodPage(p: String) {
        val c = context
        if (!app.layby.Premium.unlocked(c)) { page = null; askPremium(); render(); return }
        if (p == "vod:downloads") { renderDownloads(); return }
        val byKey by lazy { VodRepo.all().associateBy { it.key } }
        val (title, base) = when {
            p == "vod:movie" -> tr("Films") to VodRepo.movies
            p == "vod:series" -> tr("Series") to VodRepo.series
            p == "vod:later" -> tr("Watch later") to VodRepo.later(c).mapNotNull { byKey[it] }
            p == "vod:recent" -> tr("Keep watching") to VodRepo.recents(c).mapNotNull { byKey[it] }
            p == "vod:fav" -> tr("Favourite films and series") to VodRepo.favourites(c).mapNotNull { byKey[it] }
            p.startsWith("vod:search:") -> p.removePrefix("vod:search:").let { "“$it”" to vodSearch(it) }
            else -> tr("Films & series") to emptyList()
        }
        headerTitle.text = title
        val ordered = p == "vod:later" || p == "vod:recent"
        // Chips: how to sort, then the playlist's categories (often genres or countries), biggest first.
        val chips = LinearLayout(c).apply { setPadding(dp(16), dp(2), dp(16), dp(10)) }
        fun chip(label: String, on: Boolean, click: () -> Unit) = chips.addView(text(label, 13f, bold = on, color = if (on) BG else 0xFFC9CAD4.toInt()).apply {
            background = rounded(if (on) TEXT else CARD, dp(10).toFloat()); setPadding(dp(14), dp(9), dp(14), dp(9)); setOnClickListener { click() }
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(8) })
        if (!ordered) listOf("added" to tr("Newest"), "az" to tr("A–Z"), "rating" to tr("Top rated"), "year" to tr("Year")).forEach { (k, l) ->
            chip(l, vodSort == k) { vodSort = k; render() }
        }
        // 5.1: country / language (from the category's "IT | …" prefix), then the genres of that country.
        val countries = base.groupingBy { VodRepo.countryOf(it.category) }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
        if (vodCountry != null && vodCountry !in countries) vodCountry = null
        if (countries.size > 1) countries.take(12).forEach { k ->
            chip(Countries.flag(k) + (if (k == "OTHER") " " + tr("Other") else ""), vodCountry == k) { vodCountry = if (vodCountry == k) null else k; group = null; render() }
        }
        val inCountry = if (vodCountry == null) base else base.filter { VodRepo.countryOf(it.category) == vodCountry }
        val cats = inCountry.groupingBy { it.category }.eachCount().filterKeys { it.isNotBlank() }.entries.sortedByDescending { it.value }.take(40).map { it.key }
        if (cats.size > 1) { chip(tr("All"), group == null) { group = null; render() }; cats.forEach { g -> chip(VodRepo.labelOf(g), group == g) { group = g; render() } } }
        chipsScroll.removeAllViews(); chipsScroll.addView(chips); chipsScroll.visibility = VISIBLE
        var shown = inCountry.filter { group == null || it.category == group }
        if (!ordered) shown = when (vodSort) {
            "az" -> shown.map { VodRepo.cleanName(it.name).lowercase() to it }.sortedBy { it.first }.map { it.second }
            "rating" -> shown.map { (VodInfo.cached(it)?.imdbRating?.toDoubleOrNull() ?: VodInfo.cached(it)?.tmdbRating?.toDoubleOrNull() ?: it.rating.toDoubleOrNull() ?: 0.0) to it }
                .sortedByDescending { it.first }.map { it.second }
            "year" -> shown.sortedByDescending { it.year }
            else -> shown.sortedByDescending { it.added }
        }
        headerCount.text = "${shown.size}"
        // Same page and order as before (new data arrived): keep the place in the list.
        val sig = "$p|$vodSort|$group|$vodCountry"
        val keep = if (sig == lastVodSig) pageList.firstVisiblePosition else 0
        lastVodSig = sig
        pageList.adapter = VodAdapter(shown)
        if (keep > 0) pageList.setSelection(keep.coerceAtMost(shown.size - 1))
    }

    private inner class VodAdapter(val items: List<VodItem>) : BaseAdapter() {
        override fun getCount() = maxOf(1, items.size)
        override fun getItem(p: Int) = items.getOrNull(p)
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, convert: View?, parent: ViewGroup?): View {
            val v = items.getOrNull(p) ?: return text(if (VodRepo.loading) tr("Loading films and series…") else tr("Nothing here yet."), 15f, color = MUTED).apply { setPadding(dp(20), dp(20), dp(20), dp(20)) }
            val row = (convert as? VodRow) ?: VodRow()
            row.bind(v)
            row.setOnClickListener { vodSheet(v) }
            row.setOnLongClickListener { VodRepo.toggleLater(context, v.key); notifyDataSetChanged(); true }
            return row
        }
    }

    private inner class VodRow : LinearLayout(context) {
        val img = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(CARD, dp(8).toFloat()); clipToOutline = true }
        val name = text("", 15f, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        val sub = text("", 13f, color = MUTED).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        val tags = text("", 12f, color = 0xFF7FA7E8.toInt()).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        var key = ""
        init {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            addView(img, LinearLayout.LayoutParams(dp(48), dp(70)))
            addView(LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(8), 0); addView(name); addView(sub); addView(tags) }, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
        fun bind(v: VodItem) {
            key = v.key
            img.setImageDrawable(null); Images.load(v.poster.ifBlank { null }, img)
            name.text = VodRepo.cleanName(v.name)
            val c = context
            fun line(i: TitleInfo?) {
                sub.text = listOfNotNull(v.year.ifBlank { i?.year?.ifBlank { null } }, rating(v, i), v.category.ifBlank { null }).joinToString(" · ")
                tags.text = listOfNotNull(
                    if (VodRepo.isFavourite(c, v.key)) "♥" else null, if (VodRepo.isLater(c, v.key)) tr("Watch later") else null,
                    if (VodDownloads.has(c, v.key)) tr("Downloaded") else null, i?.genres?.take(3)?.joinToString(", ")?.ifBlank { null },
                ).joinToString(" · ")
            }
            line(VodInfo.cached(v))
            // Information for what's on screen, a row at a time (cached on the phone and on Layby's server).
            if (VodInfo.cached(v) == null) postDelayed({ if (key == v.key && isAttachedToWindow) VodInfo.get(c, v, rowLookup = true) { i -> if (key == v.key) line(i) } }, 400)
        }
    }

    private fun rating(v: VodItem, i: TitleInfo?): String? = when {
        !i?.imdbRating.isNullOrBlank() -> "IMDb ${i!!.imdbRating}"
        !i?.tmdbRating.isNullOrBlank() && i!!.tmdbRating != "0" -> "TMDB ${i.tmdbRating}"
        v.rating.isNotBlank() -> "★ ${v.rating}"
        else -> null
    }

    /** A film's or series' card: information, then what to do. */
    private fun vodSheet(v: VodItem) {
        val c = context
        VodInfo.get(c, v) { i ->
            val note = listOfNotNull(
                listOfNotNull(v.year.ifBlank { i.year.ifBlank { null } }, rating(v, i), i.runtime.takeIf { it > 0 }?.let { tr("%1\$s min", it) }).joinToString(" · ").ifBlank { null },
                i.genres.joinToString(", ").ifBlank { null },
                (i.overview.ifBlank { v.plot }).take(500).ifBlank { null },
                if (i.cast.isNotEmpty()) tr("With %1\$s", i.cast.take(4).joinToString(", ")) else null,
                if (i.found) tr("Information: %1\$s", i.source) else null,
            ).joinToString("\n\n")
            val items = ArrayList<Pair<String, () -> Unit>>()
            if (v.isSeries) items += tr("Episodes") to { episodesSheet(v) }
            else {
                val pos = VodRepo.position(c, v.url)
                items += (if (pos > 0) tr("Resume from %1\$s", clock(pos)) else tr("Play media")) to { playVod(v, VodRepo.cleanName(v.name), v.url) }
                if (pos > 0) items += tr("Play from the start") to { VodRepo.savePosition(c, v.url, 0, 0); playVod(v, VodRepo.cleanName(v.name), v.url) }
                if (onAddSources != null && VodDownloads.canSave(v.url)) items += (if (VodDownloads.has(c, v.key)) tr("Remove the download") else tr("Download to watch later")) to {
                    if (VodDownloads.has(c, v.key)) VodDownloads.remove(c, v.key)
                    else if (VodDownloads.start(c, v.key, VodRepo.cleanName(v.name), v.url, v.poster)) toast(tr("Downloading: see Downloads"))
                    else toast(tr("Failed"))
                    render()
                }
            }
            items += (if (VodRepo.isLater(c, v.key)) tr("Remove from Watch later") else tr("Add to Watch later")) to { VodRepo.toggleLater(c, v.key); render() }
            items += (if (VodRepo.isFavourite(c, v.key)) tr("Remove from favourites") else tr("Add to favourites")) to { VodRepo.toggleFavourite(c, v.key); render() }
            showSheet(VodRepo.cleanName(v.name), note, items)
        }
    }

    private fun episodesSheet(v: VodItem) {
        val c = context
        Net.io.execute {
            val eps = try { VodRepo.episodes(c, v) } catch (_: Exception) { emptyList() }
            Net.main.post {
                if (eps.isEmpty()) { showSheet(VodRepo.cleanName(v.name), tr("No episodes found in the playlist."), emptyList()); return@post }
                val items = eps.map { e ->
                    val pos = VodRepo.position(c, e.url)
                    ("${e.label()}  ${e.title.removePrefix(v.name).trim(' ', '-', '|').ifBlank { "" }}" + if (pos > 0) "  · ${clock(pos)}" else "") to {
                        playVod(v, "${VodRepo.cleanName(v.name)} · ${e.label()}", e.url)
                    }
                }
                showSheet(VodRepo.cleanName(v.name), tr("%1\$s episodes", eps.size), items)
            }
        }
    }

    private fun renderDownloads() {
        val c = context
        chipsScroll.visibility = GONE
        headerTitle.text = tr("Downloads")
        val list = VodDownloads.all(c)
        headerCount.text = "${list.size}"
        pageList.adapter = object : BaseAdapter() {
            override fun getCount() = maxOf(1, list.size)
            override fun getItem(p: Int) = list.getOrNull(p)
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, convert: View?, parent: ViewGroup?): View {
                val d = list.getOrNull(p) ?: return text(tr("Nothing downloaded yet. On a film, tap Download to watch it later without the internet."), 15f, color = MUTED).apply { setPadding(dp(20), dp(20), dp(20), dp(20)) }
                val (state, ready) = VodDownloads.status(c, d)
                return listRow(if (ready) "🎬" else "⬇", d.title, state) {
                    val items = ArrayList<Pair<String, () -> Unit>>()
                    if (ready) items += tr("Play media") to { playVod(VodRepo.find(d.key), d.title, android.net.Uri.fromFile(java.io.File(d.file)).toString()) }
                    items += tr("Delete the download") to { VodDownloads.remove(c, d.key); render() }
                    showSheet(d.title, state, items)
                }
            }
        }
    }

    /** Plays a film or episode with the same player as live TV, resuming where it was left. */
    private fun playVod(v: VodItem?, title: String, url: String) {
        val c = context
        val ch = VodRepo.asChannel(title, url, v?.sourceId ?: "local", v?.poster.orEmpty()).apply { }
        if (v != null) VodRepo.markWatched(c, v.key)
        play(ch, listOf(ch)) // the player resumes where it was left and keeps the place
    }

    private fun seekBy(ms: Long) { player?.player?.let { ex -> try { ex.seekTo((ex.currentPosition + ms).coerceAtLeast(0)) } catch (_: Exception) {} } }

    private fun toast(t: String) = android.widget.Toast.makeText(context, t, android.widget.Toast.LENGTH_SHORT).show()

    private fun clock(ms: Long): String { val s = ms / 1000; return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }

    // ---------- recordings ----------

    private fun renderRecordings() {
        val c = context
        chipsScroll.visibility = GONE
        headerTitle.text = tr("Recordings")
        val recs = TvRecorder.sorted(c)
        headerCount.text = tr("Free: %1\$s", TvRecorder.fmtGb(TvRecorder.freeGb()))
        val df = SimpleDateFormat("EEE d MMM, HH:mm", Locale.getDefault())
        pageList.adapter = object : BaseAdapter() {
            override fun getCount() = maxOf(1, recs.size)
            override fun getItem(p: Int) = recs.getOrNull(p)
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, convert: View?, parent: ViewGroup?): View {
                val r = recs.getOrNull(p) ?: return text(tr("Nothing recorded yet. While watching, tap ⏺ to record what's on now or later."), 15f, color = MUTED).apply { setPadding(dp(20), dp(20), dp(20), dp(20)) }
                val (icon, state) = when (r.status) {
                    TvRecorder.RECORDING -> "🔴" to tr("Recording now · %1\$s so far · until %2\$s", TvRecorder.fmtBytes(r.bytes), hm(r.end + TvRecorder.LATE_MS))
                    TvRecorder.SCHEDULED -> "⏰" to tr("Planned · %1\$s–%2\$s", df.format(Date(r.start)), hm(r.end))
                    TvRecorder.DONE -> "🎬" to tr("Saved · %1\$s%2\$s", TvRecorder.fmtBytes(r.bytes), if (r.message.isNotBlank()) " · ${r.message}" else "")
                    TvRecorder.CANCELLED -> "⏹" to "Cancelled"
                    else -> "⚠️" to tr("Failed · %1\$s", r.message)
                }
                return listRow(icon, "${r.title.ifBlank { r.channelName }} · ${r.channelName}", "${if (r.status == TvRecorder.SCHEDULED) "" else df.format(Date(r.start)) + " · "}$state") {
                    recordingActions(r)
                }
            }
        }
    }

    private fun recordingActions(r: Recording) {
        val c = context
        val items = ArrayList<Pair<String, () -> Unit>>()
        if (r.status == TvRecorder.DONE && onOpenRecording != null) items += tr("Play media") to { onOpenRecording?.invoke(r) }
        if (r.status == TvRecorder.RECORDING) items += tr("Stop recording now") to { TvRecorder.cancel(c, r.id) }
        if (r.status == TvRecorder.SCHEDULED) items += tr("Cancel this recording") to { TvRecorder.cancel(c, r.id); render() }
        if (r.status != TvRecorder.RECORDING && r.status != TvRecorder.SCHEDULED) items += tr("Remove from this list (the file stays)") to { TvRecorder.remove(c, r.id); render() }
        TvRepo.find(r.channelKey)?.let { ch -> items += tr("Watch %1\$s live", ch.name) to { play(ch, listOf(ch)) } }
        showSheet(r.title.ifBlank { r.channelName }, if (r.status == TvRecorder.DONE) tr("Saved on the phone in Movies › %1\$s", TvRecorder.FOLDER) else "", items)
    }

    /** Record now / later sheet, with size estimates for this channel's quality. */
    private fun recordSheet() {
        val c = context
        val ch = player?.channel ?: return
        val mbps = player?.mbps() ?: 6.0
        val now = System.currentTimeMillis()
        val items = ArrayList<Pair<String, () -> Unit>>()
        fun size(ms: Long) = "about ${TvRecorder.fmtGb(TvRecorder.gb(mbps, ms + TvRecorder.EARLY_MS + TvRecorder.LATE_MS))}"
        fun add(label: String, title: String, start: Long, end: Long) {
            items += label to {
                TvRecorder.schedule(c.applicationContext, ch, title, start, end)
                if (!TvRecorder.canExact(c) && start - TvRecorder.EARLY_MS > now + 60_000) onNeedExactAlarms?.invoke()
                showStatus(if (start <= now) "Recording ${title.ifBlank { ch.name }}" else tr("Planned: %1\$s at %2\$s", title.ifBlank { ch.name }, hm(start)))
                refreshPanel()
            }
        }
        Epg.now(ch)?.let { p -> add(tr("Record now: %1\$s (until %2\$s) · %3\$s", p.title, hm(p.stop), size(p.stop - now)), p.title, now, p.stop) }
        for (m in listOf(30, 60, 120)) add(tr("Record the next %1\$s · %2\$s", if (m < 60) "$m min" else "${m / 60} h", size(m * 60_000L)), Epg.now(ch)?.title ?: ch.name, now, now + m * 60_000L)
        Epg.upcoming(ch, 8).forEach { p -> add("${dayHm(p.start)}  ${p.title} · ${size(p.stop - p.start)}", p.title, p.start, p.stop) }
        showSheet("Record ${ch.name}",
            tr("This channel: about %1\$s Mbit/s ≈ %2\$s per hour. ", String.format(Locale.US, "%.1f", mbps), TvRecorder.fmtGb(TvRecorder.gb(mbps, 3_600_000))) +
                tr("Free on the phone: %1\$s. Saved in Movies › %2\$s.", TvRecorder.fmtGb(TvRecorder.freeGb()), TvRecorder.FOLDER), items)
    }

    // ---------- sheet (choices that work in the car too) ----------

    private fun showSheet(title: String, note: String, items: List<Pair<String, () -> Unit>>, selected: Int = -1) {
        val c = context
        sheet.removeAllViews()
        sheet.addView(View(c).apply { setBackgroundColor(0xAA000000.toInt()); setOnClickListener { sheet.visibility = GONE } }, FrameLayout.LayoutParams(MATCH, MATCH))
        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(16), dp(8), dp(12))
            addView(text(title, 18f, bold = true).apply { setPadding(dp(14), 0, dp(14), dp(4)) })
            if (note.isNotBlank()) addView(text(note, 13f, color = MUTED).apply { setPadding(dp(14), 0, dp(14), dp(8)) })
            items.forEachIndexed { i, (label, action) ->
                addView(text((if (i == selected) "✓  " else "") + label, 15f, bold = i == selected, color = if (i == selected) ACCENT else TEXT).apply {
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    setOnClickListener { sheet.visibility = GONE; action() }
                })
            }
            addView(text(tr("Close"), 15f, bold = true, color = MUTED).apply { gravity = Gravity.CENTER; setPadding(dp(14), dp(14), dp(14), dp(6)); setOnClickListener { sheet.visibility = GONE } })
        }
        val card = ScrollView(c).apply { background = rounded(0xFF1E2029.toInt(), dp(20).toFloat()); addView(col) }
        val maxW = minOf(width - dp(24), dp(520))
        sheet.addView(card, FrameLayout.LayoutParams(maxW, WRAP, Gravity.CENTER).apply { topMargin = dp(24); bottomMargin = dp(24) })
        sheet.visibility = VISIBLE
    }

    // ---------- player ----------

    private fun buildPlayer() {
        val c = context
        videoBox.addView(texture, FrameLayout.LayoutParams(MATCH, MATCH, Gravity.CENTER))
        subtitleView.setStyle(CaptionStyleCompat(Color.WHITE, 0x00000000, 0x00000000, CaptionStyleCompat.EDGE_TYPE_OUTLINE, Color.BLACK, null))
        subtitleView.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * 1.1f)
        videoBox.addView(subtitleView, FrameLayout.LayoutParams(MATCH, MATCH))
        videoBox.setOnClickListener { toggleOverlay() }
        videoBox.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or_, ob -> if (r - l != or_ - ol || b - t != ob - ot) post { fitVideo() } }

        // Full-screen controls
        fullOverlay.addView(View(c).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xCC000000.toInt(), 0x00000000, 0x00000000, 0xCC000000.toInt()))
        }, FrameLayout.LayoutParams(MATCH, MATCH))
        fullOverlay.addView(LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(24), 0)
            addView(iconButton(R.drawable.ic_back) { post { back() } }, LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0)
                addView(fullTitle.apply { textSize = 19f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
                addView(fullSub.apply { textSize = 13f; setTextColor(0xFFC9CAD4.toInt()); maxLines = 2 })
            }, LinearLayout.LayoutParams(0, WRAP, 1f))
        }, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP))
        fullOverlay.addView(LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            // 6.0 (#50): films and episodes get a timeline to move to any point (drag), with the time and the length.
            addView(LinearLayout(c).apply {
                seekRow = this; gravity = Gravity.CENTER_VERTICAL; visibility = GONE
                setPadding(dp(24), 0, dp(24), dp(4))
                addView(seekNow.apply { textSize = 14f; setTextColor(Color.WHITE) })
                addView(seekBar.apply {
                    max = 1000
                    setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(sb: android.widget.SeekBar, value: Int, fromUser: Boolean) {
                            if (!fromUser) return
                            val d = player?.player?.duration ?: return
                            if (d > 0) seekNow.text = clock(d * value / 1000)
                            showOverlay()
                        }
                        override fun onStartTrackingTouch(sb: android.widget.SeekBar) { seeking = true; showOverlay() }
                        override fun onStopTrackingTouch(sb: android.widget.SeekBar) {
                            seeking = false
                            player?.player?.let { ex -> val d = ex.duration; if (d > 0) try { ex.seekTo(d * sb.progress / 1000) } catch (_: Exception) {} }
                            showOverlay()
                        }
                    })
                }, LinearLayout.LayoutParams(0, dp(40), 1f).apply { setMargins(dp(12), 0, dp(12), 0) })
                addView(seekLength.apply { textSize = 14f; setTextColor(0xFFC9CAD4.toInt()) })
            }, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(HorizontalScrollView(c).apply {
                isHorizontalScrollBarEnabled = false; isFillViewport = true
                addView(fullButtons.apply { setPadding(dp(12), 0, dp(12), dp(16)) })
            }, LinearLayout.LayoutParams(MATCH, WRAP))
        }, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM))
        videoBox.addView(fullOverlay, FrameLayout.LayoutParams(MATCH, MATCH))

        // Small-picture controls
        miniOverlay.addView(View(c).apply { setBackgroundColor(0x55000000) }, FrameLayout.LayoutParams(MATCH, MATCH))
        miniOverlay.addView(iconButton(R.drawable.ic_playpause) { player?.togglePause(); showOverlay() }, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER))
        miniOverlay.addView(iconButton(R.drawable.ic_fullscreen) { setFull(true) }, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(10), dp(10)) })
        miniOverlay.addView(iconButton(R.drawable.ic_back) { post { back() } }, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.START).apply { setMargins(dp(10), dp(10), 0, 0) })
        videoBox.addView(miniOverlay, FrameLayout.LayoutParams(MATCH, MATCH))

        statusLine.apply {
            textSize = 13f; setTextColor(Color.WHITE); visibility = GONE
            background = rounded(0xE62B2416.toInt(), dp(10).toFloat()); setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        videoBox.addView(statusLine, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(66) })
        playerArea.addView(videoBox, FrameLayout.LayoutParams(MATCH, MATCH))

        // Portrait details panel under the picture
        zapList.apply { divider = null; dividerHeight = 0; addHeaderView(panelHead, null, false) }
        panel.addView(zapList, LinearLayout.LayoutParams(MATCH, MATCH))
        playerArea.addView(panel, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    /** Player buttons, shared by the full-screen bar and the portrait panel. */
    private fun controls(into: LinearLayout, size: Int, full: Boolean) {
        into.removeAllViews()
        val c = context
        fun b(icon: Int, action: () -> Unit) = into.addView(iconButton(icon) { action(); if (full) showOverlay() },
            LinearLayout.LayoutParams(dp(size), dp(size)).apply { setMargins(dp(5), 0, dp(5), 0) })
        val vodNow = player?.channel?.key?.startsWith("vod:") == true
        if (vodNow) {
            // Films and episodes: back 15 s, forward 30 s.
            b(R.drawable.ic_prev) { seekBy(-15_000) }
            b(R.drawable.ic_playpause) { player?.togglePause() }
            b(R.drawable.ic_next) { seekBy(30_000) }
        } else {
            b(R.drawable.ic_prev) { step(-1) }
            b(R.drawable.ic_playpause) { player?.togglePause() }
            b(R.drawable.ic_next) { step(1) }
        }
        val ch = player?.channel
        if (!vodNow) b(if (ch != null && TvRepo.isFavourite(c, ch.key)) R.drawable.ic_heart_filled else R.drawable.ic_heart) {
            player?.channel?.let { TvRepo.toggleFavourite(c, it.key); updateInfo() }
        }
        if (!vodNow) into.addView(text("⏺", size * 0.36f, color = ACCENT).apply {
            gravity = Gravity.CENTER; background = rounded(0x33F0F0F5, dp(14).toFloat())
            setOnClickListener { recordSheet() }
        }, LinearLayout.LayoutParams(dp(size), dp(size)).apply { setMargins(dp(5), 0, dp(5), 0) })
        b(R.drawable.ic_subtitles) { tracksSheet() }
        if (ch != null && (ch.qualities().size > 1 || ch.variants.size > ch.streams.size)) {
            into.addView(text(player?.currentQuality()?.substringBefore(' ')?.ifBlank { "Q" } ?: "Q", size * 0.27f, bold = true).apply {
                gravity = Gravity.CENTER; background = rounded(0x33F0F0F5, dp(14).toFloat())
                setOnClickListener { qualitySheet() }
            }, LinearLayout.LayoutParams(dp(size), dp(size)).apply { setMargins(dp(5), 0, dp(5), 0) })
        }
        if (onCast != null) b(R.drawable.ic_cast) { handOff(onCast) }
        if (onExternal != null) b(R.drawable.ic_open_external) { handOff(onExternal) }
        if (full) {
            // 6.0 (#48): how the picture fits the screen, as for the sites' videos: whole picture → fill → stretch.
            into.addView(android.widget.ImageView(c).apply {
                setImageResource(R.drawable.ic_fill); setPadding(dp(10), dp(10), dp(10), dp(10))
                background = rounded(0x33F0F0F5, dp(14).toFloat())
                setColorFilter(if (fitMode() == "fit") Color.WHITE else 0xFF4EA3FF.toInt())
                contentDescription = tr("How the video fits the screen")
                setOnClickListener {
                    val next = when (fitMode()) { "fit" -> "fill"; "fill" -> "stretch"; else -> "fit" }
                    app.layby.Prefs.sp(c).edit().putString("tv_fit", next).apply()
                    setColorFilter(if (next == "fit") Color.WHITE else 0xFF4EA3FF.toInt())
                    contentDescription = when (next) { "fill" -> tr("Fill · edges cut"); "stretch" -> tr("Stretch"); else -> tr("Fit · whole picture") }
                    fitVideo(); showOverlay()
                }
            }, LinearLayout.LayoutParams(dp(size), dp(size)).apply { setMargins(dp(5), 0, dp(5), 0) })
            if (onFullScreen != null) b(R.drawable.ic_fullscreen_exit) { setFull(false) }
            b(R.drawable.ic_close) { closePlayer() }
        } else b(R.drawable.ic_fullscreen) { setFull(true) }
    }

    /** Hand the stream to Chromecast or another app: stop here first (most accounts allow one stream at a time). */
    private fun handOff(to: ((Channel, String) -> Unit)?) {
        val p = player ?: return
        val ch = p.channel ?: return
        val url = p.currentUrl() ?: return
        closePlayer()
        to?.invoke(ch, url)
    }

    /** Pick the quality: each version of the channel, with the playlists that have it. */
    private fun qualitySheet() {
        val p = player ?: return
        val ch = p.channel ?: return
        val c = context
        val now = p.currentQuality()
        val qs = ch.qualities()
        val items = ArrayList<Pair<String, () -> Unit>>()
        val pref = TvRepo.preferredQuality(c, ch.key)
        items += ((if (pref == null) "✓ " else "") + tr("Automatic (best that works)")) to { TvRepo.setPreferredQuality(c, ch.key, null); p.play(ch); updateInfo() }
        var sel = -1
        qs.forEach { q ->
            val letters = ch.variants.filter { it.quality == q }.map { TvSources.letter(c, it.sourceId) }.distinct().sorted()
            if (q == now) sel = items.size
            items += tr("%1\$s · playlist%2\$s %3\$s", q.ifBlank { "Standard" }, if (letters.size > 1) "s" else "", letters.joinToString(", ")) to {
                TvRepo.setPreferredQuality(c, ch.key, q); p.play(ch); updateInfo(); showStatus("Quality: ${q.ifBlank { "Standard" }}")
            }
        }
        showSheet(tr("Quality · %1\$s", ch.name), "Playing now: ${now.ifBlank { "Standard" }}. Your choice is remembered for this channel; if it stops working, another version takes over.", items, sel)
    }

    private fun tracksSheet() {
        val p = player ?: return
        val audio = p.options(C.TRACK_TYPE_AUDIO)
        val subs = p.options(C.TRACK_TYPE_TEXT)
        val items = ArrayList<Pair<String, () -> Unit>>()
        var sel = -1
        audio.forEach { o -> if (o.selected && audio.size > 1) sel = items.size; items += "🔊  ${o.label}" to { p.choose(o); showStatus("Audio: ${o.label}") } }
        subs.forEach { o -> items += "💬  ${o.label}" to { p.choose(o); showStatus("Subtitles: ${o.label}") } }
        val note = when {
            audio.size <= 1 && subs.size <= 1 -> tr("This channel sends one soundtrack and no subtitles.")
            subs.size <= 1 -> tr("This channel has no subtitles.")
            else -> ""
        }
        showSheet(tr("Audio & subtitles"), note, items, sel)
    }

    private fun play(ch: Channel, list: List<Channel>) = guard("play") { _play(ch, list) }

    private fun _play(ch: Channel, list: List<Channel>) {
        val p = player ?: TvPlayer(context, texture, subtitleView, { msg -> showStatus(msg) }, { w, h -> videoW = w; videoH = h; fitVideo() }, { }).also { player = it }
        playList = list
        sheet.visibility = GONE
        playerArea.visibility = VISIBLE
        p.play(ch)
        layoutPlayer()
        updateInfo()
        showOverlay()
    }

    private fun setFull(on: Boolean) {
        fullRequested = on
        onFullScreen?.invoke(on)
        layoutPlayer()
    }

    /** Full screen when the screen is wide (or asked for); otherwise picture on top with the panel below. */
    private fun layoutPlayer() = guard("layoutPlayer") { _layoutPlayer() }

    private fun _layoutPlayer() {
        if (!isPlaying) return
        val portrait = height > width
        val newMode = if (!portrait || fullRequested) 2 else 1
        if (newMode == 2) {
            videoBox.layoutParams = FrameLayout.LayoutParams(MATCH, MATCH)
            panel.visibility = GONE
        } else {
            val h = width * 9 / 16
            videoBox.layoutParams = FrameLayout.LayoutParams(MATCH, h, Gravity.TOP)
            panel.layoutParams = FrameLayout.LayoutParams(MATCH, MATCH).apply { topMargin = h }
            panel.visibility = VISIBLE
        }
        // Back from sideways to upright: the user turned the phone, so stop forcing full screen.
        if (newMode != mode) { mode = newMode; onPlayerMode?.invoke(mode) }
        controls(fullButtons, 52, full = true)
        refreshPanel()
        showOverlay()
        post { fitVideo() }
    }

    /** Keep the picture's shape: fit inside the box, centred. */
    private fun fitVideo() = guard("fitVideo") { _fitVideo() }

    private fun _fitVideo() {
        val bw = videoBox.width; val bh = videoBox.height
        if (bw == 0 || bh == 0 || videoW == 0 || videoH == 0) return
        // 6.0 (#48): in full screen the picture can also fill the screen (edges cut) or be stretched to it.
        val how = if (mode == 2) fitMode() else "fit"
        if (how == "stretch") { texture.layoutParams = FrameLayout.LayoutParams(bw, bh, Gravity.CENTER); return }
        val scale = if (how == "fill") maxOf(bw.toFloat() / videoW, bh.toFloat() / videoH) else minOf(bw.toFloat() / videoW, bh.toFloat() / videoH)
        texture.layoutParams = FrameLayout.LayoutParams((videoW * scale).toInt(), (videoH * scale).toInt(), Gravity.CENTER)
    }

    /** Fit (whole picture), Fill (edges cut) or Stretch, for Live TV, films and series in full screen. */
    private fun fitMode(): String = app.layby.Prefs.sp(context).getString("tv_fit", null)?.takeIf { it in setOf("fit", "fill", "stretch") } ?: "fit"

    private fun refreshPanel() = guard("refreshPanel") { _refreshPanel() }

    private fun _refreshPanel() {
        if (!isPlaying || mode != 1) return
        val c = context
        val ch = player?.channel ?: return
        panelHead.removeAllViews()
        val now = Epg.now(ch)
        panelHead.addView(LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(16), 0)
            addView(iconButton(R.drawable.ic_back) { post { back() } }, LinearLayout.LayoutParams(dp(44), dp(44)))
            addView(iconButton(R.drawable.ic_home) { home() }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { leftMargin = dp(8) })
            addView(logoSquare(ch, 44), LinearLayout.LayoutParams(dp(44), dp(44)).apply { leftMargin = dp(12) })
            addView(text(ch.name + if (TvRepo.isFavourite(c, ch.key)) "  ♥" else "", 18f, bold = true).apply {
                maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(dp(12), 0, 0, 0)
            }, LinearLayout.LayoutParams(0, WRAP, 1f))
        })
        panelHead.addView(text(where(ch) + "  ›", 13f, color = 0xFF7FA7E8.toInt()).apply {
            setPadding(dp(16), dp(10), dp(16), 0)
            setOnClickListener { val g = ch.group; closePlayer(); page = "country:${ch.country}"; group = g; render() }
        })
        panelHead.addView(LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), 0)
            if (now != null) {
                addView(text(now.title, 16f, bold = true))
                addView(text("${hm(now.start)} – ${hm(now.stop)}", 13f, color = MUTED))
                addView(progress(now.progress(), dp(200)), LinearLayout.LayoutParams(dp(200), dp(3)).apply { topMargin = dp(8) })
                if (now.desc.isNotBlank()) addView(text(now.desc, 13f, color = 0xFFC9CAD4.toInt()).apply { maxLines = 3; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(8), 0, 0) })
            } else addView(text(ch.group, 14f, color = MUTED))
        })
        val btns = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(11), dp(14), dp(11), dp(6)) }
        controls(btns, 46, full = false)
        panelHead.addView(HorizontalScrollView(c).apply { isHorizontalScrollBarEnabled = false; addView(btns) })
        val later = Epg.upcoming(ch, 4)
        if (later.isNotEmpty()) {
            panelHead.addView(text(tr("Coming up · tap to record"), 14f, bold = true).apply { setPadding(dp(16), dp(16), dp(16), dp(4)) })
            later.forEach { p ->
                panelHead.addView(LinearLayout(c).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(7), dp(16), dp(7))
                    addView(text(dayHm(p.start), 13f, bold = true, color = MUTED), LinearLayout.LayoutParams(dp(92), WRAP))
                    addView(text(p.title, 14f).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, WRAP, 1f))
                    addView(text("⏺", 15f, color = ACCENT).apply { setPadding(dp(10), 0, 0, 0) })
                    setOnClickListener { recordSheet() }
                })
            }
        }
        if (playList.size > 1) panelHead.addView(text(tr("More channels"), 14f, bold = true).apply { setPadding(dp(16), dp(18), dp(16), dp(4)) })
        val others = if (playList.size > 1) playList else emptyList()
        zapList.adapter = ChannelAdapter(others, { player?.channel?.key }) { pick -> player?.play(pick); updateInfo() }
    }

    private fun step(delta: Int) {
        val cur = player?.channel ?: return
        if (playList.size < 2) return
        val i = playList.indexOfFirst { it.key == cur.key }
        val next = playList[(i + delta + playList.size) % playList.size]
        player?.play(next); updateInfo()
    }

    private fun closePlayer() {
        app.layby.CarLog.add(context, "tv player closed (mode=$mode, full=$fullRequested)"); app.layby.CarLog.watchTaps()
        player?.stop()
        sheet.visibility = GONE
        playerArea.visibility = GONE
        if (fullRequested) { fullRequested = false; onFullScreen?.invoke(false) }
        mode = 0; onPlayerMode?.invoke(0)
        render()
    }

    private fun updateInfo() = guard("updateInfo") { _updateInfo() }

    private fun _updateInfo() {
        val ch = player?.channel ?: return
        val now = Epg.now(ch)
        val next = Epg.upcoming(ch, 1).firstOrNull()
        fullTitle.text = ch.name + if (TvRepo.isFavourite(context, ch.key)) "  ♥" else ""
        if (ch.key.startsWith("vod:")) { fullSub.text = ch.group; controls(fullButtons, 52, full = true); refreshPanel(); return }
        fullSub.text = listOfNotNull(
            now?.let { "${it.title} · ${hm(it.start)}–${hm(it.stop)}" },
            next?.let { tr("Next: %1\$s at %2\$s", it.title, hm(it.start)) },
        ).joinToString("\n").ifBlank { ch.group }
        controls(fullButtons, 52, full = true)
        refreshPanel()
    }

    private fun toggleOverlay() {
        val shown = (if (mode == 2) fullOverlay else miniOverlay).visibility == VISIBLE
        if (shown) hideOverlays.run() else showOverlay()
    }

    private fun showOverlay() {
        fullOverlay.visibility = if (mode == 2) VISIBLE else GONE
        miniOverlay.visibility = if (mode == 1) VISIBLE else GONE
        removeCallbacks(hideOverlays); postDelayed(hideOverlays, 5000)
        removeCallbacks(seekTick); seekTick.run()
    }



    private fun showStatus(msg: String) {
        if (msg.isBlank()) { statusLine.visibility = GONE; return }
        statusLine.text = msg; statusLine.visibility = VISIBLE
        removeCallbacks(hideStatus)
        if (!msg.endsWith("…")) postDelayed(hideStatus, 6000) // messages ending in "…" stay until the next one
        updateInfo()
    }
    private val hideStatus = Runnable { statusLine.visibility = GONE }

    // ---------- helpers ----------

    /** "🇮🇹 Italy · SPORT HD/4K, SKY · playlists A, B" — where a channel comes from. */
    private fun where(ch: Channel): String {
        val letters = ch.streams.keys.map { TvSources.letter(context, it) }.filter { it.isNotBlank() }.sorted()
        return listOf(
            "${Countries.flag(ch.country)} ${Countries.name(ch.country)}",
            ch.groups.joinToString(", "),
            if (letters.isNotEmpty()) "playlist${if (letters.size > 1) "s" else ""} ${letters.joinToString(", ")}" else "",
        ).filter { it.isNotBlank() }.joinToString(" · ")
    }

    /** Catches an error instead of closing the app, and shows it so it can be reported. */
    private fun guard(where: String, block: () -> Unit) {
        try { block() } catch (e: Throwable) {
            app.layby.CrashLog.save(context, e, where)
            val mine = e.stackTrace.filter { it.className.startsWith("app.layby") }.take(4).joinToString("\n") { "${it.fileName}:${it.lineNumber} ${it.methodName}" }
            post { showSheet(tr("Something went wrong (%1\$s)", where), tr("%1\$s\n%2\$s\n\nPlease send a screenshot of this.", e, mine), emptyList()) }
        }
    }

    private fun sourcesSummary(): String {
        val c = context
        val src = TvSources.all(c); val st = TvSources.status(c)
        val soon = src.mapIndexedNotNull { i, s ->
            val e = st[s.id]?.expiresAt ?: 0
            val days = if (e > 0) ((e - System.currentTimeMillis()) / 86_400_000L) else -1
            if (e > 0 && days in 0..7) tr("Source %1\$s expires in %2\$s days", 'A' + i, days) else null
        }
        if (TvRepo.loading) return tr("Updating channels and guide…")
        if (soon.isNotEmpty()) return soon.first()
        val bad = src.count { st[it.id]?.ok == false }
        return if (src.isEmpty()) tr("No sources yet") else if (bad == 0) tr("All %1\$s sources working", src.size) else tr("%1\$s of %2\$s sources not working · using backups", bad, src.size)
    }

    private fun sectionTitle(t: String) = text(t, 17f, bold = true).apply { setPadding(dp(20), dp(22), dp(20), dp(10)) }

    private fun iconButton(icon: Int, onClick: () -> Unit): View = ImageView(context).apply {
        setImageResource(icon)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setPadding(dp(11), dp(11), dp(11), dp(11))
        background = rounded(0x33F0F0F5, dp(14).toFloat())
        setOnClickListener { onClick() }
    }

    private fun progress(f: Float, w: Int): View = FrameLayout(context).apply {
        background = rounded(0xFF2E3040.toInt(), dp(2).toFloat())
        addView(View(context).apply { background = rounded(ACCENT, dp(2).toFloat()) }, FrameLayout.LayoutParams((w * f).toInt(), MATCH))
    }

    /** Context with freshly loaded resources, made once the usual one fails to read a resource file (see [newText]). */
    private var freshCtx: Context? = null

    /**
     * Pixel 11 Pro XL, Android 17, Live TV in the car (21 and 22 Dec 2026): Android couldn't find one of its resource
     * files while making a text view ("File res/... not found") and Layby closed. Likely the phone's resources changed
     * under the running app (a system, theme or browser-engine update). Retry with freshly loaded resources.
     */
    private fun newText(): TextView = freshCtx?.let { TextView(it) } ?: try { TextView(context) } catch (e: Resources.NotFoundException) {
        // Seen on 4.x–6.0 (Pixel, Android 17): a resource file can't be opened, usually after Layby was updated
        // while the car screen stayed open, so this context still points at the old APK. A configuration copy of
        // the same context reads the same missing file (the 4.x fix crashed again); a package context is loaded
        // fresh from the installed APK.
        CarLog.error(context, "TvView.text fresh resources", e)
        val f = try { context.createPackageContext(context.packageName, 0) } catch (_: Exception) { context.createConfigurationContext(Configuration(resources.configuration)) }
        freshCtx = f
        try { TextView(f) } catch (e2: Resources.NotFoundException) {
            CarLog.error(context, "TvView.text package context", e2)
            TextView(context.applicationContext.createConfigurationContext(Configuration()))
        }
    }

    private fun text(t: String, size: Float, bold: Boolean = false, color: Int = TEXT) = newText().apply {
        text = t; textSize = size; setTextColor(color)
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun rounded(color: Int, r: Float) = GradientDrawable().apply { setColor(color); cornerRadius = r }

    private fun hm(t: Long): String = HM.format(Date(t))

    private fun dayHm(t: Long): String {
        val today = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        return if (SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(t)) == today) hm(t) else SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(t))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        private const val BG = 0xFF0E0F14.toInt()
        private const val CARD = 0xFF1A1C24.toInt()
        private const val TEXT = 0xFFF0F0F5.toInt()
        private const val MUTED = 0xFF9C9EAD.toInt()
        private const val ACCENT = 0xFFE94560.toInt()
        private const val PLATE_DARK = 0xFF232632.toInt()
        private const val PLATE_LIGHT = 0xFFE9EAEF.toInt()
        private val PLATES = HashMap<String, Int>()
        private val HM = SimpleDateFormat("HH:mm", Locale.getDefault())
    }
}
