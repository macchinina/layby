package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * Free audiobooks on the car screen: a narrator reads the book while its text and pictures are shown
 * next to the controls and follow along chapter by chapter. Books come from LibriVox (audio) and
 * Project Gutenberg (text); all are out of copyright. Search with the car's keyboard button.
 */
@SuppressLint("ViewConstructor", "SetJavaScriptEnabled")
class BooksView(ctx: Context) : FrameLayout(ctx) {

    // Created when a book is opened, released when the car screen closes (so players don't pile up).
    private var playerOrNull: ExoPlayer? = null
    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) = updateButton()
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { update(); save() }
    }
    private val player: ExoPlayer get() = playerOrNull ?: MediaAudio.speech(ExoPlayer.Builder(context)).build().also { it.addListener(playerListener); playerOrNull = it }
    private var book: Books.Book? = null
    private var follow = true

    // Shelf
    private val shelf = ScrollView(ctx)
    private val shelfContent = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private var results: List<Books.Book>? = null
    private var searchText = ""
    private val shelfCache = LinkedHashMap<String, Books.Book?>()

    // Reader
    private val reader = LinearLayout(ctx).apply { visibility = GONE }
    private val cover = ImageView(ctx)
    private val title = TextView(ctx)
    private val author = TextView(ctx)
    private val chapter = TextView(ctx)
    private val time = TextView(ctx)
    private val playBtn = ImageView(ctx)
    private val followBtn = TextView(ctx)
    private var page = WebView(ctx)
    /** Holds the book's page (declared before init, which fills it in). */
    private var pageBox: FrameLayout? = null
    private val pageNote = TextView(ctx)

    private val tick = object : Runnable {
        override fun run() { update(); postDelayed(this, 1000) }
    }
    private var ticks = 0

    init {
        setBackgroundColor(0xFF14110E.toInt())
        isClickable = true
        shelf.addView(shelfContent, LayoutParams(MATCH, WRAP))
        addView(shelf, LayoutParams(MATCH, MATCH))
        buildReader()
        addView(reader, LayoutParams(MATCH, MATCH))
    }

    // ---------- lifecycle (from the home screen) ----------

    fun start() {
        removeCallbacks(tick); post(tick)
        if (reader.visibility != VISIBLE) renderShelf()
    }

    /** Leaving the screen: the reading keeps going, like a radio, until something else plays. */
    fun stop() { removeCallbacks(tick); save() }

    fun pause() { if (playerOrNull?.isPlaying == true) playerOrNull?.pause(); save() }
    val isPlaying get() = playerOrNull?.isPlaying == true

    /** The book for the car's displays: title, author, cover, where we are in it. */
    val nowInfo: NowInfo? get() {
        val b = book ?: return null; val p = playerOrNull ?: return null
        return NowInfo(p.isPlaying, b.title, b.author, b.cover.ifBlank { null }, null, p.currentPosition.coerceAtLeast(0), p.duration.takeIf { it > 0 } ?: 0)
    }
    fun playPause() { if (isPlaying) player.pause() else if (book != null) player.play() }
    fun setPlaying(on: Boolean) { if (on != isPlaying) playPause() }

    /** Car media buttons: next or previous chapter of the book that's open. */
    fun skip(forward: Boolean) {
        val p = playerOrNull ?: return
        if (book == null) return
        if (forward) { if (p.hasNextMediaItem()) p.seekToNextMediaItem() } else p.seekToPrevious()
    }

    private fun setupPage(p: WebView) {
        WebSetup.configure(p, context.applicationContext)
        p.settings.textZoom = 135
        p.webViewClient = object : SafeWebClient({ url ->
            // The web engine was ended: a fresh page in the same place, at the same text.
            val n = WebView(context); setupPage(n); page = n
            pageBox?.addView(n, 0, LayoutParams(MATCH, MATCH))
            if (pageNote.visibility == VISIBLE) n.visibility = GONE
            if (url != null && url != "about:blank") n.loadUrl(url)
        }) {
            override fun onPageFinished(view: WebView, url: String?) {
                view.evaluateJavascript(STYLE_JS, null)
                scrollPage(force = true)
            }
        }
    }

    /** The car session is over for good: free the page. */
    fun destroy() { release(); WebViews.dispose(page) }

    /** The car screen is closing: remember where we are and free the player. Opening the book again resumes there. */
    fun release() {
        opening++ // a book still loading must not start playing afterwards
        save(); removeCallbacks(tick)
        playerOrNull?.release(); playerOrNull = null
        book = null
        reader.visibility = GONE; shelf.visibility = VISIBLE
        page.loadUrl("about:blank")
    }

    /** Back: from a book to the shelf, from search results to the shelf. Returns false when nothing to go back to. */
    fun back(): Boolean {
        if (reader.visibility == VISIBLE) { reader.visibility = GONE; shelf.visibility = VISIBLE; renderShelf(); return true }
        if (results != null) { results = null; renderShelf(); return true }
        if (filter.active) { filter = Books.Filter(); genreBooks = null; renderShelf(); return true }
        return false
    }

    /** Typed with the car keyboard: search LibriVox. */
    fun search(q: String) {
        searchText = q.trim()
        if (searchText.isEmpty()) return
        reader.visibility = GONE; shelf.visibility = VISIBLE
        results = emptyList(); renderShelf(loading = true)
        Net.io.execute {
            val r = Books.search(searchText, withGenres = filter.genre != null)
            Net.main.post { results = r; renderShelf() }
        }
    }

    // ---------- shelf ----------

    private var filter = Books.Filter()
    private var genreBooks: List<Books.Book>? = null
    private var genreOffset = 0
    private var genreMore = true

    private fun renderShelf(loading: Boolean = false) {
        val c = context
        shelfContent.removeAllViews()
        shelfContent.setPadding(dp(20), dp(14), dp(20), dp(20))
        shelfContent.addView(label("", 22f, bold = true).also { withIcon(it, R.drawable.ms_book, tr("Books · read aloud"), 26) })
        shelfContent.addView(label(tr("Free classics read by volunteers (LibriVox), with the book's text and pictures (Project Gutenberg). ") +
            tr("Search by title or author with the keyboard button on the left."), 13f, color = 0xFFB8AE9C.toInt()).apply { setPadding(0, dp(4), 0, dp(6)) })
        filterBar()

        val r = results
        if (r != null) {
            val shown = r.filter { filter.keep(it) }
            shelfContent.addView(section(if (loading) tr("Searching “%1\$s”…", searchText) else tr("Results for “%1\$s” · %2\$s", searchText, shown.size)))
            if (!loading && shown.isEmpty()) shelfContent.addView(label(if (r.isEmpty()) tr("Nothing found. Try the author's surname or the original title.")
                else tr("Nothing matches the filters. Try “All” languages or any length."), 15f, color = 0xFFDDDDDD.toInt()))
            grid(shown.map { b -> bookTile(b.title, sub(b), b.cover) { openBook(b.id) } })
            return
        }

        val g = filter.genre
        if (g != null) {
            val gb = genreBooks
            val shown = gb?.filter { filter.keep(it) }.orEmpty()
            shelfContent.addView(section(if (gb == null) tr("%1\$s · loading…", g) else "$g · ${shown.size}"))
            if (gb != null && shown.isEmpty()) shelfContent.addView(label(tr("Nothing here with these filters yet.") + if (genreMore) tr(" Tap “More” to look further.") else "", 15f, color = 0xFFDDDDDD.toInt()))
            grid(shown.map { b -> bookTile(b.title, sub(b), b.cover) { openBook(b.id) } })
            if (gb != null && genreMore) shelfContent.addView(chip(tr("More ›"), false) { loadGenre(g, more = true) }, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(10) })
            if (gb == null) loadGenre(g, more = false)
            return
        }

        val recent = Books.recent(c)
        if (recent.isNotEmpty() && !filter.active) {
            shelfContent.addView(section(tr("Continue listening")))
            grid(recent.map { (id, t, cv) -> bookTile(t, null, cv) { openBook(id) } })
        }

        shelfContent.addView(section(tr("Classics")))
        val missing = Books.SHELF.filter { it !in shelfCache }
        val books = Books.SHELF.mapNotNull { shelfCache[it] }.filter { filter.keep(it) }
        grid(books.map { b -> bookTile(b.title, sub(b), b.cover) { openBook(b.id) } })
        if (missing.isEmpty() && books.isEmpty()) shelfContent.addView(label(tr("No classics on the shelf in this language. Pick a genre above to see more."), 15f, color = 0xFFDDDDDD.toInt()))
        if (missing.isNotEmpty()) {
            shelfContent.addView(label(tr("Loading the shelf…"), 14f, color = 0xFF9A9A9A.toInt()))
            missing.forEach { shelfCache[it] = null } // loading; avoids starting twice
            Net.io.execute {
                missing.forEach { t -> val b = Books.first(t); synchronized(shelfCache) { shelfCache[t] = b } }
                Net.main.post { if (shelf.visibility == VISIBLE && results == null) renderShelf() }
            }
        }
    }

    private fun sub(b: Books.Book) = listOf(b.author, b.language, b.totalSeconds.takeIf { it > 0 }?.let { "${(it + 1800) / 3600} h" }.orEmpty())
        .filter { it.isNotBlank() }.joinToString(" · ")

    /** Language, genre and length chips. */
    private fun filterBar() {
        fun row(items: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) {
            val r = LinearLayout(context)
            items.forEachIndexed { i, (t, on) -> r.addView(chip(t, on) { onPick(i) }, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(8) }) }
            shelfContent.addView(HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(r) },
                LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        }
        val langs = listOf<Pair<String?, String>>(null to tr("All languages")) + Books.LANGUAGES.map { it.first to it.second }
        row(langs.map { it.second to (filter.language == it.first) }) { i -> setFilter(Books.Filter(langs[i].first, filter.genre, filter.length)) }
        val genres = listOf<String?>(null) + Books.GENRES
        row(genres.map { (it ?: tr("All genres")) to (filter.genre == it) }) { i -> setFilter(Books.Filter(filter.language, genres[i], filter.length)) }
        row(Books.LENGTHS.mapIndexed { i, t -> t to (filter.length == i) }) { i -> setFilter(Books.Filter(filter.language, filter.genre, i)) }
    }

    private fun setFilter(f: Books.Filter) {
        val genreChanged = f.genre != filter.genre
        filter = f
        if (genreChanged) { genreBooks = null; genreOffset = 0; genreMore = true; if (f.genre != null) results = null }
        renderShelf()
        shelf.post { shelf.scrollTo(0, 0) }
    }

    private fun loadGenre(g: String, more: Boolean) {
        if (more && genreBooks == null) return
        val offset = if (more) genreOffset + 60 else 0
        Net.io.execute {
            val b = Books.genre(g, offset)
            Net.main.post {
                if (filter.genre != g) return@post
                genreOffset = offset
                genreMore = b.size >= 60
                genreBooks = (if (more) genreBooks.orEmpty() else emptyList()) + b
                renderShelf()
            }
        }
    }

    private fun chip(t: String, on: Boolean, onClick: () -> Unit) = TextView(context).apply {
        text = t; textSize = 14f; setTypeface(typeface, Typeface.BOLD)
        setTextColor(if (on) Color.BLACK else Color.WHITE)
        background = rounded(if (on) 0xFFFFC46B.toInt() else 0x33FFFFFF, 999)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        setOnClickListener { onClick() }
    }

    private fun grid(tiles: List<View>) {
        val cols = ((width.takeIf { it > 0 } ?: dp(900)) / dp(150)).coerceIn(3, 7)
        tiles.chunked(cols).forEach { chunk ->
            val row = LinearLayout(context)
            chunk.forEach { row.addView(it, LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) }) }
            repeat(cols - chunk.size) { row.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f).apply { setMargins(dp(6), 0, dp(6), 0) }) }
            shelfContent.addView(row)
        }
    }

    private fun bookTile(t: String, sub: String?, coverUrl: String, onClick: () -> Unit) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(FrameLayout(context).apply {
            background = rounded(0xFF3A2F25.toInt(), 10); clipToOutline = true
            addView(label(t, 13f, bold = true).apply { gravity = Gravity.CENTER; setPadding(dp(8), 0, dp(8), 0) }, LayoutParams(MATCH, MATCH))
            addView(ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; if (coverUrl.isNotBlank()) Images.load(coverUrl, this) }, LayoutParams(MATCH, MATCH))
        }, LinearLayout.LayoutParams(MATCH, dp(150)))
        addView(label(t, 13f, bold = true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0) })
        if (!sub.isNullOrBlank()) addView(label(sub, 11f, color = 0xFFB8AE9C.toInt()).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        setOnClickListener { onClick() }
    }

    // ---------- reader ----------

    private fun buildReader() {
        val c = context
        val left = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(14), dp(10), dp(10))
            addView(cover.apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(0xFF3A2F25.toInt(), 10); clipToOutline = true },
                LinearLayout.LayoutParams(dp(120), dp(120)))
            addView(title.apply { textSize = 17f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(8), 0, 0) },
                LinearLayout.LayoutParams(dp(230), WRAP))
            addView(author.apply { textSize = 13f; setTextColor(0xFFB8AE9C.toInt()); gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END },
                LinearLayout.LayoutParams(dp(230), WRAP))
            addView(chapter.apply { textSize = 14f; setTextColor(0xFFFFD79A.toInt()); gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(8), 0, 0) },
                LinearLayout.LayoutParams(dp(230), WRAP))
            addView(time.apply { textSize = 12f; setTextColor(0xFF9A9A9A.toInt()); gravity = Gravity.CENTER })
            addView(LinearLayout(c).apply {
                gravity = Gravity.CENTER
                addView(btn(R.drawable.ms_prev) { if (player.currentMediaItemIndex > 0) player.seekTo(player.currentMediaItemIndex - 1, 0) else player.seekTo(0) })
                addView(btn(R.drawable.ms_replay30) { player.seekTo((player.currentPosition - 30_000).coerceAtLeast(0)) })
                addView(playBtn.also { style(it, true); it.setOnClickListener { playPause() } }, LinearLayout.LayoutParams(dp(60), dp(60)).apply { setMargins(dp(4), 0, dp(4), 0) })
                addView(btn(R.drawable.ms_forward30) { player.seekTo(player.currentPosition + 30_000) })
                addView(btn(R.drawable.ms_next) { if (player.hasNextMediaItem()) player.seekToNextMediaItem() })
            }, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(10) })
            addView(LinearLayout(c).apply {
                gravity = Gravity.CENTER
                addView(followBtn.apply { textSize = 13f; setTextColor(Color.WHITE); setPadding(dp(14), dp(8), dp(14), dp(8)); setOnClickListener { follow = !follow; updateFollow(); scrollPage(force = true) } })
                addView(TextView(c).apply {
                    textSize = 13f; setTextColor(Color.WHITE); setPadding(dp(14), dp(8), dp(14), dp(8)); withIcon(this, R.drawable.ms_list, "Chapters", 16)
                    background = rounded(0x33FFFFFF, 999); setOnClickListener { showChapters() }
                }, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(8) })
            }, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(10) })
        }
        setupPage(page)
        val right = FrameLayout(c).apply {
            setBackgroundColor(0xFFF4EEDF.toInt())
            addView(page, LayoutParams(MATCH, MATCH))
            pageBox = this
            addView(pageNote.apply { textSize = 18f; setTextColor(0xFF5A4A3A.toInt()); gravity = Gravity.CENTER; setPadding(dp(30), 0, dp(30), 0); visibility = GONE }, LayoutParams(MATCH, MATCH))
        }
        reader.addView(left, LinearLayout.LayoutParams(dp(260), MATCH))
        reader.addView(right, LinearLayout.LayoutParams(0, MATCH, 1f))
        updateFollow()
    }

    /** Bumped when the car screen closes, so a book that finishes loading afterwards is dropped. */
    private var opening = 0

    private fun openBook(id: String) {
        if (book?.id == id) { showReader(); return }
        val g = ++opening
        pause()
        shelf.visibility = GONE; reader.visibility = VISIBLE
        title.text = tr("Opening…"); author.text = ""; chapter.text = ""; time.text = ""
        Net.io.execute {
            val b = Books.load(id)
            Net.main.post {
                if (g != opening || !isShown) return@post // closed, hidden or another book opened meanwhile
                if (b == null || b.chapters.isEmpty()) { title.text = tr("Couldn't open this book"); author.text = tr("Check the connection and try again"); return@post }
                startBook(b)
            }
        }
    }

    private fun showReader() { shelf.visibility = GONE; reader.visibility = VISIBLE; update() }

    private fun startBook(b: Books.Book) {
        book = b
        title.text = b.title; author.text = b.author
        cover.setImageDrawable(null); if (b.cover.isNotBlank()) Images.load(b.cover, cover)
        player.setMediaItems(b.chapters.map { ch ->
            MediaItem.Builder().setUri(ch.url)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(ch.title).setArtist(b.author).setAlbumTitle(b.title).build()).build()
        })
        val (ci, pos) = Books.progress(context, b.id)
        player.seekTo(ci.coerceIn(0, b.chapters.size - 1), pos)
        player.prepare(); player.play()
        val url = b.readUrl
        if (url != null) { pageNote.visibility = GONE; page.visibility = VISIBLE; page.loadUrl(url) }
        else { page.visibility = GONE; pageNote.visibility = VISIBLE; pageNote.text = tr("This recording has no matching text online. Just listen 🎧") }
        Books.saveProgress(context, b, ci, pos)
        update()
    }

    private fun showChapters() {
        val b = book ?: return
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(10)); setBackgroundColor(0xF0141110.toInt()) }
        val overlay = FrameLayout(context).apply { isClickable = true; setBackgroundColor(0x99000000.toInt()) }
        b.chapters.forEachIndexed { i, ch ->
            list.addView(label("${i + 1}.  ${ch.title}" + (if (ch.seconds > 0) tr("   · %1\$s min", ch.seconds / 60) else ""), 16f,
                bold = i == player.currentMediaItemIndex, color = if (i == player.currentMediaItemIndex) 0xFFFFD79A.toInt() else Color.WHITE).apply {
                setPadding(0, dp(10), 0, dp(10))
                setOnClickListener { player.seekTo(i, 0); player.play(); removeView(overlay) }
            })
        }
        overlay.addView(ScrollView(context).apply { addView(list) }, LayoutParams(dp(520), MATCH, Gravity.CENTER))
        overlay.setOnClickListener { removeView(overlay) }
        addView(overlay, LayoutParams(MATCH, MATCH))
    }

    // ---------- following the text ----------

    private fun update() {
        val b = book ?: return
        val i = player.currentMediaItemIndex
        chapter.text = b.chapters.getOrNull(i)?.title?.let { tr("Chapter %1\$s of %2\$s · %3\$s", i + 1, b.chapters.size, it) }.orEmpty()
        val pos = player.currentPosition / 1000; val dur = (player.duration.takeIf { it > 0 } ?: 0) / 1000
        time.text = if (dur > 0) "${mmss(pos)} / ${mmss(dur)}" else mmss(pos)
        updateButton()
        if (++ticks % 3 == 0) { scrollPage(); if (player.isPlaying) save() }
    }

    /** Puts the page where the narrator is: at the matching chapter heading if the book's chapters line up, otherwise by time. */
    private fun scrollPage(force: Boolean = false) {
        val b = book ?: return
        if (!follow || reader.visibility != VISIBLE || page.visibility != VISIBLE) return
        val i = player.currentMediaItemIndex
        val dur = player.duration.takeIf { it > 0 } ?: (b.chapters.getOrNull(i)?.seconds?.times(1000L) ?: 0L)
        val f = if (dur > 0) (player.currentPosition.toDouble() / dur).coerceIn(0.0, 1.0) else 0.0
        val before = b.chapters.take(i).sumOf { it.seconds }.toDouble()
        val total = b.totalSeconds.toDouble().coerceAtLeast(1.0)
        val overall = ((before + f * (b.chapters.getOrNull(i)?.seconds ?: 0)) / total).coerceIn(0.0, 1.0)
        page.evaluateJavascript("window.__laybyFollow && __laybyFollow($i, ${b.chapters.size}, $f, $overall, ${if (force) "true" else "false"})", null)
    }

    private fun updateFollow() {
        withIcon(followBtn, R.drawable.ms_follow, if (follow) "Following" else tr("Follow off"), 16)
        followBtn.background = rounded(if (follow) 0xFF8A5A2B.toInt() else 0x33FFFFFF, 999)
    }

    private fun updateButton() { playBtn.setImageResource(if (isPlaying) R.drawable.ms_pause else R.drawable.ms_play) }

    private fun save() {
        val b = book ?: return
        val p = playerOrNull ?: return
        Books.saveProgress(context, b, p.currentMediaItemIndex, p.currentPosition)
    }

    // ---------- helpers ----------

    private fun mmss(s: Long) = if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)

    private fun section(t: String) = label(t, 15f, bold = true, color = 0xFFB8AE9C.toInt()).apply { setPadding(dp(2), dp(14), 0, dp(4)) }

    private fun label(t: String, size: Float, bold: Boolean = false, color: Int = Color.WHITE) = TextView(context).apply {
        text = t; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun btn(res: Int, onClick: () -> Unit) = ImageView(context).apply {
        setImageResource(res); style(this, false); setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { setMargins(dp(2), 0, dp(2), 0) }
    }

    private fun style(v: ImageView, big: Boolean) {
        v.scaleType = ImageView.ScaleType.FIT_CENTER
        val pad = dp(if (big) 14 else 11); v.setPadding(pad, pad, pad, pad)
        v.setColorFilter(if (big) Color.BLACK else Color.WHITE)
        v.background = rounded(if (big) 0xFFFFC46B.toInt() else 0x33FFFFFF, 999)
    }

    /** A Material Symbols icon on the left of a text button. */
    private fun withIcon(v: TextView, res: Int, text: String, sizeDp: Int = 18) {
        v.text = text
        val d = context.getDrawable(res)?.mutate()?.apply { setTint(v.currentTextColor); setBounds(0, 0, dp(sizeDp), dp(sizeDp)) }
        v.setCompoundDrawablesRelative(d, null, null, null)
        v.compoundDrawablePadding = dp(8)
    }


    private fun rounded(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val MATCH = LayoutParams.MATCH_PARENT
        private const val WRAP = LayoutParams.WRAP_CONTENT

        /**
         * Makes Gutenberg pages easy to read on the car screen (comfortable width, warm paper, bigger pictures)
         * and adds __laybyFollow(), which scrolls to where the narrator is.
         */
        private const val STYLE_JS = """
(function(){
  var st=document.createElement('style');
  st.textContent='body{background:#F4EEDF!important;color:#2B2118!important;max-width:44em;margin:0 auto!important;padding:1.2em 1.6em 40vh!important;font-family:Georgia,serif!important;line-height:1.6!important}'+
   'img{max-width:100%!important;height:auto!important;display:block;margin:1em auto}'+
   'section.pg-boilerplate,#pg-header,#pg-footer,.pg-boilerplate,#pg-machine-header{display:none!important}'+
   'h1,h2,h3{color:#5A3A1A!important}';
  document.head.appendChild(st);
  function heads(){
    var h=[].slice.call(document.querySelectorAll('h2,h3')).filter(function(e){return e.offsetParent!==null && e.textContent.trim().length>0;});
    var c=h.filter(function(e){return /chap|capitol|cap\.|parte|part |book |libro|chant|kapitel|^[ivxlc]+\.?$/i.test(e.textContent.trim());});
    return c.length>=3?c:h;
  }
  var last=-1;
  window.__laybyFollow=function(i,n,f,overall,force){
    var h=heads(), y;
    var max=document.documentElement.scrollHeight-window.innerHeight;
    if(h.length>=n && n>1){
      var off=h.length-n; var a=h[i+off]; var b=h[i+off+1];
      var top=a.getBoundingClientRect().top+window.scrollY;
      var end=b?b.getBoundingClientRect().top+window.scrollY:document.documentElement.scrollHeight;
      y=top+(end-top)*f-window.innerHeight*0.25;
    } else { y=max*overall; }
    y=Math.max(0,Math.min(max,y));
    if(force||Math.abs(y-window.scrollY)>window.innerHeight*0.15){ window.scrollTo({top:y,behavior:force?'auto':'smooth'}); }
  };
})();
"""
    }
}
