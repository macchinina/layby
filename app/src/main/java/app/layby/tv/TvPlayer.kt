package app.layby.tv

import app.layby.tr
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.view.TextureView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.SubtitleView
import app.layby.Net
import java.util.Locale

/**
 * Live TV player with automatic backup: if a stream errors or stalls, it moves to the same
 * channel on the next source, without the user doing anything. Also: audio and subtitle choice.
 */
class TvPlayer(
    private val ctx: Context,
    texture: TextureView,
    private val subtitles: SubtitleView,
    private val onStatus: (String) -> Unit,
    private val onVideoSize: (Int, Int) -> Unit,
    private val onTracks: () -> Unit,
) {

    /** One choice in the audio or subtitle list. group == null means "subtitles off". */
    class TrackOption(val label: String, val type: Int, val group: Tracks.Group?, val index: Int, val selected: Boolean)

    private val http = DefaultHttpDataSource.Factory()
        .setUserAgent(TvNet.UA)
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(10_000)
        .setReadTimeoutMs(15_000)

    val player: ExoPlayer = app.layby.MediaAudio.movie(ExoPlayer.Builder(ctx))
        .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(ctx, http)))
        .build()

    private var streams: List<Pair<String, String>> = emptyList()
    private var index = 0
    var channel: Channel? = null; private set

    private val stallCheck = Runnable { if (!released && player.playbackState == Player.STATE_BUFFERING) failover(tr("the stream stalled")) }

    // 5.1 films and episodes: where to start again after any restart (pause timeout, network change, failover),
    // saved every 20 s while playing and whenever the stream is stopped.
    private val isVod: Boolean get() = channel?.key?.startsWith("vod:") == true
    private var resumeMs = 0L
    private fun vodUrl() = channel?.streams?.values?.firstOrNull()
    private fun remember() {
        if (released || !isVod) return
        val pos = try { player.currentPosition } catch (_: Exception) { 0L }
        if (pos <= 0 || player.playbackState == Player.STATE_IDLE) return
        resumeMs = pos
        val dur = try { player.duration } catch (_: Exception) { 0L }
        vodUrl()?.let { VodRepo.savePosition(ctx, it, pos, if (dur > 0) dur else 0) }
    }
    private val keepPosition = object : Runnable {
        override fun run() { if (!released && isVod) { if (player.isPlaying) remember(); Net.main.postDelayed(this, 20_000) } }
    }

    /** Why each source failed this round, for a clear message when none works. */
    private val reasons = LinkedHashMap<String, String>()
    /** Automatic retries while a playlist's account is still marked "in use" by the provider. */
    private var inUseRetries = 0
    /** Live channel where every source failed with the network up (a garage with bars but no data): tries again (#61). */
    private var deadRetries = 0
    /** A minute of playing without trouble: only then the retry limits start again (a stream that starts and dies
     *  each time must not be retried for ever). */
    private val playingWell = Runnable { if (!released && player.playbackState == Player.STATE_READY) { behindRetries = 0; deadRetries = 0 } }
    /** Times in a row the live stream fell behind its window and was moved back to the live edge. */
    private var behindRetries = 0
    private val retryAll = Runnable { if (!released && channel != null && !parked) { index = 0; reasons.clear(); start() } }

    /**
     * Paused for over a minute, or the app was left: the stream is closed so the provider frees your
     * connection at once (many accounts allow only one). Play starts it again.
     */
    var parked = false; private set
    private val idleStop = Runnable { if (!released && !player.playWhenReady) park(tr("Paused for a while · stream closed to free your connection. Press play to resume…")) }

    /** When the phone changes network (Wi-Fi ↔ mobile data), start the stream again on the new one. */
    private val cm = ctx.getSystemService(ConnectivityManager::class.java)
    private var lastNetwork: Network? = null
    /** The phone lost its network (an underground car park): the streams failing now say nothing about the playlists. */
    private var offline = false
    /** Every source failed while offline: start again by itself when the network is back (issue #61). */
    private var waitingForNet = false
    private val netCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) {
            Net.main.post { if (!released && network == lastNetwork) offline = true }
        }
        override fun onAvailable(network: Network) {
            Net.main.post {
                if (released) return@post
                val before = lastNetwork; lastNetwork = network
                // Back after no network, even on the same one (mobile data often comes back with the same handle).
                val back = offline || waitingForNet
                offline = false
                if (!back && (before == null || before == network)) return@post
                if (channel != null && !parked && (player.playWhenReady || waitingForNet)) {
                    if (waitingForNet) { waitingForNet = false; index = 0; reasons.clear() }
                    Net.main.removeCallbacks(retryAll)
                    onStatus(tr("Network changed · reconnecting…"))
                    remember()
                    player.stop()
                    Net.main.postDelayed({ if (!released && channel != null && !parked) start() }, 1500)
                }
            }
        }
    }

    init {
        player.setVideoTextureView(texture)
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                // Paused or stalled too long on a live stream, the server has dropped what we were at: go back to
                // live on the same link (one connection), rather than count it as a broken source (#61).
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW && !isVod && behindRetries < 3) {
                    behindRetries++
                    player.seekToDefaultPosition(); player.prepare()
                    return
                }
                failover(describe(error))
            }
            override fun onPlaybackStateChanged(state: Int) {
                Net.main.removeCallbacks(stallCheck)
                if (state == Player.STATE_BUFFERING) Net.main.postDelayed(stallCheck, 15_000)
                Net.main.removeCallbacks(playingWell)
                if (state == Player.STATE_READY) { onStatus(""); Net.main.postDelayed(playingWell, 60_000) }
            }
            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width > 0 && size.height > 0) onVideoSize((size.width * size.pixelWidthHeightRatio).toInt(), size.height)
            }
            override fun onCues(cueGroup: CueGroup) = subtitles.setCues(cueGroup.cues)
            override fun onTracksChanged(tracks: Tracks) = onTracks()
        })
        try { cm?.registerDefaultNetworkCallback(netCallback) } catch (_: Exception) {}
    }

    /** Plain words for why a stream failed: the server can't be reached, or it answered but refused. */
    private fun describe(e: PlaybackException): String {
        var c: Throwable? = e
        while (c != null) {
            if (c is HttpDataSource.InvalidResponseCodeException) return tr("the server refused the stream (HTTP %1\$s)", c.responseCode)
            c = c.cause
        }
        return when (e.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> tr("couldn't reach the server from this network")
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> tr("the server refused the stream")
            else -> e.errorCodeName.removePrefix("ERROR_CODE_").lowercase().replace('_', ' ')
        }
    }

    fun play(ch: Channel) {
        if (released) return
        channel = ch
        parked = false; inUseRetries = 0; deadRetries = 0; behindRetries = 0; reasons.clear(); waitingForNet = false
        Net.main.removeCallbacks(retryAll); Net.main.removeCallbacks(idleStop)
        val cfgs = TvSources.all(ctx).associateBy { it.id }
        streams = TvRepo.streamsFor(ctx, ch).flatMap { (id, url) -> TvSources.alternatives(cfgs[id], url).map { id to it } }
        index = 0
        Net.main.removeCallbacks(keepPosition)
        if (ch.key.startsWith("vod:")) {
            resumeMs = vodUrl()?.let { VodRepo.position(ctx, it) } ?: 0L
            Net.main.postDelayed(keepPosition, 20_000)
        } else { resumeMs = 0L; TvRepo.markWatched(ctx, ch.key) }
        start()
    }

    private fun start() {
        // Late retries (network change, "account in use", a stall check) can arrive after the player was
        // closed: touching it then crashed Layby (seen on Live TV up to 3.0.0).
        if (released) return
        subtitles.setCues(emptyList())
        if (index >= streams.size) {
            player.stop()
            allFailed()
            return
        }
        val link = streams[index].second
        TvRepo.playingSource = streams[index].first
        // A link that doesn't say what it is (Rai's "relinkerServlet.htm?cont=…") is a redirect: find the real
        // stream first, off the main thread, then play it.
        if (TvLink.needsResolve(link)) {
            val ch = channel; val at = index
            onStatus(tr("Connecting…"))
            Net.io.execute {
                val r = try { TvLink.resolve(link) } catch (_: Exception) { TvLink.Resolved(link, null) }
                Net.main.post { if (!released && channel === ch && index == at && !parked) startWith(r.url, r.mime) }
            }
            return
        }
        startWith(link, null)
    }

    private fun startWith(link: String, knownMime: String?) {
        if (released) return
        // Headers the playlist asks for (its user agent, referrer…): Mediaset's DASH links want "HbbTV/1.6.1".
        val (url, headers) = TvLink.split(link)
        http.setUserAgent(headers["User-Agent"] ?: TvNet.UA)
        http.setDefaultRequestProperties(headers.filterKeys { it != "User-Agent" })
        val item = MediaItem.Builder().setUri(url).apply {
            // DASH (.mpd) streams too, e.g. Mediaset in many Italian playlists (issue #15): they failed before.
            if (knownMime != null) setMimeType(knownMime)
            else if (url.contains(".m3u8", true)) setMimeType(MimeTypes.APPLICATION_M3U8)
            else if (url.contains(".mpd", true)) setMimeType(MimeTypes.APPLICATION_MPD)
        }.build()
        // A late retry (network change, "account in use") can arrive after the player was closed: skip it
        // instead of crashing Layby (seen on Live TV in 2.1.1).
        if (released) return
        try {
            if (isVod && resumeMs > 0) player.setMediaItem(item, resumeMs) else player.setMediaItem(item)
            player.prepare()
            player.playWhenReady = true
        } catch (e: IllegalStateException) {
            android.util.Log.w("Layby", "TvPlayer.start skipped", e)
        }
    }

    private fun failover(reason: String) {
        Net.main.removeCallbacks(stallCheck)
        if (released) return
        val failed = streams.getOrNull(index)?.first ?: return
        remember()
        reasons[failed] = "$reason (${host(index)})"
        index++
        // All of its servers failed: only when none of this source's other streams is left to try. The list is
        // ordered by quality first, so the next one can be another source while this one's HD is still to come.
        // A film or episode that fails says nothing about the playlist's live channels.
        // Nor does a retry round after everything failed once (a garage with bars but no data).
        if (!isVod && !offline && deadRetries == 0 && streams.drop(index).none { it.first == failed }) TvSources.reportFailure(ctx, failed)
        if (index < streams.size) {
            onStatus(tr("%1\$s: %2\$s · trying %3\$s…", label(index - 1), reason, label(index)))
        }
        start()
    }

    /**
     * Every source failed. Ask each Xtream account whether its connections are all in use (often your own
     * previous stream, still counted for a few minutes after you moved or switched network). If so, wait
     * and try again by itself; otherwise say plainly why each one failed.
     */
    private fun allFailed() {
        val ch = channel ?: return
        // No network at all: nothing is broken, so wait for it instead of giving up.
        if (offline || cm?.activeNetwork == null) {
            waitingForNet = true
            onStatus(tr("No network · Live TV starts again by itself when it's back…"))
            return
        }
        val ids = reasons.keys.toList()
        onStatus(tr("Checking your playlists…"))
        Net.io.execute {
            val busy = ids.mapNotNull { id ->
                val cfg = TvSources.all(ctx).firstOrNull { it.id == id } ?: return@mapNotNull null
                val st = try { TvSources.checkXtream(cfg) } catch (_: Exception) { null } ?: return@mapNotNull null
                if (st.maxConn > 0 && st.activeConn >= st.maxConn) "${TvSources.letter(ctx, id)} (${st.activeConn} of ${st.maxConn})" else null
            }
            Net.main.post {
                if (channel !== ch || parked) return@post
                if (busy.isNotEmpty() && inUseRetries < 12) {
                    inUseRetries++
                    onStatus(tr("Account in use on playlist %1\$s. Usually your previous stream, still counted by the provider; it frees up within a few minutes. Trying again in 20 s…", busy.joinToString(", ")))
                    Net.main.postDelayed(retryAll, 20_000)
                } else {
                    val why = reasons.entries.joinToString(" · ") { "${TvSources.letter(ctx, it.key)}: ${it.value}" }
                    if (!isVod && deadRetries < 10) {
                        // Live: the signal may be back in a moment (out of a garage or a tunnel), so keep trying for a few minutes.
                        deadRetries++
                        onStatus(tr("Not playing · %1\$s · trying again in 30 s…", why.ifEmpty { tr("no source answered") }))
                        Net.main.postDelayed(retryAll, 30_000)
                    } else {
                        onStatus(if (why.isEmpty()) tr("No source is working for this channel right now…") else tr("Not playing · %1\$s…", why))
                    }
                }
            }
        }
    }

    private fun host(i: Int) = streams.getOrNull(i)?.second?.let { android.net.Uri.parse(TvLink.bare(it)).host } ?: "?"
    private fun label(i: Int) = tr("playlist %1\$s (%2\$s)", streams.getOrNull(i)?.first?.let { TvSources.letter(ctx, it) } ?: "?", host(i))

    /** The link that is playing now (for casting or another player app). */
    fun currentUrl(): String? = streams.getOrNull(index)?.second?.let { TvLink.bare(it) }

    /** Quality of the link playing now. */
    fun currentQuality(): String = channel?.variants?.firstOrNull { it.url == streams.getOrNull(index)?.second }?.quality ?: ""

    /** Rough stream speed in Mbit/s, from what the stream says about itself or from the picture size. */
    fun mbps(): Double {
        val v = player.videoFormat
        val bits = (v?.bitrate ?: -1).takeIf { it > 0 } ?: (v?.peakBitrate ?: -1).takeIf { it > 0 }
        if (bits != null) return bits / 1e6 + 0.2
        val h = v?.height ?: 0
        return when { h >= 2000 -> 20.0; h >= 1000 -> 7.0; h >= 700 -> 4.0; h > 0 -> 2.0; else -> 6.0 }
    }

    fun currentSourceLetter(): String = streams.getOrNull(index)?.first?.let { TvSources.letter(ctx, it) } ?: ""

    // ---------- audio & subtitles ----------

    fun options(type: Int): List<TrackOption> {
        val out = ArrayList<TrackOption>()
        val groups = player.currentTracks.groups.filter { it.type == type }
        var n = 0
        for (g in groups) for (i in 0 until g.length) {
            if (!g.isTrackSupported(i)) continue
            val f = g.getTrackFormat(i)
            n++
            val lang = f.language?.takeIf { it.isNotBlank() && it != "und" }?.let { Locale(it).displayLanguage.replaceFirstChar { c -> c.uppercase() } }
            val extra = buildList {
                if (type == C.TRACK_TYPE_AUDIO && f.channelCount > 0) add(if (f.channelCount >= 6) "5.1" else if (f.channelCount == 2) "stereo" else "${f.channelCount} ch")
                if (f.sampleMimeType?.contains("ac3") == true || f.sampleMimeType?.contains("eac3") == true) add("Dolby")
            }
            val name = listOfNotNull(f.label?.takeIf { it.isNotBlank() } ?: lang ?: (if (type == C.TRACK_TYPE_AUDIO) "Audio $n" else "Subtitles $n"))
                .plus(extra).joinToString(" · ")
            out += TrackOption(name, type, g, i, g.isTrackSelected(i))
        }
        if (type == C.TRACK_TYPE_TEXT) {
            val off = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) || out.none { it.selected }
            out.add(0, TrackOption("Off", type, null, 0, off))
        }
        return out
    }

    fun choose(o: TrackOption) {
        val b = player.trackSelectionParameters.buildUpon()
        if (o.group == null) b.setTrackTypeDisabled(o.type, true)
        else b.setTrackTypeDisabled(o.type, false).setOverrideForType(TrackSelectionOverride(o.group.mediaTrackGroup, o.index))
        player.trackSelectionParameters = b.build()
    }

    /** Paused, closed or parked: nothing is playing now. */
    val isPaused: Boolean get() = released || parked || channel == null || !player.playWhenReady

    fun togglePause() {
        if (released) return
        if (parked) { resume(); return }
        if (player.playWhenReady) pause() else { Net.main.removeCallbacks(idleStop); player.playWhenReady = true }
    }

    /** Pause; if it stays paused for a minute, the stream is closed so it doesn't hold your connection. */
    fun pause() {
        if (released) return
        player.playWhenReady = false; waitingForNet = false
        Net.main.removeCallbacks(idleStop); Net.main.postDelayed(idleStop, 60_000)
    }

    /** Close the stream now but remember the channel (the app was left, or another screen opened). */
    fun park(msg: String = tr("Stream closed when you left · press play to resume…")) {
        if (released || channel == null) return
        Net.main.removeCallbacks(stallCheck); Net.main.removeCallbacks(retryAll); Net.main.removeCallbacks(idleStop)
        val wasParked = parked
        remember()
        parked = true; waitingForNet = false
        player.stop(); player.clearMediaItems()
        TvRepo.playingSource = null
        if (!wasParked) onStatus(msg)
    }

    fun resume() {
        if (!parked) return
        parked = false; inUseRetries = 0; deadRetries = 0; behindRetries = 0; reasons.clear(); waitingForNet = false
        index = 0 // start again from the best source, also after "nothing works" was shown
        start()
    }

    fun stop() {
        Net.main.removeCallbacks(stallCheck); Net.main.removeCallbacks(retryAll); Net.main.removeCallbacks(idleStop); Net.main.removeCallbacks(keepPosition)
        if (released) return
        remember()
        player.stop(); player.clearMediaItems()
        TvRepo.playingSource = null; subtitles.setCues(emptyList()); channel = null; parked = false; waitingForNet = false; Net.main.removeCallbacks(playingWell)
    }

    private var released = false

    fun release() {
        if (released) return
        stop()
        released = true
        try { cm?.unregisterNetworkCallback(netCallback) } catch (_: Exception) {}
        player.release()
    }
}
