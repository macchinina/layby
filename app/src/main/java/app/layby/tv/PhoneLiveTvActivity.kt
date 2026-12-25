package app.layby.tv

import app.layby.tr
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Menu
import android.view.MenuItem
import android.view.OrientationEventListener
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.addCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.framework.SessionProvider
import app.layby.PhoneWebActivity

/** Live TV on the phone, no car needed: same screens as in the car, plus Chromecast, other apps and rotation. */
class PhoneLiveTvActivity : AppCompatActivity() {
    private lateinit var tv: TvView
    private var cast: CastContext? = null
    private var pendingCast: Pair<Channel, String>? = null
    private lateinit var routeButton: MediaRouteButton
    private var orientationWatch: OrientationEventListener? = null

    private val castListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(s: CastSession, id: String) { pendingCast?.let { loadOnCast(s, it.first, it.second) }; pendingCast = null; invalidateOptionsMenu() }
        override fun onSessionResumed(s: CastSession, wasSuspended: Boolean) { pendingCast?.let { loadOnCast(s, it.first, it.second) }; pendingCast = null; invalidateOptionsMenu() }
        override fun onSessionEnded(s: CastSession, error: Int) = invalidateOptionsMenu()
        override fun onSessionStarting(s: CastSession) {}
        override fun onSessionStartFailed(s: CastSession, error: Int) { toast(tr("Couldn't connect to the TV")) }
        override fun onSessionEnding(s: CastSession) {}
        override fun onSessionResuming(s: CastSession, id: String) {}
        override fun onSessionResumeFailed(s: CastSession, error: Int) {}
        override fun onSessionSuspended(s: CastSession, reason: Int) {}
    }

    /** The ← in the top bar and Back at the top of Live TV: Layby's main screen. */
    override fun onSupportNavigateUp(): Boolean { goHome(); return true }

    private fun goHome() {
        if (!isTaskRoot) { finish(); return } // opened from the main screen: just go back to it
        startActivity(Intent(this, app.layby.MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app.layby.CrashLog.install(this)
        title = tr("Live TV")
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        cast = try { CastContext.getSharedInstance(this) } catch (e: Exception) { null }

        tv = TvView(this) { url, desktop ->
            startActivity(Intent(this, PhoneWebActivity::class.java)
                .putExtra("url", url).putExtra("desktop", desktop).putExtra("name", "Web"))
        }
        tv.onAddSources = { startActivity(Intent(this, PhoneTvActivity::class.java)) }
        tv.onPremium = { startActivity(Intent(this, app.layby.PremiumActivity::class.java)) }
        tv.onPlayerMode = { m -> applyMode(m) }
        tv.onFullScreen = { on -> rotate(on) }
        tv.onExternal = { ch, url -> openExternal(ch, url) }
        if (cast != null) tv.onCast = { ch, url -> castChannel(ch, url) }
        tv.onOpenRecording = { r -> openRecording(r) }
        tv.onNeedExactAlarms = { askExactAlarms() }
        setContentView(tv)

        // Hidden Cast button: we open its device picker from our own player button.
        routeButton = MediaRouteButton(this)
        if (cast != null) try { CastButtonFactory.setUpMediaRouteButton(applicationContext, routeButton) } catch (e: Exception) {}
        addContentView(routeButton, ViewGroup.LayoutParams(1, 1))
        routeButton.alpha = 0f

        // Back: inside Live TV first; at its top, to Layby's main screen rather than closing the app.
        onBackPressedDispatcher.addCallback(this) { if (!tv.back()) goHome() }
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        TvHealthWorker.schedule(this)
        tv.post { app.layby.CrashLog.showIfAny(this) }
        if (intent?.getStringExtra("page") == "recordings") tv.post { tv.openPage("recordings") }
        if (intent?.getStringExtra("page") == "vod") tv.post { tv.openVod() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getStringExtra("page") == "recordings") tv.openPage("recordings")
        if (intent.getStringExtra("page") == "vod") tv.openVod()
    }

    /** Left the Live TV screen (home button, another app, screen off): close the stream, don't keep it running. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) tv.leave()
    }

    // The rotation watch (back to portrait after full screen) keeps the motion sensor on: off with the screen.
    override fun onDestroy() { orientationWatch?.disable(); orientationWatch = null; super.onDestroy() }

    override fun onResume() { super.onResume(); cast?.sessionManager?.addSessionManagerListener(castListener, CastSession::class.java) }
    override fun onPause() {
        super.onPause()
        cast?.sessionManager?.removeSessionManagerListener(castListener, CastSession::class.java)
        if (!isChangingConfigurations) tv.pause()
    }

    // ---------- screen modes ----------

    /** 0 browsing: normal. 1 picture on top: no title bar. 2 full screen: nothing but the picture. */
    private fun applyMode(m: Int) {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        if (m == 0) supportActionBar?.show() else supportActionBar?.hide()
        if (m == 2) {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
        } else c.show(WindowInsetsCompat.Type.systemBars())
        WindowCompat.setDecorFitsSystemWindows(window, m != 2)
    }

    /**
     * Full-screen button turns the picture sideways; once the phone is really held that way (or upright again),
     * rotation goes back to following the phone.
     */
    private fun rotate(full: Boolean) {
        requestedOrientation = if (full) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        orientationWatch?.disable()
        orientationWatch = object : OrientationEventListener(this) {
            override fun onOrientationChanged(deg: Int) {
                if (deg < 0) return
                val upright = deg < 20 || deg > 340
                val sideways = deg in 70..110 || deg in 250..290
                if ((full && sideways) || (!full && upright)) {
                    if (!full) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    disable()
                }
            }
        }.also { if (it.canDetectOrientation()) it.enable() else if (!full) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    // ---------- Chromecast ----------

    private fun castChannel(ch: Channel, url: String) {
        // Chromecast prefers the HLS (.m3u8) version of Xtream links.
        val u = if (url.contains("/live/")) url.replace(Regex("\\.ts$", RegexOption.IGNORE_CASE), ".m3u8") else url
        val s = cast?.sessionManager?.currentCastSession
        if (s != null && s.isConnected) loadOnCast(s, ch, u)
        else { pendingCast = ch to u; if (!routeButton.showDialog()) toast(tr("No Chromecast found on this Wi-Fi")) }
    }

    private fun loadOnCast(s: CastSession, ch: Channel, url: String) {
        val client = s.remoteMediaClient ?: return
        val meta = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
            putString(MediaMetadata.KEY_TITLE, ch.name)
            Epg.now(ch)?.let { putString(MediaMetadata.KEY_SUBTITLE, it.title) }
        }
        val info = MediaInfo.Builder(url)
            .setStreamType(MediaInfo.STREAM_TYPE_LIVE)
            .setContentType(if (url.contains(".m3u8", true)) "application/x-mpegURL" else "video/mp2t")
            .setMetadata(meta)
            .build()
        client.load(MediaLoadRequestData.Builder().setMediaInfo(info).setAutoplay(true).build()).setResultCallback { r ->
            if (r.status.isSuccess) toast(tr("Playing %1\$s on %2\$s", ch.name, s.castDevice?.friendlyName ?: tr("the TV")))
            else toast(tr("The Chromecast couldn't play this channel. Try ⧉ (another app) instead."))
        }
    }

    // ---------- other apps ----------

    private fun openExternal(ch: Channel, url: String) {
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url), "video/*").putExtra("title", ch.name)
        try { startActivity(Intent.createChooser(i, "Play ${ch.name} with")) }
        catch (e: ActivityNotFoundException) { toast(tr("No video player app found. VLC works well.")) }
    }

    private fun openRecording(r: Recording) {
        // Android 8–9 recordings are plain files: Android closes Layby if a file:// address is handed to another
        // app, so it goes through Layby's file provider instead.
        val raw = Uri.parse(r.uri)
        val uri = if (raw.scheme == "file") raw.path?.let { app.layby.AaInstall.fileUri(this, java.io.File(it)) } ?: run { toast(tr("Not found")); return } else raw
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { startActivity(Intent.createChooser(i, tr("Play recording with"))) }
        catch (e: ActivityNotFoundException) { toast(tr("No video player app found. VLC works well.")) }
        catch (e: SecurityException) {
            // Layby can't pass on access to this file any more (e.g. recorded before Layby was reinstalled, or the
            // file was removed): open it without passing access, players with media access can still read it.
            try { startActivity(Intent.createChooser(i.setFlags(0), tr("Play recording with"))) }
            catch (e2: Exception) { toast(tr("Not found")) }
        }
    }

    /** Planned recordings start on time only with the "Alarms & reminders" permission. */
    private fun askExactAlarms() {
        if (Build.VERSION.SDK_INT < 31) return
        AlertDialog.Builder(this)
            .setTitle(tr("Start recordings on time"))
            .setMessage(tr("To start planned recordings exactly on time, even with the screen off, allow \"Alarms & reminders\" for Layby on the next screen."))
            .setPositiveButton(tr("Open settings")) { _, _ ->
                try { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))) } catch (e: Exception) {}
            }
            .setNegativeButton(tr("Not now"), null)
            .show()
    }

    // ---------- menu ----------

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        val search = SearchView(this).apply {
            queryHint = tr("Channel or programme")
            setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(q: String): Boolean { tv.search(q.trim()); clearFocus(); return true }
                override fun onQueryTextChange(q: String) = false
            })
        }
        menu.add("Search").setIcon(android.R.drawable.ic_menu_search).setActionView(search)
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS or MenuItem.SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW)
        menu.add("Recordings").setOnMenuItemClickListener { tv.openPage("recordings"); true }
        if (cast?.sessionManager?.currentCastSession?.isConnected == true) menu.add(tr("Stop casting")).setOnMenuItemClickListener {
            cast?.sessionManager?.endCurrentSession(true); true
        }
        menu.add(tr("IPTV playlists")).setOnMenuItemClickListener {
            startActivity(Intent(this, PhoneTvActivity::class.java)); true
        }
        return true
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
}

/** Chromecast setup: Google's standard receiver, which plays HLS links. */
class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(c: Context): CastOptions =
        CastOptions.Builder().setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID).build()
    override fun getAdditionalSessionProviders(c: Context): List<SessionProvider>? = null
}
