package app.layby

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
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

/**
 * "My media" on the car: your Jellyfin or Emby servers. Continue watching, next episodes and your libraries;
 * tap to play in Layby's own player. Films and series play while parked (the car covers them while moving),
 * music keeps playing. Where you stop is sent back to the server.
 */
class MediaView(ctx: Context) : FrameLayout(ctx) {
    private val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(24)) }
    private val scroll = ScrollView(ctx).apply { addView(listBox) }
    private val playerView = PlayerView(ctx).apply { visibility = GONE; setBackgroundColor(Color.BLACK); controllerShowTimeoutMs = 3000 }
    private var playerOrNull: ExoPlayer? = null
    private val player: ExoPlayer get() = playerOrNull ?: MediaAudio.player(context).also { p ->
        playerOrNull = p; playerView.player = p; MediaAudio.explainSilence(p, playerView)
        p.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { report(paused = !isPlaying) }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) return // play() reports the start itself
                // The item that just ended (or was skipped): report it where it was left, so a finished episode counts as watched.
                val old = queue.getOrNull(queueIndex); val s = queueServer
                if (old != null && s != null && !ended) { removeCallbacks(progressTick)
                    MediaServers.reportStopped(context, s, old.id, if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) old.runTicks / 10_000 else lastPos) }
                ended = false; queueIndex = p.currentMediaItemIndex; startReport()
            }
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED && !ended) { stopReport(); ended = true } }
        })
    }

    /** Where Back goes: a stack of pages (server home, a library, a series, a season…). */
    private data class Page(val server: MediaServers.Server?, val parent: MediaServers.Item?)
    private val stack = ArrayList<Page>()
    private var queue: List<MediaServers.Item> = emptyList(); private var queueIndex = 0; private var queueServer: MediaServers.Server? = null
    private var ended = false; private var lastPos = 0L
    private val progressTick = object : Runnable { override fun run() { report(paused = playerOrNull?.isPlaying != true); postDelayed(this, 15_000) } }

    init {
        setBackgroundColor(0xFF12121A.toInt())
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(playerView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    val isPlaying get() = playerOrNull?.isPlaying == true
    val title: String get() = queue.getOrNull(queueIndex)?.name ?: ""

    /** The film or episode for the car's displays: name, series (or server), poster, where we are in it. */
    val nowInfo: NowInfo? get() {
        val it = queue.getOrNull(queueIndex) ?: return null; val p = playerOrNull ?: return null
        val s = queueServer
        val art = try { if (s != null) MediaServers.imageUrl(s, it) else null } catch (_: Exception) { null }
        return NowInfo(p.isPlaying, it.name, it.seriesName ?: s?.name ?: "", art, null, p.currentPosition.coerceAtLeast(0), p.duration.takeIf { d -> d > 0 } ?: 0)
    }

    fun start() {
        Kodi.ensureAuth(context)
        if (playerView.visibility == VISIBLE) return
        if (stack.isEmpty()) { val all = MediaServers.all(context); stack += Page(if (all.size == 1) all[0] else null, null) }
        render()
    }
    fun playPause() { val p = playerOrNull ?: return; if (p.isPlaying) p.pause() else p.play() }
    fun setPlaying(on: Boolean) { val p = playerOrNull ?: return; if (on) p.play() else p.pause() }
    fun seekBy(ms: Long) { val p = playerOrNull ?: return; p.seekTo((p.currentPosition + ms).coerceAtLeast(0)) }
    fun next() { playerOrNull?.takeIf { it.hasNextMediaItem() }?.seekToNextMediaItem() }
    fun previous() { playerOrNull?.seekToPreviousMediaItem() }
    fun pause() { if (playerOrNull?.isPlaying == true) playerOrNull?.pause() }
    /** Leaving My media for another screen: a film stops (where you were is saved); music carries on. */
    fun leave() { if (playerView.visibility == VISIBLE && queue.getOrNull(queueIndex)?.let { isAudio(it) } != true) back() }

    /** Back: player → list, then up one page. False when at the top. */
    fun back(): Boolean {
        if (playerView.visibility == VISIBLE) {
            // Music keeps playing in the background; video stops.
            val music = queue.getOrNull(queueIndex)?.let { isAudio(it) } == true
            if (!music) { stopReport(); playerOrNull?.stop() }
            playerView.visibility = GONE; scroll.visibility = VISIBLE; render(); return true
        }
        if (stack.size > 1) { stack.removeAt(stack.size - 1); render(); return true }
        return false
    }

    fun release() {
        stopReport(); removeCallbacks(progressTick)
        playerOrNull?.release(); playerOrNull = null; playerView.player = null
        playerView.visibility = GONE; scroll.visibility = VISIBLE; stack.clear()
    }

    private fun isAudio(it: MediaServers.Item) = it.mediaType == "Audio" || it.type == "Audio"

    // ---------- pages ----------
    private fun render() {
        listBox.removeAllViews()
        val page = stack.lastOrNull() ?: return
        val servers = MediaServers.all(context)
        if (servers.isEmpty()) {
            listBox.addView(text(tr("My media"), 22f, bold = true))
            listBox.addView(text(tr("Watch and listen to your own Plex, Jellyfin, Emby or Kodi library here. On the phone, open Layby › My media and sign in to your server."), 15f, 0xFFB8B8C8.toInt()).apply { setPadding(0, dp(10), 0, 0) })
            return
        }
        // nowPlaying strip: music still playing in the background
        if (isPlaying && playerView.visibility != VISIBLE) listBox.addView(nowPlayingRow())
        val s = page.server
        if (s == null) { // pick a server
            listBox.addView(text(tr("My media"), 22f, bold = true))
            servers.forEach { sv -> listBox.addView(listRow(sv.name, "${sv.kindName} · ${sv.user}") { stack += Page(sv, null); render() }) }
            return
        }
        val parent = page.parent
        listBox.addView(text(parent?.name ?: s.name, 22f, bold = true))
        listBox.addView(text(tr("Loading…"), 14f, 0xFF9C9EAD.toInt()).apply { tag = "loading" })
        Net.io.execute {
            try {
                if (parent == null) {
                    val resume = try { MediaServers.resume(context, s) } catch (e: Exception) { emptyList() }; val next = MediaServers.nextUp(context, s)
                    val latest = MediaServers.latest(context, s); val libs = MediaServers.libraries(context, s)
                    post {
                        if (stack.lastOrNull() != page) return@post
                        listBox.findViewWithTag<View>("loading")?.let { listBox.removeView(it) }
                        if (resume.isNotEmpty()) { listBox.addView(section(tr("Continue watching"))); listBox.addView(posterRow(s, resume)) }
                        if (next.isNotEmpty()) { listBox.addView(section(tr("Next up"))); listBox.addView(posterRow(s, next)) }
                        if (latest.isNotEmpty()) { listBox.addView(section(tr("Recently added"))); listBox.addView(posterRow(s, latest)) }
                        listBox.addView(section(tr("Libraries")))
                        libs.forEach { lib -> listBox.addView(listRow(lib.name, null) { stack += Page(s, lib); render() }) }
                        if (servers.size > 1) listBox.addView(listRow(tr("Other servers"), null) { stack.clear(); stack += Page(null, null); render() })
                    }
                } else {
                    val kids = MediaServers.children(context, s, parent.id)
                    post {
                        if (stack.lastOrNull() != page) return@post
                        listBox.findViewWithTag<View>("loading")?.let { listBox.removeView(it) }
                        if (kids.isEmpty()) { listBox.addView(text(tr("Nothing here yet."), 15f, 0xFFB8B8C8.toInt())); return@post }
                        val playable = kids.filter { !it.isFolder }
                        if (playable.isNotEmpty() && playable.all { isAudio(it) }) {
                            // an album: one row per song, tap to play from there
                            listBox.addView(listRow("▶  " + tr("Play all"), null) { play(s, playable, 0) })
                            playable.forEachIndexed { i, it -> listBox.addView(listRow(it.name, it.sub.ifBlank { null }) { play(s, playable, i) }) }
                        } else grid(s, kids)
                    }
                }
            } catch (e: Exception) {
                post { listBox.findViewWithTag<View>("loading")?.let { listBox.removeView(it) }
                    listBox.addView(text(tr("Couldn't reach %1\$s. The phone needs to reach the server (same Wi-Fi, a VPN or a public address).", s.name) + "\n" + (e.message ?: ""), 15f, 0xFFFFB3A8.toInt())) }
            }
        }
    }

    private fun open(s: MediaServers.Server, it: MediaServers.Item, siblings: List<MediaServers.Item>) {
        if (it.isFolder || it.type == "Series" || it.type == "Season" || it.type == "MusicAlbum" || it.type == "BoxSet") { stack += Page(s, it); render(); return }
        val playable = siblings.filter { !it.isFolder }
        play(s, playable, playable.indexOf(it).coerceAtLeast(0))
    }

    private fun play(s: MediaServers.Server, list: List<MediaServers.Item>, index: Int) {
        if (list.isEmpty()) return
        stopReport()
        queue = list; queueIndex = index; queueServer = s; ended = false
        val p = player
        p.setMediaItems(list.map { MediaItem.Builder().setUri(MediaServers.streamUrl(s, it)).setMediaId(it.id)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(it.name).setArtist(it.sub).build()).build() }, index,
            list[index].posTicks.takeIf { t -> t > 0 && (list[index].runTicks == 0L || t < list[index].runTicks - 300_000_000) }?.div(10_000) ?: 0L)
        p.prepare(); p.playWhenReady = true
        if (!isAudio(list[index])) { scroll.visibility = GONE; playerView.visibility = VISIBLE }
        else render() // music: stay on the list, with the now-playing row on top
        startReport()
    }

    private fun startReport() { val s = queueServer ?: return; val it = queue.getOrNull(queueIndex) ?: return; ended = false
        MediaServers.reportStart(context, s, it.id, playerOrNull?.currentPosition ?: 0); removeCallbacks(progressTick); postDelayed(progressTick, 15_000) }
    private fun report(paused: Boolean) { val s = queueServer ?: return; val it = queue.getOrNull(queueIndex) ?: return; val p = playerOrNull ?: return
        if (ended) return; lastPos = p.currentPosition
        MediaServers.reportProgress(context, s, it.id, p.currentPosition, paused) }
    private fun stopReport() { val s = queueServer ?: return; val it = queue.getOrNull(queueIndex) ?: return; val p = playerOrNull ?: return
        removeCallbacks(progressTick); if (ended) return; ended = true; MediaServers.reportStopped(context, s, it.id, p.currentPosition) }

    // ---------- pieces ----------
    private fun posterRow(s: MediaServers.Server, list: List<MediaServers.Item>): View {
        val row = LinearLayout(context)
        list.forEach { row.addView(poster(s, it, list), LinearLayout.LayoutParams(dp(130), LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(12) }) }
        return HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    private fun grid(s: MediaServers.Server, list: List<MediaServers.Item>) {
        val cols = (width / dp(150)).coerceIn(3, 8)
        list.chunked(cols).forEach { chunk ->
            val r = LinearLayout(context)
            chunk.forEach { r.addView(poster(s, it, list), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(5), dp(5), dp(5), dp(5)) }) }
            repeat(cols - chunk.size) { r.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f)) }
            listBox.addView(r)
        }
    }

    private fun poster(s: MediaServers.Server, m: MediaServers.Item, siblings: List<MediaServers.Item>): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val wide = m.type == "Episode" || isAudio(m) || m.type == "MusicAlbum"
        val frame = FrameLayout(context).apply { background = GradientDrawable().apply { setColor(0xFF2A2A3A.toInt()); cornerRadius = dp(10).toFloat() }; clipToOutline = true }
        frame.addView(text(m.name, 13f, bold = true).apply { gravity = Gravity.CENTER; setPadding(dp(6), 0, dp(6), 0) }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        frame.addView(ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; Images.load(MediaServers.imageUrl(s, m), this) }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        if (m.runTicks > 0 && m.posTicks > 0) frame.addView(View(context).apply { setBackgroundColor(0xFF00A4DC.toInt()) },
            LayoutParams((dp(130) * (m.posTicks.toFloat() / m.runTicks)).toInt().coerceAtLeast(dp(4)), dp(4), Gravity.BOTTOM))
        addView(frame, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, if (wide) dp(110) else dp(190)))
        addView(text(m.seriesName?.takeIf { m.type == "Episode" } ?: m.name, 13f, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0) })
        val sub = if (m.type == "Episode") m.name else m.sub
        if (sub.isNotBlank()) addView(text(sub, 12f, 0xFF9C9EAD.toInt()).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        setOnClickListener { _ -> open(s, m, siblings) }
    }

    private fun nowPlayingRow(): View = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = GradientDrawable().apply { setColor(0xFF1B3A4B.toInt()); cornerRadius = dp(12).toFloat() }
        setPadding(dp(14), dp(10), dp(14), dp(10))
        addView(text("♫  " + title, 15f, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(text(if (isPlaying) "❚❚" else "▶", 18f, bold = true).apply { setPadding(dp(16), 0, dp(8), 0); setOnClickListener { playPause(); render() } })
        addView(text("⏭", 18f, bold = true).apply { setPadding(dp(8), 0, dp(4), 0); setOnClickListener { next(); postDelayed({ render() }, 300) } })
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
    }

    private fun section(t: String) = text(t, 15f, bold = true, color = 0xFFAAAAAA.toInt()).apply { setPadding(0, dp(16), 0, dp(8)) }

    private fun listRow(title: String, sub: String?, onClick: () -> Unit): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { setColor(0xFF1C1C26.toInt()); cornerRadius = dp(12).toFloat() }
        setPadding(dp(16), dp(12), dp(16), dp(12))
        addView(text(title, 17f, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        if (sub != null) addView(text(sub, 13f, 0xFF9C9EAD.toInt()).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) }
    }

    private fun text(t: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(context).apply {
        text = t; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
