package app.layby

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.metadata.icy.IcyInfo
import app.layby.core.History
import app.layby.core.Playback

/**
 * The radio's one player (5.0), shared by the car screen ([RadioView]), the steering-wheel buttons and Android Auto's
 * media list ([LaybyMediaService]). Before 5.0 it lived inside the car screen and only worked while it was open.
 */
object RadioPlayer {
    private lateinit var app: Context
    private val main = Handler(Looper.getMainLooper())
    private var playerOrNull: ExoPlayer? = null
    private val watchers = LinkedHashSet<() -> Unit>()

    /** The station playing (or paused), the song it announces, and a problem to show. */
    var station: Radio.Station? = null; private set
    var song: String? = null; private set
    var errorText: String? = null; private set
    /** Logos found later for stations saved without one (see [Radio.logoFor]); "" = none. */
    private val logos = java.util.concurrent.ConcurrentHashMap<String, String>()
    private var id3Title: String? = null
    private var id3Artist: String? = null
    private var retries = 0
    /** The list a station was picked from: next / previous go through it when there are no favourites. */
    private var queue: List<Radio.Station> = emptyList()

    fun watch(cb: () -> Unit) { watchers += cb }
    fun unwatch(cb: () -> Unit) { watchers -= cb }
    private fun changed() { watchers.toList().forEach { try { it() } catch (_: Exception) {} } }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) { changed() }
        override fun onPlaybackStateChanged(state: Int) { changed() }
        override fun onMetadata(metadata: Metadata) {
            for (i in 0 until metadata.length()) {
                val e = metadata.get(i)
                if (e is IcyInfo) { song = e.title?.trim()?.takeIf { it.isNotBlank() && it != "-" }; changed() }
                // HLS stations send the song as ID3 frames instead: title (TIT2) and artist (TPE1).
                if (e is androidx.media3.extractor.metadata.id3.TextInformationFrame) {
                    val v = e.values.firstOrNull()?.trim().orEmpty()
                    if (v.isNotBlank()) when (e.id) { "TIT2" -> id3Title = v; "TPE1" -> id3Artist = v }
                }
            }
            if (id3Title != null) {
                val s = listOfNotNull(id3Artist, id3Title).joinToString(" - ")
                if (s != song) { song = s; changed() }
            }
        }
        override fun onPlayerError(error: PlaybackException) {
            // A dropped stream (tunnel, weak signal): try again twice, a few seconds apart, then say so.
            val p = playerOrNull ?: return
            if (retries < 2 && station != null) { retries++; main.postDelayed({ if (playerOrNull === p && station != null && Playback.owner == "radio") { p.prepare(); p.play() } }, 4000L * retries); return }
            p.stop(); p.playWhenReady = false
            errorText = tr("This station isn't answering right now. Try another one.")
            changed()
        }
    }

    private fun player(c: Context): ExoPlayer = playerOrNull ?: run {
        app = c.applicationContext
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("Layby (+https://getlayby.com)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000).setReadTimeoutMs(20_000)
        Playback.register("radio") { pause() }
        MediaAudio.music(ExoPlayer.Builder(app))
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(app, http)))
            .build().also { it.addListener(listener); playerOrNull = it }
    }

    /** Is it playing, or about to (buffering)? False after a stop or an error, so Play starts it again. */
    private fun wants(p: ExoPlayer) = p.playWhenReady && p.playbackState != Player.STATE_IDLE && p.playbackState != Player.STATE_ENDED
    val isPlaying get() = playerOrNull?.isPlaying == true
    /** Playing or about to: the play button shows Pause. */
    val isOn get() = playerOrNull?.let { station != null && wants(it) } == true
    val hasPlayer get() = playerOrNull != null

    /** For the car's displays and media card: station, song, logo. Live, so no length. */
    val nowInfo: NowInfo? get() {
        val s = station ?: return null
        val p = playerOrNull ?: return null
        val playing = p.isPlaying || (p.playWhenReady && p.playbackState == Player.STATE_BUFFERING)
        // The album cover of the song when it can be found, otherwise the station's logo.
        val cover = if (Radio.coversOn(app)) SongArt.get(song, s.name) { changed() } else null
        val logo = s.logo.ifBlank { logos[s.id]?.ifBlank { null } }
        return NowInfo(playing, s.name, song ?: errorText ?: tr("Radio · %1\$s", s.country.ifBlank { "Layby" }), cover ?: logo)
    }

    /** Plays a station; [from] is the list it was picked in. [count]: a station picked, not next / previous. */
    fun play(c: Context, s: Radio.Station, from: List<Radio.Station> = emptyList(), count: Boolean = true) {
        val p = player(c)
        station = s; song = null; errorText = null; retries = 0; id3Title = null; id3Artist = null
        if (from.isNotEmpty()) queue = from
        Playback.claim("radio")
        val item = MediaItem.Builder().setUri(s.url)
            .apply { if (s.hls || s.url.contains(".m3u8", true)) setMimeType(MimeTypes.APPLICATION_M3U8) }
            .setMediaMetadata(MediaMetadata.Builder().setTitle(s.name).build())
            .build()
        p.setMediaItem(item); p.prepare(); p.play()
        if (s.logo.isBlank() && s.id.length > 20 && !logos.containsKey(s.id)) {
            logos[s.id] = ""
            Net.io.execute { val l = Radio.logoFor(s.id); if (l.isNotBlank()) { logos[s.id] = l; main.post { changed() } } }
        }
        Radio.played(app, s)
        History.add(app, "radio", s.id, s.name)
        if (count) Stats.track(app, "feature_open", mapOf("feature" to "radio"))
        changed()
    }

    /** A paused live stream starts again from now, not from where it stopped. */
    fun playPause(c: Context) {
        val p = playerOrNull
        val s = station ?: (Radio.favourites(c).firstOrNull() ?: Radio.last(c))?.also { play(c, it); return } ?: return
        if (p == null) { play(c, s); return }
        if (wants(p)) stopStream(p)
        else { errorText = null; retries = 0; Playback.claim("radio"); p.seekToDefaultPosition(); p.prepare(); p.play() }
        changed()
    }
    fun setPlaying(c: Context, on: Boolean) { if (on != isOn) playPause(c) }
    /** Paused for good: the stream is closed so it doesn't keep downloading on mobile data. Play opens it again at "now". */
    fun pause() { playerOrNull?.let { stopStream(it) }; changed() }
    private fun stopStream(p: ExoPlayer) { p.playWhenReady = false; p.stop() }

    /** Next / previous (steering wheel, players): through your favourites, or the list the station came from. */
    fun step(c: Context, forward: Boolean) {
        val next = nextStation(Radio.favourites(c).ifEmpty { queue }, station?.id, forward) ?: return
        play(c, next, count = false)
    }

    /** Pure, for tests: the station after (or before) [currentId] in [seq], wrapping round; the first one if none. */
    fun nextStation(seq: List<Radio.Station>, currentId: String?, forward: Boolean): Radio.Station? {
        if (seq.isEmpty()) return null
        val i = seq.indexOfFirst { it.id == currentId }
        return seq[if (i < 0) 0 else Math.floorMod(i + if (forward) 1 else -1, seq.size)]
    }

    /** Starts the last station (or the first favourite): the driving screen's Radio button. */
    fun playLast(c: Context) {
        val s = station ?: Radio.last(c) ?: Radio.favourites(c).firstOrNull() ?: return
        if (s.id == station?.id && playerOrNull != null) { if (!isOn) playPause(c) } else play(c, s)
    }

    /** Freed when nothing can control it any more (car screen closed and no media list open). */
    fun release() {
        playerOrNull?.release(); playerOrNull = null
        Playback.unregister("radio")
        changed()
    }
}
