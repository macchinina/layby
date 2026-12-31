package app.layby

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.text.TextUtils
import android.util.Size
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

/**
 * "Phone videos" on the car: the videos saved on the phone (camera, downloads, recordings), newest first.
 * Tap one to play it full screen; Back returns to the list. Each video continues where you left it.
 */
class VideosView(ctx: Context) : FrameLayout(ctx) {
    class Video(val id: Long, val uri: Uri, val name: String, val durationMs: Long,
        /** Where its position is kept; a podcast episode's video (6.1) has its own key and goes back to Podcasts. */
        val key: String = "pos_$id", val from: String = "", val startMs: Long = 0)

    private val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(24)) }
    private val scroll = ScrollView(ctx).apply { addView(listBox) }
    private val playerView = PlayerView(ctx).apply {
        visibility = GONE
        setBackgroundColor(Color.BLACK)
        controllerShowTimeoutMs = 3000
        setShowNextButton(false); setShowPreviousButton(false)
    }
    private var playerOrNull: ExoPlayer? = null
    private val player: ExoPlayer
        get() = playerOrNull ?: MediaAudio.player(context).also { playerOrNull = it; playerView.player = it; MediaAudio.explainSilence(it, playerView) }
    private var current: Video? = null

    init {
        setBackgroundColor(0xFF12121A.toInt())
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(playerView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    val isPlaying: Boolean get() = playerOrNull?.isPlaying == true
    val title: String get() = current?.name ?: ""

    /** The phone video for the car's displays: its name, its thumbnail, where we are in it. */
    val nowInfo: NowInfo? get() {
        val v = current ?: return null; val p = playerOrNull ?: return null
        return NowInfo(p.isPlaying, v.name, if (v.from.isNotEmpty()) v.from else tr("Phone videos"), null, v.uri, p.currentPosition.coerceAtLeast(0), p.duration.takeIf { it > 0 } ?: v.durationMs)
    }

    /** Simple controls: play the video picked in the car's own list. */
    fun playById(id: Long) {
        Net.io.execute {
            val v = load(context).firstOrNull { it.id == id }
            if (v != null) post { play(v) }
        }
    }

    fun start() { if (playerView.visibility != VISIBLE) render() }

    /** 6.1: a podcast episode that comes as a video (parked only, checked by the car screen). */
    fun playUrl(key: String, url: String, name: String, from: String, startMs: Long) {
        play(Video(-1, Uri.parse(url), name, 0, key = key, from = from, startMs = startMs))
    }

    /** Back from a podcast video: the car screen goes back to Podcasts. */
    var onUrlBack: ((String) -> Unit)? = null

    fun playPause() {
        val p = playerOrNull ?: return
        if (p.isPlaying) p.pause() else p.play()
    }

    fun setPlaying(on: Boolean) { val p = playerOrNull ?: return; if (on) p.play() else p.pause() }

    fun seekBy(ms: Long) { val p = playerOrNull ?: return; p.seekTo((p.currentPosition + ms).coerceAtLeast(0)) }

    fun pause() { if (playerOrNull?.isPlaying == true) playerOrNull?.pause(); savePosition() }

    /** Back: from the player to the list. False when already on the list. */
    fun back(): Boolean {
        if (playerView.visibility != VISIBLE) return false
        savePosition()
        playerOrNull?.stop()
        val from = current?.from.orEmpty()
        current = null
        if (from.isNotEmpty()) { playerView.visibility = GONE; scroll.visibility = VISIBLE; onUrlBack?.invoke(from); return true }
        playerView.visibility = GONE
        scroll.visibility = VISIBLE
        render()
        return true
    }

    /** The car screen is closing: free the player. */
    fun release() {
        savePosition()
        playerOrNull?.release(); playerOrNull = null
        playerView.player = null
        current = null
        playerView.visibility = GONE
        scroll.visibility = VISIBLE
    }

    private fun play(v: Video) {
        current = v
        scroll.visibility = GONE
        playerView.visibility = VISIBLE
        val p = player
        p.setMediaItem(MediaItem.fromUri(v.uri))
        p.prepare()
        val at = prefs().getLong(v.key, v.startMs)
        if (at > 5000 && (v.durationMs <= 0 || at < v.durationMs - 10_000)) p.seekTo(at)
        p.playWhenReady = true
        endListener?.let { p.removeListener(it) }
        endListener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                // Watched to the end: next time it starts from the beginning.
                if (state == Player.STATE_ENDED) prefs().edit().remove(v.key).apply()
            }
        }.also { p.addListener(it) }
    }
    private var endListener: Player.Listener? = null

    private fun savePosition() {
        val v = current ?: return
        val p = playerOrNull ?: return
        if (p.playbackState == Player.STATE_ENDED) return
        prefs().edit().putLong(v.key, p.currentPosition).apply()
    }

    private fun prefs() = context.getSharedPreferences("phone_videos", Context.MODE_PRIVATE)

    private var renderGen = 0

    /** The list's order (kept for next time) and the name filter typed with the keyboard button (#43). */
    private var sort: String
        get() = Prefs.sp(context).getString("videos_sort", "new") ?: "new"
        set(v) { Prefs.sp(context).edit().putString("videos_sort", v).apply() }
    private var query = ""

    /** The keyboard button's text: shows only the videos whose name contains it. */
    fun search(q: String) { query = q.trim(); if (playerView.visibility != VISIBLE) render() }

    private fun chip(label: String, onTap: () -> Unit) = text(label, 14f, bold = true).apply {
        setPadding(dp(14), dp(8), dp(14), dp(8))
        background = GradientDrawable().apply { setColor(0xFF2E3242.toInt()); cornerRadius = dp(18).toFloat() }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(8) }
        setOnClickListener { onTap() }
    }

    private fun render() {
        val g = ++renderGen // two quick opens must not both add their list (every video twice)
        listBox.removeAllViews()
        listBox.addView(text(tr("Phone videos"), 22f, bold = true))
        if (!hasAccess(context)) {
            listBox.addView(text(tr("On the phone, open Layby › Phone videos on the car and tap Allow, so Layby can show the videos saved on your phone."), 15f, 0xFFB8B8C8.toInt()).apply { setPadding(0, dp(10), 0, 0) })
            return
        }
        val order = sort; val q = query
        Net.io.execute {
            val vids = load(context, order, q)
            post {
                if (g != renderGen) return@post
                if (vids.isEmpty() && q.isEmpty()) {
                    listBox.addView(text(tr("No videos saved on this phone yet."), 15f, 0xFFB8B8C8.toInt()).apply { setPadding(0, dp(10), 0, 0) })
                    return@post
                }
                // Order and search: one chip changes the order (newest, oldest, name, size), the other clears a search.
                listBox.addView(LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, dp(4))
                    addView(chip("⇅  " + tr("Change order")) {
                        sort = when (sort) { "new" -> "old"; "old" -> "name"; "name" -> "size"; else -> "new" }; render()
                    })
                    if (q.isNotEmpty()) addView(chip("✕  " + tr("Clear search")) { query = ""; render() })
                })
                val count = when (order) {
                    "old" -> tr("%1\$s videos · oldest first", vids.size)
                    "name" -> tr("%1\$s videos · by name", vids.size)
                    "size" -> tr("%1\$s videos · largest first", vids.size)
                    else -> tr("%1\$s videos · newest first", vids.size)
                }
                listBox.addView(text(if (q.isEmpty()) count else tr("Results for “%1\$s” · %2\$s", q, vids.size), 13f, 0xFF9C9EAD.toInt()).apply { setPadding(0, dp(4), 0, dp(2)) })
                if (q.isEmpty()) listBox.addView(text(tr("Search by name with the keyboard button on the left."), 12f, 0xFF7E8090.toInt()).apply { setPadding(0, 0, 0, dp(8)) })
                if (vids.isEmpty()) { listBox.addView(text(tr("No videos match “%1\$s”.", q), 15f, 0xFFB8B8C8.toInt()).apply { setPadding(0, dp(10), 0, 0) }); return@post }
                addRows(vids, 0)
            }
        }
    }

    /**
     * Rows a page at a time: a phone with thousands of videos used to build every row and thumbnail at once,
     * which filled the memory and held up everything else (#7).
     */
    private fun addRows(vids: List<Video>, from: Int) {
        val to = minOf(vids.size, from + PAGE)
        for (i in from until to) listBox.addView(row(vids[i]))
        if (to < vids.size) listBox.addView(text(tr("Show more (%1\$s)", vids.size - to), 16f, bold = true).apply {
            gravity = Gravity.CENTER; setPadding(dp(12), dp(14), dp(12), dp(14))
            background = GradientDrawable().apply { setColor(0xFF2E3242.toInt()); cornerRadius = dp(12).toFloat() }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
            setOnClickListener { listBox.removeView(this); addRows(vids, to) }
        })
    }

    private fun row(v: Video): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), dp(8), dp(8), dp(8))
        background = GradientDrawable().apply { setColor(0xFF1E1E2A.toInt()); cornerRadius = dp(12).toFloat() }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        val thumb = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0xFF2A2A3A.toInt())
        }
        addView(thumb, LinearLayout.LayoutParams(dp(112), dp(63)))
        val cached = thumbs.get(v.id)
        if (cached != null) thumb.setImageBitmap(cached)
        else if (Build.VERSION.SDK_INT >= 29) Net.thumbs.execute {
            val bmp = try { context.contentResolver.loadThumbnail(v.uri, Size(224, 126), null) } catch (e: Exception) { null }
            if (bmp != null) { thumbs.put(v.id, bmp); thumb.post { thumb.setImageBitmap(bmp) } }
        }
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0) }
        col.addView(text(v.name, 16f, bold = true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
        val pos = prefs().getLong("pos_${v.id}", 0L)
        val sub = duration(v.durationMs) + if (pos > 5000) tr(" · continue from %1\$s", duration(pos)) else ""
        col.addView(text(sub, 13f, 0xFF9C9EAD.toInt()))
        addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        setOnClickListener { play(v) }
    }

    private fun duration(ms: Long): String {
        if (ms <= 0) return "Video"
        val s = ms / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }

    private fun text(t: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(context).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val PAGE = 40
        /** Recent thumbnails, at most 8 MB. */
        private val thumbs = object : android.util.LruCache<Long, android.graphics.Bitmap>(8 * 1024 * 1024) {
            override fun sizeOf(key: Long, value: android.graphics.Bitmap) = value.byteCount
        }

        val PERMISSION: String = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE

        fun hasAccess(c: Context) = c.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED ||
            (Build.VERSION.SDK_INT >= 34 && c.checkSelfPermission("android.permission.READ_MEDIA_VISUAL_USER_SELECTED") == PackageManager.PERMISSION_GRANTED)

        fun load(c: Context, sort: String = "new", query: String = ""): List<Video> {
            val out = ArrayList<Video>()
            val coll = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            val cols = arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.DURATION)
            val order = when (sort) {
                "old" -> MediaStore.Video.Media.DATE_ADDED + " ASC"
                "name" -> MediaStore.Video.Media.DISPLAY_NAME + " COLLATE NOCASE ASC"
                "size" -> MediaStore.Video.Media.SIZE + " DESC"
                else -> MediaStore.Video.Media.DATE_ADDED + " DESC"
            }
            // Part of the name, any case; % and _ typed by the user are taken literally.
            val esc = query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
            val where = if (query.isEmpty()) null else MediaStore.Video.Media.DISPLAY_NAME + " LIKE ? ESCAPE '\\'"
            val args = if (query.isEmpty()) null else arrayOf("%$esc%")
            try {
                c.contentResolver.query(coll, cols, where, args, order)?.use { cur ->
                    val iId = cur.getColumnIndexOrThrow(cols[0]); val iName = cur.getColumnIndexOrThrow(cols[1]); val iDur = cur.getColumnIndexOrThrow(cols[2])
                    while (cur.moveToNext() && out.size < 500) {
                        val id = cur.getLong(iId)
                        out += Video(id, ContentUris.withAppendedId(coll, id), cur.getString(iName)?.substringBeforeLast('.') ?: "Video", cur.getLong(iDur))
                    }
                }
            } catch (e: Exception) {}
            return out
        }
    }
}
