package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import java.net.URLEncoder
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Everything drawn on the car screen: home (match card, continue watching, apps), the browser, and the driving cover. */
@SuppressLint("ViewConstructor")
class CarUi(ctx: Context, private val withToolbar: Boolean = false) : FrameLayout(ctx) {

    /** The page on the car screen. Replaced by a fresh one if Android ends the web engine (see [webGone]). */
    var web: WebView = WebView(ctx)
        private set
    private val tv = app.layby.tv.TvView(ctx) { url, desk -> open(url, desk) }.apply { visibility = GONE }
    private val home = ScrollView(ctx)
    /** Calm moving background behind the home screen (switch on the phone: Car screen → Moving background). */
    private val ambient = AmbientView(ctx) { home.visibility == VISIBLE && cover.visibility != VISIBLE && AmbientView.isOn(context) }
    private val homeContent = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    // Declared before the init block that registers it (Kotlin sets properties in order).
    private val watchListener: () -> Unit = { if (home.visibility == VISIBLE) rebuildHome() }
    private val fullscreen = FrameLayout(ctx).apply { setBackgroundColor(Color.BLACK); visibility = GONE }
    private val nowPlaying = TextView(ctx)
    /** The music apps row on the driving screen (filled in when driving starts). */
    /** 5.0: the calm clock screen, the third screen while driving (music bar, cockpit, clock). */
    private val clockDrive = ClockDriveView(ctx, now = { nowLine(it) }, playPause = { homePlayPause() }, skip = { homeSkip(it) }).apply { visibility = GONE }
    private val modeSwitches = ArrayList<LinearLayout>()
    private var coverTopNote: View? = null
    /** The Home · Music · Cockpit · Clock buttons on the driving screen (the lit one is what's on screen). */
    private var coverSwitch: View? = null
    private var coverTopClock: View? = null
    private var musicRowBox: View? = null
    private val musicRow = LinearLayout(ctx).apply { gravity = Gravity.CENTER }
    /** The music player on the driving screen (created before the screen that holds it). */
    private val driveMusic = DriveMusicView(ctx, this)
    /** The driving screen's "Drive view" button (set while the cover below is built, so declared first). */
    /** The same three buttons over the cockpit's drive view, to go back to the music bar or the clock. */
    private val shipSwitch: LinearLayout by lazy { modeSwitch().apply { visibility = GONE } }
    /** And on the home's header, next to the clock. */
    private val homeSwitch: LinearLayout by lazy { modeSwitch() }
    private val cover = buildDrivingCover()
    private val banner = TextView(ctx)
    /** 6.0: the next turn of Maps/Waze on the driving screens (see TurnBanner). */
    private val turnBanner = TurnBanner(ctx)
    private val turnTick = object : Runnable {
        override fun run() {
            val want = isDriving && !clockOpen && Prefs.sp(context).getBoolean("turn_banner", true)
            turnBanner.show(if (want) NavInfo.current else null)
            postDelayed(this, 1500)
        }
    }
    /**
     * Thin bar above web pages. Android Auto always draws its own round button at the top right (the
     * template requires one); the bar keeps it from covering the page's own buttons, like YouTube's search.
     */
    private val webBar = LinearLayout(ctx)
    private val webBarTitle = TextView(ctx)
    private val signInOnPhone = TextView(ctx)
    /** Every 3 s while a service's page is in front: does it show a password box? Then offer to sign in on the phone. */
    private val signInWatch = object : Runnable {
        override fun run() {
            val pageInFront = focusPanel() == null && web.url != null && !isDriving && !withToolbar
            if (!pageInFront) signInOnPhone.visibility = GONE
            else web.evaluateJavascript(Js.HAS_PASSWORD_BOX) { r -> signInOnPhone.visibility = if (r == "true") VISIBLE else GONE }
            postDelayed(this, 3000)
        }
    }
    private val saver = ScreensaverView(ctx) { showHome() }.apply { visibility = GONE }
    private val pause = PauseView(ctx).apply { visibility = GONE }
    private val mirror = FrameLayout(ctx).apply { setBackgroundColor(Color.BLACK); visibility = GONE }
    private val mirrorHint = TextView(ctx)
    private val lyrics = LyricsView(ctx).apply { visibility = GONE; onOpenSpotifyApp = { if (Tiles.on(context, "x:phone")) showMirror(NowPlaying.SPOTIFY) }; onOpenPlayer = { openMusic() } }
    private val books = BooksView(ctx).apply { visibility = GONE }
    private val radio = RadioView(ctx).apply { visibility = GONE }
    private val videos = VideosView(ctx).apply { visibility = GONE }
    private val media = MediaView(ctx).apply { visibility = GONE }
    private val ship = SpaceshipView(ctx).apply { visibility = GONE }
    private val games = GamesView(ctx).apply { visibility = GONE }
    /** 5.0 MultiView: Layby's own panel beside the main area (what's playing, clock and break, charging). */
    /** What is playing, as one line (title, artist or show, playing) for the side panel and the clock screen. */
    private fun nowLine(cb: (String, String, Boolean) -> Unit) = soundSource { own, ext ->
        when {
            own != null -> cb(own.title, own.subtitle, own.playing)
            ext != null -> cb(ext.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                ext.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
                ext.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING)
            else -> cb("", "", false)
        }
    }
    private val dock = SideDock(ctx,
        now = { cb -> soundSource { own, ext ->
            when {
                own != null -> cb(DockNow(own.title, own.subtitle, own.playing))
                ext != null -> cb(DockNow(ext.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                    ext.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
                    ext.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING, ext))
                else -> cb(DockNow("", "", false))
            }
        } },
        playPause = { homePlayPause() }, skip = { homeSkip(it) },
        onRatio = { val sp = Prefs.sp(context); sp.edit().putInt("split_ratio", app.layby.core.Split.nextRatio(sp.getInt("split_ratio", 70))).apply(); applySplit() },
        onClose = { setSplit(false) }).apply { visibility = GONE }
    private var splitBtn: View? = null
    private val expanded = HashSet<String>()
    private lateinit var sidebar: View

    private var fsCallback: WebChromeClient.CustomViewCallback? = null
    private var desktop = false
    private var lastWidth = 0
    /** Too narrow to put the four mode buttons next to Layby's name and the clock in the home's header. */
    private val narrowHome: Boolean get() = width > 0 && (width - paddingLeft - paddingRight) / resources.displayMetrics.density - SIDEBAR_DP < 760

    init {
        radio.onPlayVideo = { id, url, title, podcast, start -> playPodcastVideo(id, url, title, podcast, start) }
        videos.onUrlBack = { from -> showRadio(if (from == tr("Radio")) null else "podcasts") }
        radio.onOpenLink = { url -> if (!isDriving) open(url, false) }
        viewTreeObserver.addOnGlobalLayoutListener { try { guardDriving() } catch (_: Exception) {} }
        setBackgroundColor(BG)
        clipToPadding = false // a full-screen video may reach under thin bands of Android Auto's buttons (refreshVideoArea)
        // 5.0: when something outside this screen takes the sound (the radio from Android Auto's media list), the car
        // screen's own players pause, as they do when the radio starts here.
        app.layby.core.Playback.register("car") { post { web.evaluateJavascript(Js.PAUSE_ALL, null); books.pause(); videos.pause(); media.pause() } }
        setupWeb(web)
        home.setBackgroundColor(BG)
        home.addView(homeContent, FrameLayout.LayoutParams(MATCH, WRAP))

        banner.apply {
            text = tr("Speed not available — watch only when parked")
            setTextColor(Color.WHITE); textSize = 12f
            setBackgroundColor(0xCC8A6D00.toInt()); setPadding(dp(10), dp(4), dp(10), dp(4))
            visibility = GONE
        }

        // Content sits to the right of the sidebar, which is always visible.
        fun content() = FrameLayout.LayoutParams(MATCH, MATCH).apply { leftMargin = dp(SIDEBAR_DP) }
        addView(web, content().apply { topMargin = dp(WEB_BAR_DP) })
        webBar.apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(BG)
            setPadding(dp(16), 0, dp(16), 0)
            addView(webBarTitle.apply { setTextColor(0xFFB8B8C8.toInt()); textSize = 15f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END },
                LinearLayout.LayoutParams(0, WRAP, 1f))
            // On a sign-in form: do it on the phone instead, where the password manager can fill it in.
            addView(signInOnPhone.apply {
                text = tr("Sign in on your phone"); textSize = 15f; setTextColor(Color.WHITE); visibility = GONE
                background = rounded(0xFF3D7BFF.toInt(), dp(16).toFloat())
                setPadding(dp(16), dp(6), dp(16), dp(6))
                setOnClickListener { openSignInOnPhone() }
            }, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(10) })
            // Space on the right is left empty on purpose: that's where Android Auto's button sits.
            addView(View(ctx), LinearLayout.LayoutParams(dp(90), 1))
        }
        addView(webBar, FrameLayout.LayoutParams(MATCH, dp(WEB_BAR_DP)).apply { leftMargin = dp(SIDEBAR_DP) })
        // The moving background sits between the web page and the see-through home screen, and is shown only
        // together with home: it used to stay up after leaving home and covered every web page.
        addView(ambient, content())
        addView(home, content())
        addView(tv, content())
        addView(fullscreen, content())
        buildMirror()
        addView(mirror, content())
        addView(saver, content()) // tap anywhere to leave
        addView(pause, content())
        addView(lyrics, content())
        addView(books, content())
        addView(radio, content())
        addView(videos, content())
        addView(media, content())
        addView(ship, content())
        addView(games, content())
        addView(dock, FrameLayout.LayoutParams(0, MATCH, Gravity.END))
        addView(shipSwitch, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.END).apply { topMargin = dp(10); marginEnd = dp(MODE_SWITCH_END_DP) })
        dock.onTitle = {
            val sp = Prefs.sp(context); val ch = Pause.kind(context).charging
            val next = app.layby.core.Split.nextPanel(app.layby.core.Split.valid(sp.getString("split_panel", null), ch), ch)
            sp.edit().putString("split_panel", next).apply(); dock.setPanel(next)
        }
        sidebar = buildSidebar()
        addView(sidebar, FrameLayout.LayoutParams(dp(SIDEBAR_DP), MATCH, Gravity.START))
        // A playing channel fills the whole car screen: the sidebar steps aside (issue #11).
        tv.onPlayerMode = { m -> tvFull(m == 2 && tv.visibility == VISIBLE) }
        addView(banner, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(8), dp(8)) })
        addView(cover, FrameLayout.LayoutParams(MATCH, MATCH))
        // Above the driving cover too: a turn is useful exactly while the picture is hidden.
        addView(turnBanner, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(12) })

        WatchStore.onChange = watchListener
    }

    private fun setupWeb(w: WebView) {
        WebSetup.configure(w, context.applicationContext)
        w.addJavascriptInterface(CarKeys, "LaybyCarKeys") // tapping a text box opens the car keyboard
        w.webViewClient = CarHubWebClient(::webGone)
        w.webChromeClient = CarHubChromeClient(::showFullscreen, ::hideFullscreen)
        w.setBackgroundColor(Color.BLACK)
    }

    /**
     * Android ended the web engine (usually low memory on the phone). Before, Layby closed with it. Now a fresh
     * page takes the old one's place and opens the same address again, with a short note on the car screen.
     */
    private fun webGone(url: String?) {
        exitFullscreen()
        val n = WebView(context)
        setupWeb(n)
        WebSetup.setDesktop(n, desktop)
        n.visibility = if (home.visibility == VISIBLE) GONE else VISIBLE
        web = n
        addView(n, 0, FrameLayout.LayoutParams(MATCH, MATCH).apply { leftMargin = dp(SIDEBAR_DP); topMargin = dp(WEB_BAR_DP) })
        if (url != null && url != "about:blank") {
            WebSetup.load(n, url)
            if (home.visibility != VISIBLE) android.widget.Toast.makeText(context, tr("The page was reloaded: the phone ran low on memory."), android.widget.Toast.LENGTH_LONG).show()
        }
    }

    /** The cockpit (Spaceship mode or the drive view) is what's on the car screen. */
    val cockpitOnScreen: Boolean get() = ship.visibility == VISIBLE
    /** The cockpit's trip in km, for the team radio. */
    val cockpitTripKm: Double get() = ship.tripKm

    // ---------- night mode (see Night) ----------

    private var night: Boolean? = null

    /**
     * After dark: Layby's own screens (home, sidebar, driving screen, books, lyrics) get darker, softer colours,
     * so they don't glare. Videos, Live TV and websites keep their picture; the cockpit has its own night colours.
     */
    fun setNight(on: Boolean) {
        if (night == on) return
        night = on
        // How much dimmer: Help & settings › Brightness at night (5.2). "Not dimmed" keeps only the night colours.
        val k = Night.scaleFor(Night.brightness(context))
        val paint = if (on && k < 1f) android.graphics.Paint().apply {
            colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply {
                setSaturation(0.8f + 0.2f * (k - 0.55f) / 0.45f)
                postConcat(android.graphics.ColorMatrix().apply { setScale(k, k * 0.97f, k * 0.91f, 1f) }) // dimmer, a touch warmer
            })
        } else null
        listOf(home, sidebar, webBar, cover, books, radio, lyrics, ambient).forEach { v ->
            v.setLayerType(if (on) LAYER_TYPE_HARDWARE else LAYER_TYPE_NONE, paint)
        }
        ship.setNight(on)
        if (home.visibility == VISIBLE) rebuildHome() // the home screen's day or night look
    }

    /** The car session is over for good: free every page and player it used (a new session builds new ones). */
    fun destroy() {
        exitFullscreen()
        WebViews.dispose(web)
        removeCallbacks(signInWatch); removeCallbacks(homeNowTick)
        app.layby.core.Playback.unregister("car")
        books.destroy(); radio.destroy(); games.destroy(); lyrics.destroy(); ship.destroy(); pause.stop(); dock.stop(); clockDrive.setActive(false)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w != lastWidth) { lastWidth = w; post { rebuildHome() } }
        post { applySplit() }
    }

    // ---------- knob navigation (see CarFocus) ----------

    val sidebarView: View get() = sidebar
    /** Layby's home screen (the emulator's screen-size test checks its tiles). */
    val homeView: View get() = home
    /** The sidebar is hidden under the "driving" cover. */
    val sidebarUsable: Boolean get() = cover.visibility != VISIBLE && sidebar.visibility == VISIBLE
    /** The panel on top of everything, or null when the web page is what's showing. */
    fun focusPanel(): View? {
        if (cover.visibility == VISIBLE) return cover
        return listOf(games, ship, media, videos, books, radio, lyrics, saver, pause, mirror, fullscreen, tv, home).firstOrNull { it.visibility == VISIBLE }
    }
    /** The page is open as the computer version of the site. */
    val webDesktop: Boolean get() = desktop
    /** True when the web page is what's on screen (the highlight then moves inside the page). */
    val webFront: Boolean get() = focusPanel() == null && web.visibility == VISIBLE && web.url != null

    // ---------- navigation ----------

    /** 6.0: a Free TV channel opens like a streaming service, but never counts toward the 3 free ones. */
    private var openingFreeTv = false
    fun openFreeTv(ch: FreeTv.Channel) {
        openingFreeTv = true
        try { open(ch.url, true) } finally { openingFreeTv = false }
    }

    fun open(url: String, desktopMode: Boolean) {
        if (!openingFreeTv && sectionOff("x:streaming") && Sites.forUrl(context, url) != null) { showHome(); return } // Streaming turned off in Sections
        // 6.0: without Premium, from 1 Jan 2027 the first 3 streaming services stay free; the others ask for Premium.
        if (!openingFreeTv) Sites.forUrl(context, url)?.let { site ->
            if (!Premium.siteAllowed(context, site)) {
                showGames(force = true)
                games.showLocked(tr("Up to 3 streaming services are free: %1\$s. Premium opens all of them. To change which 3, open Layby on your phone › Car screen tiles › Your 3 free streaming services.",
                    Premium.freeSites(context).joinToString(", ") { it.name }), site.name)
                Premium.askOnPhone(context)
                return
            }
        }
        lastOwn = null // something new takes over the players
        Stats.track(context, "service_open", mapOf("service" to Stats.serviceName(url)))
        exitFullscreen()
        hideSaver(); hidePause()
        hideMirror()
        hideLyrics()
        hideBooks(pause = true)
        hideRadio(pause = true)
        hideVideos()
        hideMedia()
        hideShip()
        hideGames()
        hideTv()
        desktop = Sites.desktopFor(url, desktopMode)
        webBarTitle.text = Sites.forUrl(context, url)?.name ?: Site.baseHost(url)
        WebSetup.setDesktop(web, desktop)
        WebSetup.load(web, url)
        showWeb()
    }

    fun open(site: Site) = open(site.url, site.desktop)

    /** Live TV section. Pauses any web video so the two don't play at once. */
    fun showTv() {
        if (sectionOff("b:tv")) { showHome(); return } // turned off in Sections
        lastOwn = null // something new takes over the players
        if (isDriving) { showHome(); return } // Live TV is for when you're parked: the driving screen instead
        Stats.track(context, "feature_open", mapOf("feature" to "live_tv"))
        exitFullscreen()
        hideSaver(); hidePause()
        hideMirror()
        hideLyrics()
        hideBooks(pause = true)
        hideRadio(pause = true)
        hideVideos()
        hideMedia()
        hideShip()
        hideGames()
        web.evaluateJavascript(Js.PAUSE_ALL, null)
        home.visibility = GONE
        ambient.visibility = GONE
        tv.visibility = VISIBLE
        tv.render()
        tvFull(tv.isPlayerFull)
    }

    /** A film or series from the IPTV playlists, picked in the phone's Find a film or series (parked only). */
    fun openVodFromPhone(key: String): String? {
        if (isDriving) return tr("When parked")
        if (sectionOff("b:tv") || sectionOff("b:vod")) return tr("Turned off in Sections")
        showTv()
        if (tv.visibility != VISIBLE) return tr("Turned off in Sections")
        return if (tv.openVodItem(key)) null else tr("Not in the playlist any more")
    }

    /** 5.1: Films & series from the IPTV playlists, on their own page of Live TV. */
    fun showVod() {
        showTv()
        if (tv.visibility == VISIBLE) tv.openVod()
    }

    /**
     * Something picked on the phone's launchpad. Checked here, when it runs (not when it was tapped): while driving
     * only the cockpit and the driving screen open. Returns null when done, or a short reason to show on the phone.
     */
    fun openFromPhone(key: String): String? {
        if (isDriving && key != "b:spaceship" && key != "home") return tr("When parked")
        val c = context
        if (key != "home" && !Tiles.on(c, key)) return tr("Turned off in Sections")
        when {
            key == "home" -> showHome()
            key == "b:tv" -> showTv()
            key == "b:vod" -> showVod()
            key.startsWith("s:") -> open(Sites.load(c).firstOrNull { it.url == key.removePrefix("s:") } ?: return tr("Not found"))
            key == "b:media" -> showMedia()
            key == "b:games" -> showGames()
            key == "b:retro" -> showRetro()
            key == "b:spaceship" -> showShip()
            key == "b:saver" -> showSaver()
            key == "b:pause" -> showPause()
            key == "b:spotify" -> showLyrics()
            key == "b:books" -> showBooks()
            key == "b:radio" -> showRadio()
            key == "b:podcasts" -> { showRadio(tab = "podcasts") }
            key == "b:music" -> { showRadio(tab = "music") }
            key == "b:videos" -> showVideos()
            key == "b:remoteplay" -> showMirror()
            key.startsWith("a:") -> showMirror(key.removePrefix("a:"))
            else -> return tr("Not found")
        }
        return null
    }

    /** A "Continue watching" item picked on the phone (parked only). */
    /** 6.1: a podcast episode's YouTube video (or search), picked on the phone: opens on the car when parked. */
    fun openPodcastVideoFromPhone(url: String): String? {
        if (isDriving) return tr("When parked")
        open(url, false); return null
    }

    fun openUrlFromPhone(url: String, desktop: Boolean): String? {
        if (isDriving) return tr("When parked")
        if (!Tiles.on(context, "x:streaming") || !Tiles.on(context, "x:continue")) return tr("Turned off in Sections")
        open(url, desktop); return null
    }

    /** The phone's "Next cockpit look": opens the cockpit if needed, then moves to the next look. */
    fun cockpitNextLook() {
        if (ship.visibility != VISIBLE) showShip()
        ship.nextLook()
    }

    fun showHome() {
        webFill(false)
        closeMusic()
        exitFullscreen()
        hideMirror()
        hideSaver(); hidePause()
        hideLyrics()
        hideBooks(pause = false) // the reading carries on, like a radio
        hideRadio(pause = false)
        hideVideos()
        hideMedia()
        hideShip()
        hideGames()
        hideTv(keepSound = true) // no Live TV running unseen behind the home screen, except as sound while driving
        rebuildHome()
        home.visibility = VISIBLE // the page keeps playing underneath
        syncAmbient()
        updateHomeNow()
        if (isDriving) setCover(coverWanted()) // e.g. back from the cockpit in Home mode: the home, not the music bar
    }

    /** The moving background shows only together with the home screen (it would cover web pages otherwise). */
    private fun syncAmbient() {
        ambient.visibility = if (home.visibility == VISIBLE && AmbientView.isOn(context)) VISIBLE else GONE
    }

    /**
     * Leaves a page's full-screen video and tells the page, so the video is back in its place when you return.
     * (Only hiding it left the page "stuck" in full screen: coming back showed a black video.)
     */
    private fun exitFullscreen() {
        val cb = fsCallback
        hideFullscreen()
        try { cb?.onCustomViewHidden() } catch (_: Exception) {}
    }

    /**
     * Opens this page on the phone (Layby's sign-in browser, which shares its sign-ins with the car), so the phone's
     * password manager can fill it in. When it closes, the car's page reloads already signed in.
     */
    fun openSignInOnPhone() {
        if (isDriving || withToolbar) return // parked only; and never a browser on the car's own screen
        val url = web.url ?: return
        val i = android.content.Intent(context, PhoneWebActivity::class.java)
            .putExtra("url", url).putExtra("name", webBarTitle.text?.toString()).putExtra("desktop", desktop).putExtra("fromCar", true)
            
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        val opts = android.app.ActivityOptions.makeBasic().setLaunchDisplayId(android.view.Display.DEFAULT_DISPLAY).toBundle()
        // Android may not let an app open a page on the phone from the car screen (or the phone is locked): say where to find it.
        try { context.applicationContext.startActivity(i, opts) } catch (_: Exception) {}
        android.widget.Toast.makeText(context, tr("Look at your phone and unlock it. Nothing there? Open Layby on the phone and tap Sign in next to this service."), android.widget.Toast.LENGTH_LONG).show()
    }

    /** Back from signing in on the phone: the page picks up the new sign-in. */
    fun reloadAfterPhoneSignIn() { if (web.url != null) web.reload() }

    private fun showWeb() {
        home.visibility = GONE
        ambient.visibility = GONE
        web.visibility = VISIBLE
        guardDriving()
    }

    fun back() {
        if (webFull) { webFill(false); return }
        if (closeMusic()) return
        if (books.visibility == VISIBLE) { if (!books.back()) showHome(); return }
        if (radio.visibility == VISIBLE) { if (!radio.back()) showHome(); return }
        if (videos.visibility == VISIBLE) { if (!videos.back()) showHome(); return }
        if (media.visibility == VISIBLE) { if (!media.back()) showHome(); return }
        if (ship.visibility == VISIBLE) { showHome(); return }
        if (games.visibility == VISIBLE) { if (!games.back()) showHome(); return }
        if (lyrics.visibility == VISIBLE) { if (!lyrics.back()) showHome(); return }
        if (mirror.visibility == VISIBLE || saver.visibility == VISIBLE || pause.visibility == VISIBLE || lyrics.visibility == VISIBLE) { showHome(); return }
        if (tv.visibility == VISIBLE) { if (!tv.back()) showHome(); return }
        when {
            fullscreen.visibility == VISIBLE -> { fsCallback?.onCustomViewHidden(); hideFullscreen() }
            home.visibility == VISIBLE -> if (isDriving) Unit // driving in Home mode: the page behind stays hidden until parked
                else if (web.url != null && !streamingPageOff()) showWeb() else nothingBack()
            web.canGoBack() -> web.goBack()
            else -> showHome()
        }
    }

    /**
     * Back on Layby's home with nothing behind it: say so, instead of a button that seems not to work (testers kept
     * pressing it and thought the car screen had stopped answering, after closing a TV channel).
     */
    private var nothingBackAt = 0L
    private fun nothingBack() {
        CarLog.add(context, "back on home: nothing behind")
        val now = android.os.SystemClock.uptimeMillis()
        if (now - nothingBackAt < 4000) return
        nothingBackAt = now
        android.widget.Toast.makeText(context, tr("You're on Layby's home: there's nothing to go back to."), android.widget.Toast.LENGTH_SHORT).show()
    }

    /** Back from the car's controls. Returns false when there's nothing to go back to (so the app can close). */
    fun handleBack(): Boolean {
        if (mirror.visibility == VISIBLE || saver.visibility == VISIBLE || pause.visibility == VISIBLE || lyrics.visibility == VISIBLE || books.visibility == VISIBLE || radio.visibility == VISIBLE || videos.visibility == VISIBLE || media.visibility == VISIBLE || ship.visibility == VISIBLE || games.visibility == VISIBLE || tv.visibility == VISIBLE) { back(); return true }
        if (fullscreen.visibility != VISIBLE && home.visibility == VISIBLE && web.url == null) return false
        if (fullscreen.visibility != VISIBLE && home.visibility == VISIBLE) return false
        back()
        return true
    }

    /** The second side button: Live TV, the music player, a streaming service or the last one watched (Settings). */
    private var sideTwo: ImageView? = null
    fun refreshSideButton() { sideTwo?.setImageResource(SideButton.icon(context)) }

    /** Icon sidebar on the left, like Android Auto's own: Home, Back, Keyboard, Fill screen, Reload. */
    private fun buildSidebar(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER // the buttons sit in the middle of the screen's height, not at the top
        setBackgroundColor(0xFF0A0A10.toInt())
        setPadding(0, dp(10), 0, dp(10))
        // On a short screen the buttons shrink to fit instead of being cut off at the top and bottom.
        addOnLayoutChangeListener { v, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top == oldBottom - oldTop) return@addOnLayoutChangeListener
            val g = v as LinearLayout; val n = g.childCount.coerceAtLeast(1)
            val room = (bottom - top - dp(20)) / n
            val size = minOf(dp(56), room - dp(8)).coerceAtLeast(dp(36)); val gap = ((room - size) / 2).coerceIn(dp(2), dp(8))
            v.post { for (i in 0 until g.childCount) (g.getChildAt(i).layoutParams as LinearLayout.LayoutParams).let { lp ->
                if (lp.height != size || lp.topMargin != gap) { lp.width = size; lp.height = size; lp.topMargin = gap; lp.bottomMargin = gap; g.getChildAt(i).layoutParams = lp }
            } }
        }
        fun icon(res: Int, onClick: () -> Unit) = ImageView(context).apply {
            setImageResource(res)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(0xFF1C1C26.toInt(), dp(16).toFloat())
            setOnClickListener { onClick() }
        }
        fun add(v: View) = addView(v, LinearLayout.LayoutParams(dp(56), dp(56)).apply { topMargin = dp(8); bottomMargin = dp(8) })
        add(icon(R.drawable.ic_home) { showHome() })
        sideTwo = icon(SideButton.icon(context)) { SideButton.press(this@CarUi) }
        add(sideTwo!!)
        add(icon(R.drawable.ic_back) { back() })
        add(icon(R.drawable.ic_keyboard) { CarController.openKeyboard?.invoke() })
        add(icon(R.drawable.ic_fill) { toggleFill() }.apply { setOnLongClickListener { moveFill(); true } })
        add(icon(R.drawable.ic_reload) { if (home.visibility != VISIBLE) web.reload() })
        splitBtn = icon(R.drawable.ic_split) { setSplit(!Prefs.sp(context).getBoolean("split_on", false)) }.apply {
            contentDescription = tr("Side panel"); visibility = GONE
        }
        add(splitBtn!!)
    }

    // ---- 5.0 MultiView: a Layby panel beside the main area, on wide screens only (core.Split) ----

    private fun setSplit(on: Boolean) {
        Prefs.sp(context).edit().putBoolean("split_on", on).apply()
        if (on) Stats.track(context, "feature_open", mapOf("feature" to "split"))
        applySplit()
    }

    /**
     * Sizes the side panel and moves the main area's right edge. Hidden while something fills the whole screen
     * (a full-screen video, Live TV playing, the phone's screen, the screensaver); called again when those end.
     */
    fun applySplit() {
        val d = resources.displayMetrics.density
        val contentW = width - paddingLeft - paddingRight - dp(SIDEBAR_DP)
        val contentH = height - paddingTop - paddingBottom
        val fits = app.layby.core.Split.fits(width, height, contentW, d)
        // 6.1: a tall screen (Volvo and other portrait screens) gets the panel underneath, across the whole width.
        val tall = !fits && app.layby.core.Split.fitsStacked(width, height, contentH, d)
        splitBtn?.visibility = if (fits || tall) VISIBLE else GONE
        val sp = Prefs.sp(context)
        val ratio = sp.getInt("split_ratio", 70)
        val full = fullscreen.visibility == VISIBLE || webFull || tvIsFull || mirror.visibility == VISIBLE || saver.visibility == VISIBLE
        val on = !full && (sceneSplit ?: sp.getBoolean("split_on", false))
        val side = if (fits && on) app.layby.core.Split.sideWidth(contentW, ratio, d) ?: 0 else 0
        val bottom = if (tall && on) app.layby.core.Split.bottomHeight(contentH, ratio, d) ?: 0 else 0
        val views = mutableListOf<View>(webBar, ambient, home, pause, lyrics, books, radio, videos, media, ship, games)
        if (!webFull) views += web
        if (!tvIsFull) views += tv
        for (v in views) (v.layoutParams as? FrameLayout.LayoutParams)?.let {
            if (it.rightMargin != side || (v !== webBar && it.bottomMargin != bottom)) { it.rightMargin = side; if (v !== webBar) it.bottomMargin = bottom; v.layoutParams = it }
        }
        (dock.layoutParams as? FrameLayout.LayoutParams)?.let {
            val w = if (bottom > 0) MATCH else side.coerceAtLeast(1)
            val h = if (bottom > 0) bottom else MATCH
            val g = if (bottom > 0) Gravity.BOTTOM else Gravity.END
            val left = if (bottom > 0) dp(SIDEBAR_DP) else 0
            if (it.width != w || it.height != h || it.gravity != g || it.leftMargin != left) { it.width = w; it.height = h; it.gravity = g; it.leftMargin = left; dock.layoutParams = it }
        }
        if (side > 0 || bottom > 0) {
            dock.setRatio(ratio)
            dock.setStacked(bottom > 0)
            dock.setPanel(app.layby.core.Split.valid(sp.getString("split_panel", null), Pause.kind(context).charging))
            dock.visibility = VISIBLE; dock.start()
        } else { dock.visibility = GONE; dock.stop() }
    }

    /**
     * Fill button: the page's video fills the WHOLE car screen — the sidebar and the page's title bar step aside
     * too, like a site's own full screen. A faint ✕ in the corner or the car's back button bring them back.
     */
    fun toggleFill() {
        if (home.visibility == VISIBLE) return
        if (webFull) { webFill(false); return }
        web.evaluateJavascript(Js.fillVideo("on", fillPos(), tr("Full video · hold the button to move it"))) { r -> if (r?.contains("on") == true) webFill(true) }
    }

    /** "Videos fill the screen" (Settings › Car screen, on by default): a programme starting to play fills the car screen. */
    fun autoFill() {
        if (webFull || isDriving || home.visibility == VISIBLE || web.visibility != VISIBLE || fullscreen.visibility == VISIBLE) return
        if (!Prefs.sp(context).getBoolean("video_fill", true)) return
        web.evaluateJavascript(Js.fillVideo("on", fillPos(), "")) { r -> if (r?.contains("on") == true) webFill(true) }
    }

    private var webFull = false
    private val fillExit by lazy {
        TextView(context).apply {
            text = "✕"; textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; alpha = 0.45f; visibility = GONE
            background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0x99000000.toInt()) }
            contentDescription = tr("Exit full screen")
            setOnClickListener { webFill(false) }
        }.also { addView(it, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.START).apply { leftMargin = dp(10); topMargin = dp(10) }) }
    }

    /**
     * Next to the ✕ while a video fills the screen: zoom in until the picture covers the whole car screen (the edges
     * are cut), or back to the whole picture with bars. For videos shaped unlike the car screen (#44); the choice
     * is kept for the next videos, and the car's own back button still ends full screen as before.
     */
    private val fillZoom by lazy {
        android.widget.ImageView(context).apply {
            setImageResource(R.drawable.ic_fill); setPadding(dp(10), dp(10), dp(10), dp(10)); alpha = 0.45f; visibility = GONE
            background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0x99000000.toInt()) }
            contentDescription = tr("How the video fits the screen")
            setOnClickListener { nextFit() }
        }.also { addView(it, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.START).apply { leftMargin = dp(62); topMargin = dp(10) }) }
    }

    private fun webFill(on: Boolean) {
        post { applySplit() }
        if (on == webFull) return
        webFull = on
        if (!on) web.evaluateJavascript(Js.fillVideo("off", fillPos(), ""), null)
        (web.layoutParams as? FrameLayout.LayoutParams)?.let { it.leftMargin = if (on) 0 else dp(SIDEBAR_DP); it.topMargin = if (on) 0 else dp(WEB_BAR_DP); it.rightMargin = 0; it.bottomMargin = 0; web.layoutParams = it }
        sidebar.visibility = if (on) GONE else VISIBLE
        webBar.visibility = if (on) GONE else VISIBLE
        fillExit.visibility = if (on) VISIBLE else GONE
        fillZoom.visibility = if (on) VISIBLE else GONE
        if (on) { fillExit.bringToFront(); fillZoom.bringToFront(); applyFit(fitMode(), label = false) }
        refreshVideoArea()
    }

    /**
     * 5.0: a full-screen video (the site's own, Layby's fill, Live TV) uses the whole car screen on big screens: it
     * goes under thin bands of Android Auto's buttons, but never under its rail, a side panel or the user's margins
     * (core.VideoArea). Called when a video goes full screen and when Android Auto changes what it covers.
     */
    fun refreshVideoArea() {
        val pad = intArrayOf(paddingLeft, paddingTop, paddingRight, paddingBottom)
        val d = resources.displayMetrics.density
        val user = Prefs.carMargins(context).map { (it * d).toInt() }.toIntArray()
        val ins = app.layby.core.VideoArea.insets(width, height, d, pad, user)
        fun place(v: View, on: Boolean, left: Int) {
            val lp = v.layoutParams as? FrameLayout.LayoutParams ?: return
            if (on) { lp.leftMargin = ins[0] - pad[0]; lp.topMargin = ins[1] - pad[1]; lp.rightMargin = ins[2] - pad[2]; lp.bottomMargin = ins[3] - pad[3] }
            else { lp.leftMargin = left; lp.rightMargin = 0; lp.bottomMargin = 0 }
            v.layoutParams = lp
        }
        if (fullscreen.visibility == VISIBLE) place(fullscreen, true, 0)
        if (webFull) place(web, true, 0)
        if (tvIsFull) place(tv, true, 0)
    }

    // ---- 5.0: how the full-screen video fits, chosen per site: Fit (whole picture), Fill (edges cut), Stretch ----

    private fun fitHost(): String = try { android.net.Uri.parse(web.url ?: "").host?.removePrefix("www.") ?: "" } catch (_: Exception) { "" }

    private fun fitMode(): String {
        val sp = Prefs.sp(context)
        return sp.getString("video_fit:" + fitHost(), null)
            ?: if (sp.getBoolean("fill_zoom", false)) "fill" else "fit" // 4.x's one zoom switch, for every site
    }

    /** Applies [mode] to the page's video (the site's own full screen and Layby's fill) and shows its name. */
    private fun applyFit(mode: String, label: Boolean) {
        fillZoom.setColorFilter(if (mode == "fit") Color.WHITE else 0xFF4EA3FF.toInt())
        val name = when (mode) { "fill" -> tr("Fill · edges cut"); "stretch" -> tr("Stretch"); else -> tr("Fit · whole picture") }
        web.evaluateJavascript(Js.videoFit(mode, if (label) name else ""), null)
    }

    /** Fit → Fill → Stretch → Fit, remembered for this site. */
    private fun nextFit() {
        val next = when (fitMode()) { "fit" -> "fill"; "fill" -> "stretch"; else -> "fit" }
        Prefs.sp(context).edit().putString("video_fit:" + fitHost(), next).apply()
        applyFit(next, label = true)
    }

    private fun fitButton() = android.widget.ImageView(context).apply {
        setImageResource(R.drawable.ic_fill); setPadding(dp(10), dp(10), dp(10), dp(10)); alpha = 0.55f
        background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0x99000000.toInt()) }
        contentDescription = tr("How the video fits the screen")
        setColorFilter(if (fitMode() == "fit") Color.WHITE else 0xFF4EA3FF.toInt())
        setOnClickListener { nextFit(); setColorFilter(if (fitMode() == "fit") Color.WHITE else 0xFF4EA3FF.toInt()) }
    }

    /** Hold the fill button: the filled video moves centre → left → right (for a passenger in the back). */
    fun moveFill() {
        if (home.visibility == VISIBLE) return
        val next = when (fillPos()) { "center" -> "left"; "left" -> "right"; else -> "center" }
        Prefs.sp(context).edit().putString("fill_pos", next).apply()
        val label = when (next) { "left" -> tr("Video on the left"); "right" -> tr("Video on the right"); else -> tr("Video in the centre") }
        web.evaluateJavascript(Js.fillVideo("move", next, label), null)
    }

    /** The audio delay setting changed on the phone: apply it to the page playing now, without reloading. */
    fun applyAudioDelay(ms: Int) { web.evaluateJavascript(Js.audioDelay(ms), null) }

    private fun fillPos() = Prefs.sp(context).getString("fill_pos", "center") ?: "center"

    /** Where a car swipe should start on the current screen, or null for "where the last tap was". */
    fun scrollTarget(lastX: Float, lastY: Float): android.graphics.PointF? {
        if (lyrics.visibility == VISIBLE) return lyrics.scrollTarget()
        // Books: the middle (the book's page). Elsewhere (home, web pages, Live TV): where you last tapped, so
        // rows that scroll sideways still work, unless that was the sidebar, whose buttons don't scroll.
        // Where the sidebar really is: Settings › Car screen margins and Android Auto's own panels move everything
        // (padding on this view). Using a fixed 0..76 dp here sent swipes that began after a tap on the sidebar to the
        // sidebar's buttons when a margin was set, so a slightly moving finger on ← cancelled it (4.1.0-beta3 diary).
        val sideR = paddingLeft + if (sidebar.visibility == VISIBLE) sidebar.width else 0
        val centre = android.graphics.PointF((sideR + width - paddingRight) / 2f, (paddingTop + height - paddingBottom) / 2f)
        if (fullscreen.visibility == VISIBLE) return null
        if (books.visibility == VISIBLE || radio.visibility == VISIBLE || videos.visibility == VISIBLE || media.visibility == VISIBLE) return centre
        return if (lastX < sideR) centre else null
    }

    fun typeText(text: String) {
        if (books.visibility == VISIBLE) { books.search(text); return }
        if (radio.visibility == VISIBLE) { radio.search(text); return }
        if (lyrics.visibility == VISIBLE) { if (!lyrics.typeIntoVideo(text)) lyrics.search(text); return }
        if (tv.visibility == VISIBLE) { tv.search(text.trim()); return }
        if (videos.visibility == VISIBLE) { videos.search(text); return }
        if (home.visibility == VISIBLE || web.url == null) { openTyped(text); return }
        web.evaluateJavascript(Js.typeInto(text)) { r -> if (r != "true") openTyped(text) }
    }

    private fun openTyped(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        val q = URLEncoder.encode(t, "UTF-8")
        when {
            t.startsWith("http://") || t.startsWith("https://") -> open(t, desktop)
            !t.contains(' ') && t.contains('.') -> open("https://$t", desktop)
            (web.url ?: "").contains("youtube.") && !streamingPageOff() -> open("https://m.youtube.com/results?search_query=$q", false)
            home.visibility == VISIBLE && !sectionOff("x:streaming") -> startFind(t) // on the home screen: films and series across your services
            else -> open("https://www.google.com/search?q=$q", desktop)
        }
    }

    // ---------- where to watch (films and series across services) ----------

    /** The search shown on the home screen: query, results (null while searching), and whether it failed. */
    private var find: Triple<String, List<WhereToWatch.Title>?, Boolean>? = null
    /** A title on more than one of your services: the services to choose from are shown instead of the posters. */
    private var findPick: WhereToWatch.Title? = null

    fun startFind(q: String) {
        if (sectionOff("x:streaming")) return // Find belongs to Streaming
        find = Triple(q, null, false); findPick = null
        rebuildHome(); home.scrollTo(0, 0)
        Stats.track(context, "feature_open", mapOf("feature" to "where_to_watch"))
        val c = context.applicationContext
        Net.io.execute {
            val r = try { WhereToWatch.search(c, q) } catch (e: Exception) { null }
            Net.main.post {
                if (find?.first != q) return@post
                find = Triple(q, r ?: emptyList(), r == null)
                if (home.visibility == VISIBLE) rebuildHome()
            }
        }
    }

    private fun findSection(c: android.content.Context, f: Triple<String, List<WhereToWatch.Title>?, Boolean>) {
        homeContent.addView(LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(sectionTitle("🔎 " + f.first), LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(pill(tr("Search the web")) { find = null; open("https://www.google.com/search?q=" + URLEncoder.encode(f.first, "UTF-8"), desktop) })
            addView(pill("✕") { find = null; findPick = null; rebuildHome() }, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(8) })
        }, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        val list = f.second
        when {
            list == null -> homeContent.addView(label(tr("Looking on all streaming services…"), 15f, color = 0xFFAAAAAA.toInt()).apply { setPadding(0, dp(8), 0, dp(8)) })
            f.third -> homeContent.addView(label(tr("The search isn't reachable right now. Try again in a moment."), 15f, color = 0xFFFFB4A2.toInt()).apply { setPadding(0, dp(8), 0, dp(8)) })
            list.isEmpty() -> homeContent.addView(label(tr("Nothing found. Try another title."), 15f, color = 0xFFAAAAAA.toInt()).apply { setPadding(0, dp(8), 0, dp(8)) })
            findPick != null -> pickSection(c, findPick!!)
            else -> {
                val row = LinearLayout(c)
                list.forEach { row.addView(findTile(it)) }
                homeContent.addView(HorizontalScrollView(c).apply { isHorizontalScrollBarEnabled = false; addView(row) },
                    LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
                homeContent.addView(label(tr("Streaming data: TMDB and JustWatch"), 11f, color = 0xFF777777.toInt()).apply { setPadding(0, dp(4), 0, 0) })
            }
        }
    }

    /** One big button per service that has the title; the first row goes back to the posters. */
    private fun pickSection(c: android.content.Context, t: WhereToWatch.Title) {
        homeContent.addView(label("▶ " + t.title + if (t.year.isNotEmpty()) " (${t.year})" else "", 18f, bold = true).apply { setPadding(0, dp(8), 0, dp(4)) })
        val row = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(pill("‹ " + tr("Back")) { findPick = null; rebuildHome() }, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(12) })
        t.mine.forEach { p ->
            val site = p.mine!!
            row.addView(LinearLayout(c).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(0xFF2E3242.toInt(), dp(14).toFloat())
                setPadding(dp(14), dp(10), dp(20), dp(10))
                addView(siteIcon(site, 40), LinearLayout.LayoutParams(dp(40), dp(40)))
                addView(label(site.name, 18f, bold = true).apply { setPadding(dp(12), 0, 0, 0) })
                isClickable = true
                setOnClickListener { findPick = null; openFound(t, site) }
            }, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(12) })
        }
        homeContent.addView(HorizontalScrollView(c).apply { isHorizontalScrollBarEnabled = false; addView(row) },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
    }

    private fun pill(t: String, onClick: () -> Unit) = label(t, 14f, bold = true).apply {
        background = rounded(0xFF2E3242.toInt(), dp(16).toFloat())
        setPadding(dp(14), dp(7), dp(14), dp(7))
        setOnClickListener { onClick() }
    }

    private fun findTile(t: WhereToWatch.Title): View {
        val c = context
        val w = dp(132); val h = dp(196)
        val mine = t.mine
        return LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(w, WRAP).apply { rightMargin = dp(12) }
            val frame = FrameLayout(c).apply { background = rounded(0xFF2A2A3A.toInt(), dp(10).toFloat()); clipToOutline = true }
            frame.addView(label(t.title, 13f, bold = true).apply { gravity = Gravity.CENTER; setPadding(dp(8), 0, dp(8), 0) }, FrameLayout.LayoutParams(MATCH, MATCH))
            frame.addView(ImageView(c).apply { scaleType = ImageView.ScaleType.CENTER_CROP; Images.load(t.poster, this) }, FrameLayout.LayoutParams(MATCH, MATCH))
            mine.firstOrNull()?.mine?.let { site ->
                frame.addView(siteIcon(site, 30), FrameLayout.LayoutParams(dp(30), dp(30), Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(6), dp(6)) })
            }
            addView(frame, LinearLayout.LayoutParams(w, h))
            addView(label(t.title + if (t.year.isNotEmpty()) " (${t.year})" else "", 13f, bold = true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0) })
            val status = when {
                mine.size > 1 -> "▶ " + tr("%1\$s platforms available", mine.size.toString())
                mine.isNotEmpty() -> "✓ " + mine.joinToString(", ") { it.mine!!.name }
                t.elsewhere.isNotEmpty() -> tr("Not on your services · on %1\$s. Add it in Layby on your phone.", t.elsewhere.take(2).joinToString(", ") { it.name })
                t.more -> tr("Only to rent or buy")
                else -> tr("Not streaming here")
            }
            addView(label(status, 12f, color = if (mine.isNotEmpty()) 0xFF7CFC9A.toInt() else 0xFFAAAAAA.toInt()).apply { maxLines = 3; ellipsize = TextUtils.TruncateAt.END })
            if (mine.size > 1) setOnClickListener { findPick = t; rebuildHome(); home.scrollTo(0, 0) }
            else if (mine.isNotEmpty()) setOnClickListener { openFound(t, mine.first().mine!!) }
        }
    }

    /** Opens the title on one of the user's services: a deep link when there is one, else the service's search. */
    private fun openFound(t: WhereToWatch.Title, site: Site) {
        val c = context.applicationContext
        Net.io.execute {
            val link = try { WhereToWatch.linkFor(c, t, site) } catch (_: Exception) { site.url }
            // Not if the car screen closed or you drove off while the link was being looked up.
            Net.main.post { if (isAttachedToWindow && !isDriving) open(link, site.desktop) }
        }
    }

    // A site's own full screen (YouTube's ⛶ button…) really fills the car screen: the sidebar steps aside and
    // a small faint button in the corner brings it back (the car's back button does too).
    private fun showFullscreen(view: View, cb: WebChromeClient.CustomViewCallback) {
        post { applySplit() }
        fullscreen.removeAllViews()
        fullscreen.addView(view, FrameLayout.LayoutParams(MATCH, MATCH))
        fullscreen.addView(TextView(context).apply {
            text = "✕"; textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; alpha = 0.45f
            background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0x99000000.toInt()) }
            contentDescription = tr("Exit full screen")
            setOnClickListener { fsCallback?.onCustomViewHidden(); hideFullscreen() }
        }, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.START).apply { leftMargin = dp(10); topMargin = dp(10) })
        (fullscreen.layoutParams as? FrameLayout.LayoutParams)?.let { it.leftMargin = 0; fullscreen.layoutParams = it }
        sidebar.visibility = GONE
        fullscreen.visibility = VISIBLE
        fsCallback = cb
        guardDriving()
        fullscreen.addView(fitButton(), FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.START).apply { leftMargin = dp(62); topMargin = dp(10) })
        applyFit(fitMode(), label = false)
        refreshVideoArea()
    }

    /** Leave Live TV: close its stream and bring the sidebar back if a channel had it hidden. */
    private fun hideTv(keepSound: Boolean = false) {
        // 6.0 (#52): driving, the home or the cockpit can cover Live TV while it keeps playing as sound only.
        if (keepSound && isDriving && tvSoundOnly && tv.isPlaying) { tv.visibility = GONE; tvFull(false); return }
        tvSoundOnly = false
        tv.leave(); tv.visibility = GONE
        tvFull(false)
    }

    // Live TV playing in the car: the channel fills the car screen like a site's full screen does. The player's
    // own close button and the car's back button stop it, and the sidebar comes back.
    private var tvIsFull = false
    private fun tvFull(on: Boolean) {
        post { applySplit() }
        if (on == tvIsFull) return
        tvIsFull = on
        (tv.layoutParams as? FrameLayout.LayoutParams)?.let { it.leftMargin = if (on) 0 else dp(SIDEBAR_DP); it.topMargin = 0; it.rightMargin = 0; it.bottomMargin = 0; tv.layoutParams = it }
        if (fullscreen.visibility != VISIBLE) sidebar.visibility = if (on) GONE else VISIBLE
        refreshVideoArea()
    }

    private fun hideFullscreen() {
        post { applySplit() }
        fullscreen.removeAllViews()
        fullscreen.visibility = GONE
        (fullscreen.layoutParams as? FrameLayout.LayoutParams)?.let { it.leftMargin = dp(SIDEBAR_DP); it.topMargin = 0; it.rightMargin = 0; it.bottomMargin = 0; fullscreen.layoutParams = it }
        sidebar.visibility = VISIBLE
        fsCallback = null
    }

    // ---------- driving ----------

    var isDriving = false
        private set
    /** Whether this screen currently shows the driving state (CarController only re-applies when it differs). */
    val drivingShown: Boolean get() = isDriving

    fun setDriving(driving: Boolean) {
        // 6.0 (#52): what was on screen when the car started moving, to come back to it once parked.
        if (driving && !isDriving) afterPark = shownForPark()
        isDriving = driving
        driveMusic.setParked(!driving)
        if (driving) fillMusicRow()
        nowPlaying.text = web.title?.takeIf { web.url != null && !streamingPageOff() } ?: ""
        // Spaceship mode turns into a calm drive view (speed, heading, odometer, fuel…) instead of being covered.
        ship.setDriving(driving)
        // The drive view is free while moving; once parked, the full cockpit needs Premium (or an earlier Layby).
        if (!driving && ship.visibility == VISIBLE && !Premium.shipIncluded(context)) showShip()
        if (driving) hideGames() // games are for when you're parked
        if (driving && pause.visibility == VISIBLE) showHome() // the break screen is for when you're parked; the timer keeps running
        // Starting to drive: the screen chosen last time (music bar, cockpit or clock).
        if (driving && ship.visibility != VISIBLE && driveMode() == "cockpit" && !sectionOff("b:spaceship")) { showShip(); ship.setDriving(true) }
        // Home as the driving screen: the usual home on top of anything else (its tiles stay locked while moving).
        if (driving && driveMode() == "home") {
            musicOpen = false; clockOpen = false // a player or clock opened while parked doesn't pop back on stopping
            if (home.visibility != VISIBLE) showHome() else rebuildHome() // the Parked/Driving label follows
        }
        setCover(coverWanted())
        // Parked again with nothing left under the driving screen (e.g. the cockpit was closed while moving): the home.
        if (!driving && !musicOpen && !clockOpen && nothingShown()) showHome()
        // A link sent from the phone while moving opens once parked.
        if (!driving) CarController.pendingLink?.let { (u, d) -> CarController.pendingLink = null; post { open(u, d) } }
        if (!driving) backAfterPark()
    }

    /**
     * CI stress robot only (emulator, see CarStress): null while the driving rule holds on this screen, otherwise what
     * broke it. While moving, a video, page or game may never be seen: the driving screen covers it, or it's the
     * cockpit's drive view, or the home in Home mode with every video layer hidden.
     */
    internal fun homeShown() = home.visibility == VISIBLE

    internal fun stressProblem(): String? {
        if (!isDriving) return null
        val videoLayers = listOf("web" to web, "tv" to tv, "fullscreen" to fullscreen, "mirror" to mirror, "games" to games,
            "videos" to videos, "media" to media, "saver" to saver)
        fun shown() = videoLayers.filter { it.second.visibility == VISIBLE }.joinToString(",") { it.first }
        if (cover.visibility == VISIBLE) {
            val ci = indexOfChild(cover)
            videoLayers.firstOrNull { (_, v) -> v.visibility == VISIBLE && v.parent === this && indexOfChild(v) > ci }
                ?.let { return "${it.first} drawn above the driving screen" }
            return null
        }
        if (ship.visibility == VISIBLE) {
            val si = indexOfChild(ship)
            videoLayers.firstOrNull { (_, v) -> v.visibility == VISIBLE && v.parent === this && indexOfChild(v) > si }
                ?.let { return "${it.first} drawn above the drive view" }
            return null
        }
        if (driveMode() == "home" && homeSafe()) {
            val hi = indexOfChild(home)
            videoLayers.firstOrNull { (_, v) -> v.visibility == VISIBLE && v.parent === this && indexOfChild(v) > hi }
                ?.let { return "${it.first} drawn above the home while driving" }
            return null
        }
        return "driving with no driving screen (mode ${driveMode()}, shown: ${shown().ifEmpty { "nothing" }})"
    }

    /** "tv", "web", "webfull" or null: the video on screen when the car started moving (#52). */
    private var afterPark: String? = null
    /** Live TV kept playing as sound only while driving (its picture comes back once parked). */
    private var tvSoundOnly = false

    private fun shownForPark(): String? {
        if (tv.visibility == VISIBLE && tv.isPlaying) { tvSoundOnly = true; return "tv" }
        val other = listOf(home, tv, saver, pause, lyrics, books, radio, videos, media, ship, games, mirror).any { it.visibility == VISIBLE }
        if (other || web.url.isNullOrBlank() || web.url == "about:blank") return null
        return if (fullscreen.visibility == VISIBLE || webFull) "webfull" else "web"
    }

    /**
     * Parked again: back to the video that was on screen when the car started moving, the same page or channel,
     * from where it is now (it kept playing as sound), and filling the screen if it did. Only if, while driving,
     * nothing else was chosen than the driving screens themselves (home, cockpit, music, clock).
     */
    private fun backAfterPark() {
        val was = afterPark ?: return
        afterPark = null
        val keptTv = tvSoundOnly
        tvSoundOnly = false
        val onlyDrivingScreens = listOf(saver, pause, lyrics, books, radio, videos, media, games, mirror).none { it.visibility == VISIBLE }
        if (!onlyDrivingScreens || musicOpen || clockOpen) return
        when (was) {
            "tv" -> if (keptTv && tv.isPlaying) {
                hideShip(); home.visibility = GONE; ambient.visibility = GONE
                tv.visibility = VISIBLE; tvFull(tv.isPlayerFull)
            }
            "web", "webfull" -> if (tv.visibility != VISIBLE && !web.url.isNullOrBlank()) {
                hideShip(); showWeb()
                if (was == "webfull") postDelayed({ if (!isDriving && !webFull && fullscreen.visibility != VISIBLE) toggleFill() }, 600)
            }
        }
    }

    private var bannerShown = false

    private fun nothingShown(): Boolean =
        listOf(home, tv, saver, pause, lyrics, books, radio, videos, media, ship, games, mirror).none { it.visibility == VISIBLE } &&
            fullscreen.visibility != VISIBLE && web.url.let { it.isNullOrBlank() || it == "about:blank" }

    /** Shows the "speed not available" note once for 8 seconds, instead of covering the page. */
    /** Neither the car nor the phone gives a speed now: the home says so instead of "Parked". */
    private var speedUnknown = false

    fun setSpeedUnknown(unknown: Boolean) {
        if (unknown != speedUnknown) { speedUnknown = unknown; if (home.visibility == VISIBLE) rebuildHome() }
        if (!unknown) { banner.visibility = GONE; return }
        if (bannerShown) return
        bannerShown = true
        banner.visibility = VISIBLE
        postDelayed({ banner.visibility = GONE }, 8000)
    }

    /**
     * The screen while the car is moving (and where Home leads while moving).
     * Top: the clock and the drive view (cockpit). Middle: a music player for what plays (Layby's own sound, or
     * Spotify, YouTube Music, Amazon Music, Tidal, Deezer…): picture, progress, buttons, playlists.
     * Bottom: your music apps, to switch while driving (sound only). Video, Live TV and games wait until parked.
     */
    private fun buildDrivingCover(): View = FrameLayout(context).apply {
        setBackgroundColor(Color.BLACK)
        isClickable = true // swallow taps so the page underneath can't be used
        visibility = GONE
        // 6.0 (#51): the calm clock's background (colour, photo, moving) fills the whole driving screen, behind the
        // top row with Home · Music · Cockpit too; its content starts under that row.
        addView(clockDrive, FrameLayout.LayoutParams(MATCH, MATCH))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(10))
            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, _ -> clockDrive.setContentTop(bottom + dp(8)) }
                addView(TextClock(context).apply {
                    coverTopClock = this
                    format24Hour = "HH:mm"; format12Hour = "HH:mm"
                    textSize = 26f; setTextColor(Color.WHITE)
                })
                addView(TextView(context).apply {
                    coverTopNote = this
                    text = tr("Picture hidden while driving — sound keeps playing")
                    textSize = 12f; setTextColor(0xFF888888.toInt()); setPadding(dp(16), 0, dp(8), 0)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                }, LinearLayout.LayoutParams(0, WRAP, 1f))
                // Music · Cockpit · Clock, kept clear of the top-right corner, where Android Auto puts its own home button.
                addView(modeSwitch().also { coverSwitch = it }, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dp(MODE_SWITCH_END_DP) })
            })
            addView(FrameLayout(context).apply {
                addView(driveMusic, FrameLayout.LayoutParams(MATCH, MATCH))
            }, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = dp(8); bottomMargin = dp(8) })
            addView(HorizontalScrollView(context).apply { musicRowBox = this; isHorizontalScrollBarEnabled = false; addView(musicRow) }, LinearLayout.LayoutParams(MATCH, WRAP))
        }, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    // ---- 5.0: the three screens while driving (core.DriveModes) ----

    private fun driveMode() = app.layby.core.DriveModes.valid(sceneMode ?: Prefs.sp(context).getString(app.layby.core.DriveModes.PREF, null), !sectionOff("b:spaceship"))

    // ---- Pictures for the guides (CarSelfTestActivity, emulator only): a screen set up without touching settings ----
    private var sceneMode: String? = null
    private var sceneSplit: Boolean? = null

    /** "home", "music", "clock", "clock-nav", "split": sets this car screen up for a picture; nothing is saved. */
    internal fun testScene(scene: String) {
        when (scene) {
            "music" -> { sceneMode = "music"; setDriving(true) }
            "clock" -> { sceneMode = "clock"; setDriving(true) }
            "clock-nav" -> { NavInfo.demo(); sceneMode = "clock"; setDriving(true) }
            "clock-stops" -> { NavInfo.clearDemo(); AheadFeed.demo(); clockDrive.demoNow = "Song title" to "Artist"; Prefs.sp(context).edit().putBoolean(app.layby.core.DriveModes.widgetKey("stops"), true).apply(); sceneMode = "clock"; setDriving(true) }
            "split" -> { sceneSplit = true; showHome(); applySplit() }
            // 6.0: the tall player on a clock grid, with sample data (the test phone plays nothing).
            "clock-player" -> {
                ClockGridView.demoPlayer = true
                Prefs.sp(context).edit().putString(app.layby.core.ClockGrid.KIND_PREF, "grid")
                    .putString(app.layby.core.ClockGrid.GRID_PREF, "clock,0,0;weather,4,0;date,0,2;music,0,3;player,6,0").apply()
                sceneMode = "clock"; setDriving(true)
            }
            else -> showHome()
        }
        refreshModeSwitches()
    }

    /** Three buttons: the music bar, the cockpit's drive view, the calm clock. The chosen one is filled. */
    private fun modeSwitch(): LinearLayout = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = rounded(0xFF1C2233.toInt(), dp(18).toFloat())
        setPadding(dp(3), dp(3), dp(3), dp(3))
        modeSwitches += this
        refreshModeSwitch(this)
    }

    /** What the car screen shows now, for the lit button (not the remembered choice: parked, Home can be up). */
    @Suppress("USELESS_CAST", "SENSELESS_COMPARISON")
    private fun shownMode(): String {
        val sh = ship as View?; val cv = cover as View? // null while the screen is still being built
        return when {
            sh?.visibility == VISIBLE -> "cockpit"
            cv?.visibility == VISIBLE -> if (clockDrive.visibility == VISIBLE) "clock" else "music"
            else -> "home"
        }
    }

    private fun refreshModeSwitch(box: LinearLayout) {
        box.removeAllViews()
        val cur = shownMode()
        // A narrow screen (the box marked "wide" = its own full row): the buttons share the row and get smaller.
        val fill = box.tag == "row"
        for (m in app.layby.core.DriveModes.modes(!sectionOff("b:spaceship"))) box.addView(TextView(context).apply {
            text = when (m) { "home" -> tr("Home"); "cockpit" -> tr("Cockpit"); "clock" -> tr("Clock"); else -> tr("Music") }
            textSize = if (fill) 14f else 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; maxLines = 1
            setPadding(dp(if (fill) 6 else 16), dp(7), dp(if (fill) 6 else 16), dp(7))
            background = if (m == cur) rounded(0xFF3D7BFF.toInt(), dp(15).toFloat()) else null
            setOnClickListener { setDriveMode(m) }
        }, if (fill) LinearLayout.LayoutParams(0, WRAP, 1f) else LinearLayout.LayoutParams(WRAP, WRAP))
    }

    private fun refreshModeSwitches() = modeSwitches.forEach { refreshModeSwitch(it) }

    /**
     * Home · Music · Cockpit · Clock, parked or driving. The choice is remembered: driving starts in it next time.
     * Home while driving is the usual home, where everything that isn't for driving stays locked.
     */
    private fun setDriveMode(m: String) {
        Prefs.sp(context).edit().putString(app.layby.core.DriveModes.PREF, m).apply()
        Stats.track(context, "feature_open", mapOf("feature" to "drive_$m"))
        refreshModeSwitches()
        if (m == "cockpit") { musicOpen = false; clockOpen = false; showShip(); setDriving(isDriving); return }
        // Leaving the cockpit (or anything else): the home goes back underneath, so stopping shows it, not an empty page.
        if (m == "home" || ship.visibility == VISIBLE) showHome()
        when (m) {
            "music" -> { clockOpen = false; if (!isDriving) { openMusic(); return } }
            "clock" -> { musicOpen = false; if (!isDriving) { clockOpen = true; fillMusicRow() } }
        }
        setCover(coverWanted())
    }

    /** The calm clock opened by its button while parked (driving, the chosen mode decides). */
    private var clockOpen = false

    /** Whether the driving screen (music bar or clock) covers the car screen now. */
    private fun coverWanted(): Boolean =
        if (isDriving) ship.visibility != VISIBLE && !(driveMode() == "home" && homeSafe()) else musicOpen || clockOpen

    /** While driving in Home mode only the home itself may be seen (its tiles answer "When parked"). */
    private fun homeSafe(): Boolean = home.visibility == VISIBLE && fullscreen.visibility != VISIBLE

    /**
     * The safety net for driving: whatever opened (a side button, a poster, the keyboard, Android Auto's lists, a
     * page's own full screen…), if it isn't the home, the cockpit or the driving screen, the driving screen covers it.
     * Called where pages and panels open, and after every layout as a catch-all.
     */
    private fun guardDriving() {
        if (isDriving && cover.visibility != VISIBLE && coverWanted()) setCover(true)
    }

    /** Shows or hides the driving screen, and lets its player follow the music only while it's up. */
    private fun setCover(on: Boolean) {
        cover.visibility = if (on) VISIBLE else GONE
        // While driving, the chosen screen: the calm clock, or the music bar (the cockpit replaces the cover).
        val calm = on && driveMode() == "clock" && (if (isDriving) !musicOpen else clockOpen)
        driveMusic.setActive(on && !calm)
        driveMusic.visibility = if (calm) INVISIBLE else VISIBLE
        clockDrive.visibility = if (calm) VISIBLE else GONE
        clockDrive.setActive(calm)
        coverTopNote?.visibility = if (calm) INVISIBLE else VISIBLE
        coverTopClock?.visibility = if (calm) INVISIBLE else VISIBLE
        musicRowBox?.visibility = if (calm) GONE else VISIBLE
        shipSwitch.visibility = if (ship.visibility == VISIBLE) VISIBLE else GONE
        refreshModeSwitches()
        // Opened from the home's music card while parked, it leaves the side buttons free (Home, Back…).
        (cover.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
            val left = if ((musicOpen || clockOpen) && !isDriving) dp(SIDEBAR_DP) else 0
            if (lp.leftMargin != left) { lp.leftMargin = left; cover.layoutParams = lp }
        }
    }

    /** The big music player opened from the home's music card while parked. */
    private var musicOpen = false
    fun openMusic() {
        if (isDriving) return
        musicOpen = true; fillMusicRow(); driveMusic.setParked(true); setCover(true)
    }
    /** The player's Lyrics button: the lyrics screen, whose Player button comes back. */
    fun lyricsFromPlayer() {
        if (isDriving || sectionOff("b:spotify")) return
        musicOpen = false; setCover(false)
        if (lyrics.visibility != VISIBLE) showLyrics()
    }
    private fun closeMusic(): Boolean {
        if (!musicOpen && !clockOpen) return false
        musicOpen = false; clockOpen = false; if (!isDriving) setCover(false); return true
    }

    /** A compact button per installed music app (its own icon and name): tap to play it here. */
    private fun fillMusicRow() {
        musicRow.removeAllViews()
        // Layby's own radio first: the last station (or the first favourite), sound only, so also while driving.
        val st = if (sectionOff("b:radio")) null else Radio.last(context) ?: Radio.favourites(context).firstOrNull()
        if (st != null) musicRow.addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(0xFF1E2230.toInt(), dp(14).toFloat())
            setPadding(dp(10), dp(8), dp(16), dp(8))
            addView(ImageView(context).apply { setImageResource(R.drawable.ms_radio); setColorFilter(0xFFFDA4AF.toInt()) }, LinearLayout.LayoutParams(dp(36), dp(36)))
            addView(TextView(context).apply {
                text = tr("Radio · %1\$s", st.name); textSize = 14f; setTextColor(Color.WHITE); setPadding(dp(10), 0, 0, 0)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END; maxWidth = dp(260)
            })
            isClickable = true
            contentDescription = tr("Radio")
            setOnClickListener { playRadio(null) }
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(10) })
        MusicApps.installed(context).forEach { a ->
            musicRow.addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(0xFF1E2230.toInt(), dp(14).toFloat())
                setPadding(dp(10), dp(8), dp(16), dp(8))
                addView(ImageView(context).apply { setImageDrawable(a.icon) }, LinearLayout.LayoutParams(dp(36), dp(36)))
                addView(TextView(context).apply {
                    text = a.label; textSize = 14f; setTextColor(Color.WHITE); setPadding(dp(10), 0, 0, 0)
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                isClickable = true
                setOnClickListener { CarController.playMusicHere(a.pkg) }
            }, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(10) })
        }
    }

    /** Pauses every video/audio on the page. */
    fun pauseAll() { web.evaluateJavascript(Js.PAUSE_ALL, null); tv.leave(); books.pause(); radio.panelPause(); videos.pause(); media.pause() }

    // ---------- car media buttons (steering wheel) and the driving overlay's Play/Pause ----------

    /** Play/pause what's on screen. [wantPlaying] null = toggle. */
    fun mediaPlayPause(wantPlaying: Boolean?) {
        when {
            lyrics.visibility == VISIBLE -> if (wantPlaying == null) lyrics.playPause() else lyrics.setPlaying(wantPlaying)
            lastOwn == "videos" && !videos.isPlaying && !media.isPlaying && videos.nowInfo != null -> if (wantPlaying == null) videos.playPause() else videos.setPlaying(wantPlaying)
            lastOwn == "media" && !videos.isPlaying && !media.isPlaying && media.nowInfo != null -> if (wantPlaying == null) media.playPause() else media.setPlaying(wantPlaying)
            lastOwn == "books" && !videos.isPlaying && !media.isPlaying && books.nowInfo != null -> if (wantPlaying == null) books.playPause() else books.setPlaying(wantPlaying)
            lastOwn == "listen" && !videos.isPlaying && !media.isPlaying && Listen.nowInfo != null -> if (wantPlaying == null) Listen.playPause() else Listen.setPlaying(wantPlaying)
            lastOwn == "radio" && !videos.isPlaying && !media.isPlaying && radio.nowInfo != null -> if (wantPlaying == null) radio.playPause() else radio.setPlaying(wantPlaying)
            videos.visibility == VISIBLE || videos.isPlaying -> if (wantPlaying == null) videos.playPause() else videos.setPlaying(wantPlaying)
            media.visibility == VISIBLE || media.isPlaying -> if (wantPlaying == null) media.playPause() else media.setPlaying(wantPlaying)
            tv.visibility == VISIBLE && tv.isPlaying -> if (wantPlaying == null) tv.playPause() else tv.setPlaying(wantPlaying)
            books.isPlaying || books.visibility == VISIBLE -> if (wantPlaying == null) books.playPause() else books.setPlaying(wantPlaying)
            radio.isPlaying || radio.visibility == VISIBLE -> if (wantPlaying == null) radio.playPause() else radio.setPlaying(wantPlaying)
            else -> if (streamingPageOff()) web.evaluateJavascript(Js.PAUSE_ALL, null) // Streaming turned off: its page stays paused
                else web.evaluateJavascript(when (wantPlaying) { true -> Js.PLAY; false -> Js.PAUSE_ALL; null -> Js.PLAY_PAUSE }, null)
        }
    }

    /** Next / previous: 30 s forward or 10 s back in a video; the next or previous chapter in an audiobook; the next or previous channel on Live TV. */
    fun mediaSkip(forward: Boolean) {
        when {
            lyrics.visibility == VISIBLE -> lyrics.skipVideo(forward) // the song video, if it's up
            lastOwn == "videos" && !videos.isPlaying && !media.isPlaying && videos.nowInfo != null -> videos.seekBy(if (forward) 30_000 else -10_000)
            lastOwn == "media" && !videos.isPlaying && !media.isPlaying && media.nowInfo != null -> media.seekBy(if (forward) 30_000 else -10_000)
            lastOwn == "books" && !videos.isPlaying && !media.isPlaying && books.nowInfo != null -> books.skip(forward)
            lastOwn == "listen" && !videos.isPlaying && !media.isPlaying && Listen.nowInfo != null -> Listen.skip(forward) // podcast −15 / +30 s, next / previous song
            lastOwn == "radio" && !videos.isPlaying && !media.isPlaying && radio.nowInfo != null -> radio.step(forward) // next / previous favourite station
            videos.visibility == VISIBLE || videos.isPlaying -> videos.seekBy(if (forward) 30_000 else -10_000)
            media.visibility == VISIBLE || media.isPlaying -> media.seekBy(if (forward) 30_000 else -10_000)
            books.isPlaying || books.visibility == VISIBLE -> books.skip(forward)
            radio.isPlaying || radio.visibility == VISIBLE -> radio.step(forward)
            tv.visibility == VISIBLE -> tv.stepChannel(if (forward) 1 else -1) // Live TV: next / previous channel
            else -> if (Prefs.sp(context).getString("skip_mode", "seek") == "next")
                web.evaluateJavascript(Js.nextVideo(forward)) { r -> if (r != "true") web.evaluateJavascript(Js.seekBy(if (forward) 30 else -10), null) }
            else web.evaluateJavascript(Js.seekBy(if (forward) 30 else -10), null)
        }
    }

    /**
     * What's playing on Layby's car screen, for the car's media buttons and displays (media card, and the
     * instrument cluster on cars that show media there): title, second line, picture, progress.
     */
    fun nowInfo(cb: (NowInfo) -> Unit) {
        when {
            lyrics.visibility == VISIBLE && lyrics.videoIsPlaying -> cb(NowInfo(true, tr("Song video")))
            lyrics.visibility == VISIBLE -> cb(NowInfo.NONE) // Spotify (or the music app) has its own card
            videos.isPlaying -> { lastOwn = "videos"; cb(videos.nowInfo ?: NowInfo(true, videos.title)) }
            media.isPlaying -> { lastOwn = "media"; cb(media.nowInfo ?: NowInfo(true, media.title)) }
            tv.visibility == VISIBLE && tv.isPlaying -> { lastOwn = "tv"; cb(tv.nowInfo ?: NowInfo(false, tr("Live TV"))) }
            books.isPlaying -> { lastOwn = "books"; cb(books.nowInfo ?: NowInfo(true, "Audiobook")) }
            radio.isPlaying -> { lastOwn = "radio"; cb(radio.nowInfo ?: NowInfo(true, tr("Radio"))) }
            Listen.isPlaying -> { lastOwn = "listen"; cb(Listen.nowInfo ?: NowInfo(true, tr("Podcasts"))) }
            // Paused, but it was the last of Layby's own to play: it stays the one to start again.
            lastOwn == "videos" && videos.nowInfo != null -> cb(videos.nowInfo!!)
            lastOwn == "media" && media.nowInfo != null -> cb(media.nowInfo!!)
            lastOwn == "books" && books.nowInfo != null -> cb(books.nowInfo!!)
            lastOwn == "radio" && radio.nowInfo != null -> cb(radio.nowInfo!!)
            lastOwn == "listen" && Listen.nowInfo != null -> cb(Listen.nowInfo!!)
            web.url == null || streamingPageOff() -> cb(NowInfo.NONE) // a service's page left paused with Streaming off isn't "playing"
            else -> {
                val site = webBarTitle.text?.toString().orEmpty()
                web.evaluateJavascript(Js.NOW_INFO) { r ->
                    val o = try { org.json.JSONArray("[$r]").optString(0, null)?.takeIf { it.startsWith("{") }?.let { org.json.JSONObject(it) } } catch (_: Exception) { null }
                    // A page with nothing to play (a menu, a sign-in page) isn't a sound to control.
                    if (o == null) { cb(NowInfo.NONE); return@evaluateJavascript }
                    if (o.optBoolean("p")) lastOwn = "web"
                    val artist = o.optString("a")
                    cb(NowInfo(
                        playing = o.optBoolean("p"),
                        title = o.optString("t").ifBlank { web.title.orEmpty() },
                        subtitle = if (artist.isNotBlank() && artist != site) "$artist · $site" else site,
                        art = o.optString("img").takeIf { it.startsWith("https://") || it.startsWith("http://") },
                        positionMs = (o.optDouble("c", 0.0) * 1000).toLong().coerceAtLeast(0),
                        durationMs = (o.optDouble("d", 0.0) * 1000).toLong().coerceIn(0, 48 * 3600_000L),
                    ))
                }
            }
        }
    }

    // ---------- Simple controls (cars without a touchscreen): the car's own buttons ----------

    /** Plays a Live TV channel picked in the car's list; [keys] is that list, for previous / next. */
    fun simplePlayTv(key: String, keys: List<String>) {
        val ch = app.layby.tv.TvRepo.find(key) ?: return
        showTv()
        if (isDriving || tv.visibility != VISIBLE) return // Live TV is for when you're parked: no sound behind a hidden player
        tv.playFrom(ch, keys.mapNotNull { app.layby.tv.TvRepo.find(it) })
    }

    fun simpleStepTv(delta: Int) { if (tv.visibility == VISIBLE) tv.stepChannel(delta) }

    /** A phone video picked on the phone's Phone videos list (parked only). */
    fun playVideoFromPhone(id: Long): String? {
        if (isDriving) return tr("When parked")
        if (sectionOff("b:videos")) return tr("Turned off in Sections")
        simplePlayVideo(id); return null
    }

    /** 6.1: a podcast episode that is a video, picked in Podcasts. Parked only; otherwise the caller plays its sound. */
    private fun playPodcastVideo(id: String, url: String, title: String, podcast: String, startMs: Long): Boolean {
        if (isDriving) return false
        if (Listen.isOn) Listen.pause()
        exitFullscreen(); hideShip(); hideGames(); hideMirror(); hideSaver(); hidePause(); hideLyrics()
        hideBooks(pause = true); hideRadio(pause = true); hideMedia(); hideTv()
        web.evaluateJavascript(Js.PAUSE_ALL, null)
        home.visibility = GONE; guardDriving()
        ambient.visibility = GONE
        videos.visibility = VISIBLE
        videos.playUrl("pod_$id", url, title, podcast, startMs)
        Stats.track(context, "feature_open", mapOf("feature" to "podcast_video"))
        return true
    }

    /** Plays a phone video picked in the car's list. */
    fun simplePlayVideo(id: Long) { showVideos(); if (videos.visibility == VISIBLE) videos.playById(id) }

    /** Jumps in whatever is playing (negative = back). */
    fun simpleSeek(seconds: Int) {
        when {
            videos.visibility == VISIBLE || videos.isPlaying -> videos.seekBy(seconds * 1000L)
            media.visibility == VISIBLE || media.isPlaying -> media.seekBy(seconds * 1000L)
            tv.visibility == VISIBLE || lyrics.visibility == VISIBLE || books.visibility == VISIBLE || radio.visibility == VISIBLE || radio.isPlaying -> {} // nothing to jump in a live station
            else -> web.evaluateJavascript(Js.seekBy(seconds), null)
        }
    }

    /** Close any Live TV stream (the car screen is going away). */
    fun leaveTv() = tv.leave()

    // ---------- home screen ----------

    fun rebuildHome() {
        val c = context
        // See-through home screen when the moving background is on.
        val moving = AmbientView.isOn(c)
        syncAmbient()
        // White frosted glass by day, smoked glass at night (the car's own day/night when it tells it); plain dark
        // over the moving background and the search results.
        val hp = if (moving || find != null) Look.DARK else Look.car(c)
        homeP = hp
        if (moving) home.setBackgroundColor(Color.TRANSPARENT)
        else if (hp.glass) { if ((home.background as? GlassBackground)?.isNight != hp.dark) home.background = GlassBackground(hp.dark) }
        else home.setBackgroundColor(hp.bg)
        homeContent.removeAllViews()
        homeContent.setPadding(dp(20), dp(14), dp(20), dp(20))

        // Header: name, parked, clock
        homeContent.addView(LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label(tr("Layby"), 26f, bold = true, color = hp.text))
            addView(label(if (isDriving) tr("Driving") else if (speedUnknown) tr("Speed not available") else tr("Parked"), 13f, bold = true, color = if (isDriving) hp.drivingFg else hp.parkedFg).apply {
                setPadding(dp(12), dp(5), dp(12), dp(5)); background = rounded(if (isDriving) hp.drivingBg else hp.parkedBg, dp(99).toFloat())
            }, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(14) })
            addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
            // Home · Music · Cockpit · Clock, the same buttons as on the driving screen: here on wide screens.
            (homeSwitch.parent as? ViewGroup)?.removeView(homeSwitch)
            homeSwitch.tag = if (narrowHome) "row" else null; refreshModeSwitch(homeSwitch)
            if (!narrowHome) addView(homeSwitch, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dp(16) })
            addView(TextClock(c).apply { format24Hour = "HH:mm"; format12Hour = "HH:mm"; textSize = 28f; setTextColor(hp.text); setTypeface(typeface, Typeface.BOLD) })
        })
        // Narrow or tall screens: the buttons get their own row under the header.
        if (narrowHome) homeContent.addView(homeSwitch, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })

        // What's playing, with its buttons, and the launchpad hint
        homeContent.addView(LinearLayout(c).apply {
            // The music card grows with its buttons (a fixed height cut off the app's own buttons).
            addView(homeNowCard(hp).apply { minimumHeight = dp(104) }, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(10), dp(16), dp(10))
                background = homeCardBg(hp)
                addView(label(tr("Your phone is your remote"), 16f, bold = true, color = hp.text))
                addView(label(tr("On the phone, open Layby › Home (bottom left) and tap a tile, e.g. YouTube or Live TV: it opens here."), 13f, color = hp.muted).apply { setPadding(0, dp(4), 0, 0) })
            }, LinearLayout.LayoutParams(dp(300), MATCH).apply { leftMargin = dp(14) })
        }, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(14) })
        updateHomeNow()

        val streamingOn = Tiles.on(c, "x:streaming")
        if (find == null && streamingOn) homeContent.addView(pill("🔎  " + tr("Find a film or series")) { CarController.openKeyboard?.invoke() },
            LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(8) })
        if (streamingOn) find?.let { findSection(c, it) }

        // A new version is out: a short note (installing happens on the phone, not while driving)
        Updates.check(c) { if (home.visibility == VISIBLE) rebuildHome() }
        Updates.available(c)?.let { up ->
            homeContent.addView(LinearLayout(c).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(0xCC1E6B3A.toInt(), dp(12).toFloat())
                setPadding(dp(14), dp(8), dp(14), dp(8))
                addView(ImageView(c).apply { setImageResource(app.layby.R.drawable.ms_update) }, LinearLayout.LayoutParams(dp(22), dp(22)).apply { rightMargin = dp(10) })
                addView(label(tr("Layby %1\$s is out · open Layby on your phone to update", up.version), 14f), LinearLayout.LayoutParams(0, WRAP, 1f))
            }, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        }

        // Next game of each followed team or competition (chosen on the phone: My teams)
        if (Tiles.on(c, "x:sport")) Follows.all(c).forEach { f ->
            val card = if (f.isF1) F1Schedule.next(c) { if (home.visibility == VISIBLE) rebuildHome() }?.let { f1Card(it, f) }
                else Fixtures.next(c, f) { if (home.visibility == VISIBLE) rebuildHome() }?.let { matchCard(it, f) }
            if (card != null) homeContent.addView(card, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        }

        // Continue watching
        val watched = if (Tiles.on(c, "x:continue") && Tiles.on(c, "x:streaming")) WatchStore.all(c) else emptyList()
        if (watched.isNotEmpty()) {
            homeContent.addView(sectionTitle(tr("Continue watching")))
            val row = LinearLayout(c)
            watched.forEach { row.addView(posterTile(it)) }
            homeContent.addView(HorizontalScrollView(c).apply {
                isHorizontalScrollBarEnabled = false
                addView(row)
            })
        }

        // 5.0: Watch / Listen / Play / Relax. A tap shows only that family's tiles; All shows everything as before.
        // Five equal chips across the width (narrow and tall car screens included), the text shrinking to fit.
        homeContent.addView(LinearLayout(c).apply {
            listOf(null to tr("All"), app.layby.core.Family.WATCH to tr("Watch"), app.layby.core.Family.LISTEN to tr("Listen"),
                app.layby.core.Family.PLAY to tr("Play"), app.layby.core.Family.RELAX to tr("Relax")).forEachIndexed { i, (f, name) ->
                val on = homeFamily == f
                addView(label(name, 17f, bold = true, color = if (on) Color.BLACK else hp.text).apply {
                    gravity = Gravity.CENTER; maxLines = 1; minHeight = dp(56)
                    setAutoSizeTextTypeUniformWithConfiguration(10, 17, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                    background = rounded(if (on) 0xFFFFC46B.toInt() else hp.card, dp(99).toFloat())
                    setOnClickListener { homeFamily = f; rebuildHome() }
                }, LinearLayout.LayoutParams(0, dp(56), 1f).apply { if (i > 0) leftMargin = dp(8) })
            }
        }, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })

        // The tiles, grouped into sections (in the order chosen on the phone within each section): a round
        // category icon on a card, the same tiles as the phone's launchpad.
        val cols = (width / dp(150)).coerceIn(3, 8)
        val sections = LinkedHashMap<String, MutableList<View>>()
        listOf(tr("Live TV"), tr("Listen"), tr("Streaming"), tr("My media"), tr("Games"), tr("Extras"), tr("Phone")).forEach { sections[it] = ArrayList() }
        Tiles.visible(c).filter { t -> homeFamily == null || app.layby.core.Features.familyOf(t.key) == homeFamily }.forEach { t ->
            val sec = when {
                t.key == "b:tv" || t.key == "b:vod" -> tr("Live TV")
                // Radio sits under Listen with podcasts, music and books (Matteo, 26 Dec 2026).
                t.key == "b:radio" || t.key == "b:podcasts" || t.key == "b:music" || t.key == "b:books" -> tr("Listen")
                t.key.startsWith("s:") -> tr("Streaming")
                t.key == "b:media" -> tr("My media")
                t.key == "b:games" || t.key == "b:retro" -> tr("Games")
                t.key == "b:spaceship" || t.key == "b:saver" || t.key == "b:pause" -> tr("Extras")
                else -> tr("Phone")
            }
            val tile = homeTile(t, hp)
            if (t.key == "b:radio") sections[sec]?.add(0, tile) else sections[sec]?.add(tile) // radio first in Listen
        }
        // 6.0: Free TV, after the Live TV and streaming tiles' sections (official live pages, see FreeTv).
        if (Tiles.on(c, "x:freetv") && FreeTv.onHome(c) && (homeFamily == null || homeFamily == app.layby.core.Family.WATCH)) {
            val cc = WhereToWatch.country(c)
            // 6.0: where you are first, then your language's country (e.g. RaiPlay for Italians abroad), then for everyone.
            val groups = FreeTv.groups(c, cc, allCountries = false)
            if (groups.isNotEmpty()) {
                var at = (sections.keys.indexOf(tr("Streaming")) + 1)
                val l = sections.entries.toMutableList()
                for (g in groups) {
                    val name = tr("Free TV") + " · " + (g.country?.let { WhereToWatch.countryName(it) } ?: tr("For everyone"))
                    l.add(at.coerceIn(0, l.size), java.util.AbstractMap.SimpleEntry(name, g.channels.map { freeTvTile(it, hp) }.toMutableList()))
                    at++
                }
                sections.clear(); l.forEach { sections[it.key] = it.value }
                freeTvNote = FreeTv.note(cc)
            }
        }
        sections.forEach { (title, tiles) ->
            if (tiles.isEmpty()) return@forEach
            homeContent.addView(sectionTitle(title))
            if (title == tr("Free TV") + " · " + WhereToWatch.countryName(WhereToWatch.country(c))) freeTvNote?.let { homeContent.addView(label(it, 13f, color = hp.muted).apply { setPadding(dp(6), 0, 0, dp(4)) }) }
            tiles.chunked(cols).forEach { chunk ->
                val r = LinearLayout(c)
                chunk.forEach { t -> r.addView(t, LinearLayout.LayoutParams(0, dp(112), 1f).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) }) }
                repeat(cols - chunk.size) { r.addView(View(c), LinearLayout.LayoutParams(0, dp(112), 1f).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) }) }
                homeContent.addView(r)
            }
        }
    }

    private var freeTvNote: String? = null

    /** One Free TV channel: the site's icon, its name and, when the site asks for a free sign-up, a small note. */
    private fun freeTvTile(ch: FreeTv.Channel, p: Look.Palette): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        setPadding(dp(6), dp(10), dp(6), dp(8))
        background = homeCardBg(p)
        val circle = FrameLayout(context).apply { background = rounded(0xFF1B5E20.toInt(), dp(99).toFloat()) }
        val iv = ImageView(context).apply { setImageResource(app.layby.R.drawable.ms_web); imageTintList = android.content.res.ColorStateList.valueOf(Color.WHITE) }
        circle.addView(iv, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
        Images.load(Sites.iconUrl(Site(ch.name, ch.url, true, 0, "")), iv) { _ -> iv.post { iv.imageTintList = null } }
        addView(circle, LinearLayout.LayoutParams(dp(56), dp(56)))
        addView(label(ch.name, 14f, bold = true, color = p.text).apply {
            gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(6), 0, 0)
        })
        if (ch.account) addView(label(tr("Free account"), 11f, color = p.muted).apply { gravity = Gravity.CENTER; maxLines = 1 })
        contentDescription = ch.name
        setOnClickListener { if (isDriving) return@setOnClickListener; openFreeTv(ch) }
    }

    /** 5.0: the family chosen on the home screen (null = all). */
    private var homeFamily: app.layby.core.Family? = null

    /** The look the home screen was last drawn with. */
    private var homeP: Look.Palette = Look.DARK

    private fun homeCardBg(p: Look.Palette) = GradientDrawable().apply {
        setColor(p.card); cornerRadius = dp(18).toFloat(); if (!p.dark || p.glass) setStroke(dp(1), p.line) // glass: its light edge
    }

    /** One tile of the home screen: icon in a soft circle and the name; opens like the phone's launchpad does. */
    private fun homeTile(t: Tiles.Tile, p: Look.Palette): View = LinearLayout(context).apply {
        val look = Look.tile(t.key, t.label)
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        setPadding(dp(6), dp(10), dp(6), dp(8))
        background = homeCardBg(p)
        val circle = FrameLayout(context).apply { background = rounded(look.hue.bg(p), dp(99).toFloat()) }
        val iv = ImageView(context).apply { setImageResource(look.icon); imageTintList = android.content.res.ColorStateList.valueOf(look.hue.fg(p)) }
        circle.addView(iv, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER))
        if (t.key.startsWith("a:")) PhoneApps.info(context, t.key.removePrefix("a:"))?.icon?.let { iv.setImageDrawable(it); iv.imageTintList = null }
        if (t.key.startsWith("s:")) Sites.load(context).firstOrNull { it.url == t.key.removePrefix("s:") }?.let { site ->
            Images.load(Sites.iconUrl(site), iv) { _ -> iv.post { iv.imageTintList = null } }
        }
        addView(circle, LinearLayout.LayoutParams(dp(56), dp(56)))
        addView(label(look.label, 15f, bold = true, color = p.text).apply {
            gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(8), 0, 0)
        })
        contentDescription = look.label
        isFocusable = true
        setOnClickListener { openFromPhone(t.key)?.let { why -> android.widget.Toast.makeText(context, why, android.widget.Toast.LENGTH_SHORT).show() } }
    }

    private var homeNowTitle: TextView? = null
    private var homeNowSub: TextView? = null
    private var homeNowArt: ImageView? = null
    private var homeNowPlay: ImageView? = null
    private var homeNowArtUrl: String? = null
    private val homeNowTick = Runnable { updateHomeNow() }

    /** What's playing (Layby's own sound, or a music app), with previous / play-pause / next. */
    private fun homeNowCard(p: Look.Palette): View = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setOnClickListener { openMusic() } // the big player (the one shown while driving), parked too
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = homeCardBg(p)
        val art = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(p.card2, dp(12).toFloat()); clipToOutline = true }
        homeNowArt = art; homeNowArtUrl = null
        addView(art, LinearLayout.LayoutParams(dp(76), dp(76)).apply { rightMargin = dp(14) })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            homeNowSrc = label("", 12f, bold = true, color = p.muted).apply { maxLines = 1 }
            addView(homeNowSrc)
            homeNowTitle = label("", 17f, bold = true, color = p.text).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
            homeNowSub = label("", 14f, color = p.muted).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
            addView(homeNowTitle); addView(homeNowSub)
            // The music app's own buttons (shuffle, repeat, like…), up to three, under the song: beside the big
            // buttons they ran off narrow cards and couldn't be pressed.
            homeNowExtras = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
            homeNowExtrasKey = ""
            addView(homeNowExtras, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(6) })
        }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(8) })
        fun btn(res: Int, desc: String, bg: Int, fg: Int, act: () -> Unit) = ImageView(context).apply {
            setImageResource(res); imageTintList = android.content.res.ColorStateList.valueOf(fg)
            setPadding(dp(14), dp(14), dp(14), dp(14)); background = rounded(bg, dp(99).toFloat())
            contentDescription = desc; isFocusable = true
            setOnClickListener { act(); postDelayed({ updateHomeNow() }, 400) }
        }
        addView(btn(R.drawable.ms_prev, tr("Previous"), p.card2, p.text) { homeSkip(false) }, LinearLayout.LayoutParams(dp(56), dp(56)))
        homeNowPlay = btn(R.drawable.ms_play, tr("Play/Pause"), p.accentStrong, Color.WHITE) { homePlayPause() }
        addView(homeNowPlay, LinearLayout.LayoutParams(dp(64), dp(64)).apply { leftMargin = dp(10); rightMargin = dp(10) })
        addView(btn(R.drawable.ms_next, tr("Next"), p.card2, p.text) { homeSkip(true) }, LinearLayout.LayoutParams(dp(56), dp(56)))
    }

    private var homeNowSrc: TextView? = null
    private var homeNowExtras: LinearLayout? = null
    private var homeNowExtrasKey = ""

    private fun homeExtras(c: android.media.session.MediaController?, st: android.media.session.PlaybackState?) {
        val row = homeNowExtras ?: return
        val p = homeP
        val acts = st?.customActions.orEmpty().take(3)
        val key = (c?.packageName ?: "") + (c?.sessionToken?.hashCode() ?: 0) + acts.joinToString { it.action + it.icon }
        if (key == homeNowExtrasKey) return
        homeNowExtrasKey = key
        row.removeAllViews()
        if (c == null) return
        val pkgCtx = try { context.createPackageContext(c.packageName, 0) } catch (_: Exception) { null }
        acts.forEach { a ->
            row.addView(ImageView(context).apply {
                try { setImageDrawable(pkgCtx?.getDrawable(a.icon)) } catch (_: Exception) {}
                imageTintList = android.content.res.ColorStateList.valueOf(p.text)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(12), dp(12), dp(12), dp(12)); background = rounded(p.card2, dp(99).toFloat())
                contentDescription = a.name; isFocusable = true
                setOnClickListener { try { c.transportControls.sendCustomAction(a, null) } catch (_: Exception) {}; postDelayed({ homeNowExtrasKey = ""; updateHomeNow() }, 500) }
            }, LinearLayout.LayoutParams(dp(52), dp(52)).apply { if (row.childCount > 0) leftMargin = dp(10) })
        }
    }

    private fun musicController() = if (NowPlaying.hasAccess(context)) NowPlaying.soundController(context) else null

    /** Which of Layby's own players played last ("videos", "media", "books", "tv", "web"): a paused one stays in charge. */
    private var lastOwn: String? = null
    /** Who played last, Layby ("own") or a music app ("app"): when both are paused, that one stays in the players. */
    private var lastSound: String? = null

    /**
     * Which sound the players (driving screen, home card, phone launchpad) control. Layby's own (a video whose picture
     * is hidden while driving, Live TV, a book…) also when paused, so it can be paused, started again and moved
     * back or forward like music; a music app only when it plays and Layby's own doesn't.
     */
    fun soundSource(cb: (own: NowInfo?, app: android.media.session.MediaController?) -> Unit) {
        val ext = musicController()
        val extPlaying = ext?.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING
        nowInfo { n ->
            val mine = n.takeIf { it.title.isNotBlank() }
            if (mine?.playing == true) lastSound = "own" else if (extPlaying) lastSound = "app"
            val own = when {
                mine == null -> null
                mine.playing -> mine
                extPlaying -> null
                lastSound == "app" && ext?.metadata != null -> null
                else -> mine
            }
            cb(own, if (own != null) null else ext?.takeIf { it.metadata != null })
        }
    }


    /**
     * The car's own media buttons (steering wheel, Android Auto's media card) reach Layby's session. They act on the
     * same sound the players show: a music app playing under Layby gets its own next / previous / play / pause,
     * Layby's own video or book its pause and 30 s / 10 s jumps.
     */
    fun carKey(play: Boolean? = null, skip: Int = 0) = soundSource { own, ext ->
        if (own == null && ext != null) {
            val t = ext.transportControls
            when {
                skip > 0 -> t.skipToNext()
                skip < 0 -> t.skipToPrevious()
                play == true -> t.play()
                play == false -> t.pause()
                ext.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING -> t.pause()
                else -> t.play()
            }
        } else if (skip != 0) mediaSkip(skip > 0) else mediaPlayPause(play)
    }

    private fun homePlayPause() = soundSource { own, ext ->
        if (own == null && ext != null) {
            val playing = ext.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING
            if (playing) ext.transportControls.pause() else ext.transportControls.play()
            // Some apps (Spotify after a pause, for one) ignore play() from another app: if nothing changed, the
            // same press as a media button, which they do answer.
            postDelayed({
                if ((ext.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING) == playing) {
                    val code = if (playing) android.view.KeyEvent.KEYCODE_MEDIA_PAUSE else android.view.KeyEvent.KEYCODE_MEDIA_PLAY
                    try {
                        ext.dispatchMediaButtonEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, code))
                        ext.dispatchMediaButtonEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, code))
                    } catch (_: Exception) {}
                }
                postDelayed({ updateHomeNow() }, 500)
            }, 700)
        } else mediaPlayPause(null)
        updateHomeNow()
    }

    private fun homeSkip(forward: Boolean) = soundSource { own, ext ->
        if (own == null && ext != null) { if (forward) ext.transportControls.skipToNext() else ext.transportControls.skipToPrevious() }
        else mediaSkip(forward)
    }

    private fun updateHomeNow() {
        removeCallbacks(homeNowTick)
        val t = homeNowTitle ?: return
        fun show(title: String, sub: String, playing: Boolean) {
            t.text = title.ifBlank { tr("Nothing playing") }
            homeNowSub?.text = if (title.isBlank()) tr("Pick music or a video below") else sub
            homeNowPlay?.setImageResource(if (playing) R.drawable.ms_pause else R.drawable.ms_play)
        }
        soundSource { own, ext ->
            val m = ext?.metadata
            if (own == null && ext != null && m != null) {
                show(m.getString(android.media.MediaMetadata.METADATA_KEY_TITLE).orEmpty(), m.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
                    ext.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING)
                // The picture only when the song changes (fetching it every second is slow on the car's screen).
                val artKey = "ext:" + ext.packageName + m.getString(android.media.MediaMetadata.METADATA_KEY_TITLE) + m.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST)
                if (artKey != homeNowArtUrl) {
                    homeNowArtUrl = artKey
                    homeNowArt?.let { v -> (m.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART))?.let { v.setImageBitmap(it) } ?: v.setImageDrawable(null) }
                }
                homeNowSrc?.text = PhoneApps.label(context, ext.packageName)
                homeExtras(ext, ext.playbackState)
            } else {
                homeNowSrc?.text = if (own != null) "Layby" else ""
                homeExtras(null, null)
                val n = own ?: NowInfo.NONE
                show(n.title, n.subtitle, n.playing)
                if (n.art != homeNowArtUrl) { homeNowArtUrl = n.art; homeNowArt?.let { if (n.art != null) Images.load(n.art, it) else it.setImageDrawable(null) } }
            }
        }
        if (home.visibility == VISIBLE) postDelayed(homeNowTick, 2000)
    }

    private fun posterTile(e: WatchEntry): View {
        val c = context
        val site = Sites.load(c).firstOrNull { it.name == e.platform }
        val w = dp(120); val h = dp(178)
        return LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(w, WRAP).apply { rightMargin = dp(12) }

            val frame = FrameLayout(c).apply { background = rounded(0xFF2A2A3A.toInt(), dp(10).toFloat()); clipToOutline = true }
            // Title shown behind the poster in case there's no image.
            frame.addView(label(e.title, 13f, bold = true).apply { gravity = Gravity.CENTER; setPadding(dp(8), 0, dp(8), 0) }, FrameLayout.LayoutParams(MATCH, MATCH))
            frame.addView(ImageView(c).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                Images.load(e.poster, this)
            }, FrameLayout.LayoutParams(MATCH, MATCH))
            // Progress bar
            if (e.progress > 0.02f) {
                frame.addView(View(c).apply { setBackgroundColor(0xFFE94560.toInt()) },
                    FrameLayout.LayoutParams((w * e.progress.coerceAtMost(1f)).toInt(), dp(4), Gravity.BOTTOM or Gravity.START))
            }
            // Platform icon, bottom-right
            if (site != null) {
                frame.addView(siteIcon(site, 28), FrameLayout.LayoutParams(dp(28), dp(28), Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(6), dp(10)) })
            }
            addView(frame, LinearLayout.LayoutParams(w, h))

            // A clear "Continue" badge on the poster, and the platform under the title.
            frame.addView(label("▶  " + tr("Continue"), 12f, bold = true, color = Color.BLACK).apply {
                setPadding(dp(8), dp(3), dp(8), dp(3)); background = rounded(0xFFFFC46B.toInt(), dp(99).toFloat())
            }, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.START).apply { setMargins(dp(6), dp(6), 0, 0) })
            addView(label(e.title, 13f, color = homeP.text).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0) })
            addView(label(tr("On %1\$s", e.platform), 12f, color = homeP.muted).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            contentDescription = tr("Continue %1\$s on %2\$s", e.title, e.platform)
            setOnClickListener { open(e.resumeUrl, site?.desktop ?: true) }
        }
    }

    private fun liveTvTile(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = rounded(0xFFE94560.toInt(), dp(14).toFloat())
        addView(ImageView(context).apply { setImageResource(R.drawable.ic_tv) }, LinearLayout.LayoutParams(dp(40), dp(40)))
        addView(label(tr("Live TV"), 13f, bold = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })
        setOnClickListener { showTv() }
    }

    private fun saverTile(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF1F4E79.toInt(), 0xFF6A3D7C.toInt())).apply { cornerRadius = dp(14).toFloat() }
        addView(ImageView(context).apply { setImageResource(app.layby.R.drawable.ms_landscape) }, LinearLayout.LayoutParams(dp(40), dp(40)))
        addView(label(tr("Screensaver"), 13f, bold = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })
        setOnClickListener { showSaver() }
    }

    // ---------- sport ----------

    private fun matchCard(m: Match, f: Follow): View {
        val local = m.kickoff.atZone(ZoneId.systemDefault())
        val day = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(local)
        val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(local)
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(f.color, dp(14).toFloat())
            setPadding(dp(16), dp(12), dp(16), dp(12))
            val who = if (f.teamId == null) f.name.uppercase() else tr("NEXT %1\$s GAME", f.name.uppercase())
            addView(label(if (m.isLive()) tr("● LIVE NOW · %1\$s · %2\$s", f.name.uppercase(), m.competition) else "$who · ${m.competition}", 12f, color = 0xCCFFFFFF.toInt()))
            addView(label(m.title, 22f, bold = true))
            addView(label("$day · $time", 15f, color = 0xEEFFFFFF.toInt()))
        }
    }

    /** Formula 1 weekend: next session up front; tap to see every session. */
    private fun f1Card(w: F1Weekend, f: Follow): View {
        val cur = w.current() ?: return View(context)
        val zone = ZoneId.systemDefault()
        val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
        val timeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        fun whenText(s: F1Session) = s.start.atZone(zone).let { "${dayFmt.format(it)} · ${timeFmt.format(it)}" }
        val live = cur.isLive()
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(f.color, dp(14).toFloat())
            setPadding(dp(16), dp(12), dp(16), dp(12))
            val head = if (f.name == "Formula 1") tr("FORMULA 1") else tr("FORMULA 1 · %1\$s", f.name.uppercase())
            addView(label(if (live) tr("● LIVE NOW · %1\$s · %2\$s", head, w.race) else "$head · ${w.race}", 12f, color = 0xCCFFFFFF.toInt()))
            addView(label(if (live) tr("%1\$s on now", cur.name) else tr("Next: %1\$s", cur.name), 22f, bold = true))
            addView(label(whenText(cur) + (if (w.circuit.isNotBlank()) "  —  ${w.circuit}" else ""), 15f, color = 0xEEFFFFFF.toInt()))
            if (f.key in expanded) {
                w.sessions.forEach { s ->
                    val mark = when { s.isLive() -> "●  "; s.isOver() -> "✓  "; else -> "    " }
                    addView(label("$mark${whenText(s)}   ${s.name}", 15f, bold = s == cur,
                        color = if (s.isOver()) 0x88FFFFFF.toInt() else Color.WHITE).apply { setPadding(0, dp(3), 0, 0) })
                }
            } else addView(label(tr("Tap for every session"), 12f, color = 0xCCFFFFFF.toInt()))
            setOnClickListener { if (!expanded.remove(f.key)) expanded += f.key; rebuildHome() }
        }
    }

    // ---------- Spotify lyrics & books ----------

    /** Spotify with karaoke lyrics: Spotify plays, this screen follows the song. */
    private fun spotifyTile(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = rounded(0xFF1DB954.toInt(), dp(14).toFloat())
        addView(ImageView(context).apply { setImageResource(app.layby.R.drawable.ms_lyrics); setColorFilter(Color.BLACK) }, LinearLayout.LayoutParams(dp(40), dp(40)))
        addView(label(tr("Music · Lyrics"), 13f, bold = true, color = Color.BLACK).apply {
            gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0)
        })
        setOnClickListener { showLyrics() }
    }

    fun showLyrics() {
        if (sectionOff("b:spotify")) { showHome(); return } // turned off in Sections
        lyrics.allowSpotifyApp(!sectionOff("x:phone"))
        lastOwn = null // something new takes over the players
        Stats.track(context, "feature_open", mapOf("feature" to "spotify"))
        exitFullscreen()
        hideMirror()
        hideSaver(); hidePause()
        hideBooks(pause = true)
        hideRadio(pause = true)
        hideVideos()
        hideMedia()
        hideShip()
        hideGames()
        web.evaluateJavascript(Js.PAUSE_ALL, null)
        hideTv()
        home.visibility = GONE; guardDriving() // driving in Home mode: the driving screen covers it at once
        ambient.visibility = GONE
        lyrics.visibility = VISIBLE
        lyrics.start()
    }

    private fun hideLyrics() {
        if (lyrics.visibility != VISIBLE) return
        lyrics.stop()
        lyrics.visibility = GONE
    }

    /** Free audiobooks with the book's text and pictures. */
    private fun booksTile(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = rounded(0xFF8A5A2B.toInt(), dp(14).toFloat())
        addView(ImageView(context).apply { setImageResource(app.layby.R.drawable.ms_book) }, LinearLayout.LayoutParams(dp(40), dp(40)))
        addView(label(tr("Books"), 13f, bold = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })
        setOnClickListener { showBooks() }
    }

    /** The videos saved on the phone. */
    private fun videosTile(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = rounded(0xFF00695C.toInt(), dp(14).toFloat())
        addView(ImageView(context).apply { setImageResource(app.layby.R.drawable.ms_video) }, LinearLayout.LayoutParams(dp(40), dp(40)))
        addView(label(tr("Phone videos"), 13f, bold = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })
        setOnClickListener { showVideos() }
    }

    /** Spaceship mode: a just-for-fun cockpit of the phone's sensors and the car's speed. */
    private fun shipTile(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF0B1E3A.toInt(), 0xFF5A1050.toInt())).apply { cornerRadius = dp(14).toFloat() }
        addView(ImageView(context).apply { setImageResource(app.layby.R.drawable.ms_rocket) }, LinearLayout.LayoutParams(dp(40), dp(40)))
        addView(label(tr("Spaceship mode"), 13f, bold = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })
        setOnClickListener { showShip() }
    }

    /** Games: played on the car screen with the phone as the controller (parked only). */
    private fun gamesTile(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF1F3FA8.toInt(), 0xFFE94560.toInt())).apply { cornerRadius = dp(14).toFloat() }
        addView(ImageView(context).apply { setImageResource(app.layby.R.drawable.ms_games) }, LinearLayout.LayoutParams(dp(40), dp(40)))
        addView(label(tr("Games"), 13f, bold = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })
        setOnClickListener { showGames() }
    }

    /** The retro console, straight from its own home tile (it isn't in the Games list any more). */
    fun showRetro() {
        if (sectionOff("b:retro")) { showHome(); return } // turned off in Sections
        if (isDriving) return
        showGames(force = true)
        Games.byId("retro")?.let { g -> post { games.play(g) } }
    }

    /** A switch changed in Sections on the phone: the home shows it at once, and a part turned off closes. */
    fun refreshSections() {
        refreshSideButton()
        driveMusic.setLyricsAllowed(!sectionOff("b:spotify"))
        refreshModeSwitches()
        val open = listOf(tv to "b:tv", radio to "b:radio", lyrics to "b:spotify", books to "b:books", videos to "b:videos", media to "b:media",
            ship to "b:spaceship", saver to "b:saver", pause to "b:pause", mirror to "b:remoteplay")
        val game = GameInput.current
        val gameKey = if (game?.mode == Game.RETRO) "b:retro" else "b:games"
        // the web page stays loaded under the other screens: a service's page is "open" only when nothing covers it
        if (sectionOff("x:streaming")) { find = null; findPick = null } // a search belongs to Streaming
        val pageOff = streamingPageOff()
        if (pageOff) web.evaluateJavascript(Js.PAUSE_ALL, null)
        val pageShown = pageOff && listOf(games, ship, media, videos, books, radio, lyrics, saver, pause, mirror, tv, home).none { it.visibility == VISIBLE }
        if (sectionOff("b:books")) books.pause() // an audiobook stops with its section
        if (sectionOff("b:radio")) radio.pause()
        if ((Listen.current?.id?.startsWith(Listen.PODCAST) == true && sectionOff("b:podcasts")) ||
            (Listen.current?.id?.startsWith(Listen.MUSIC) == true && sectionOff("b:music"))) Listen.pause()
        if (sectionOff("b:videos")) videos.pause()
        if (sectionOff("b:media")) media.pause()
        // play/pause and the media card no longer pick up something whose section is off
        if ((lastOwn == "books" && sectionOff("b:books")) || (lastOwn == "radio" && sectionOff("b:radio")) || (lastOwn == "listen" && !Listen.isOn) || (lastOwn == "videos" && sectionOff("b:videos")) || (lastOwn == "media" && sectionOff("b:media"))) lastOwn = null
        lyrics.allowSpotifyApp(!sectionOff("x:phone"))
        val closing = open.any { (v, k) -> v.visibility == VISIBLE && sectionOff(k) } ||
            (games.visibility == VISIBLE && sectionOff(gameKey)) || pageShown
        if (closing) showHome() else if (home.visibility == VISIBLE) rebuildHome()
    }

    /** A streaming service's page is loaded while Streaming is turned off in Sections. */
    private fun streamingPageOff() = sectionOff("x:streaming") && web.url?.let { Sites.forUrl(context, it) != null } == true

    /** Is this part of Layby turned off in Sections on the phone? */
    private fun sectionOff(key: String) = !Tiles.on(context, key)

    /** [force]: opens it even with Games turned off, for the retro console and "thank-you" messages, which use its screen. */
    fun showGames(force: Boolean = false) {
        if (isDriving) return
        if (!force && sectionOff("b:games")) { showHome(); return } // turned off in Sections
        Stats.track(context, "feature_open", mapOf("feature" to "games"))
        exitFullscreen()
        hideMirror()
        hideSaver(); hidePause()
        hideLyrics()
        hideBooks(pause = true)
        hideRadio(pause = true)
        hideVideos()
        hideMedia()
        hideShip()
        web.evaluateJavascript(Js.PAUSE_ALL, null)
        hideTv()
        home.visibility = GONE
        ambient.visibility = GONE
        games.clearLock()
        games.visibility = VISIBLE
    }

    private fun hideGames() {
        if (games.visibility != VISIBLE) return
        games.stopGame()
        games.visibility = GONE
    }

    fun showShip() {
        if (sectionOff("b:spaceship")) { showHome(); return } // turned off in Sections
        if (!isDriving && !Premium.shipIncluded(context)) { // the drive view while moving is never locked
            showGames(force = true)
            games.showLocked(tr("Spaceship mode is a thank-you for supporting Layby: on your phone, open Layby › Help & settings › Layby Premium. The drive view while moving stays free."), tr("Cockpit"))
            return
        }
        Stats.track(context, "feature_open", mapOf("feature" to "spaceship", "driving" to isDriving))
        exitFullscreen()
        hideMirror()
        hideSaver(); hidePause()
        hideLyrics()
        hideBooks(pause = false) // an audiobook or a page's sound can carry on
        hideRadio(pause = false)
        hideVideos()
        hideMedia()
        hideGames()
        hideTv(keepSound = true)
        home.visibility = GONE
        ambient.visibility = GONE
        ship.visibility = VISIBLE
        ship.setActive(true)
        shipSwitch.visibility = VISIBLE; refreshModeSwitches()
        if (isDriving) setCover(false) // the drive view replaces the driving screen (as its own "Drive view" button does)
    }

    private fun hideShip() {
        if (ship.visibility != VISIBLE) return
        ship.setActive(false)
        ship.visibility = GONE
        shipSwitch.visibility = GONE
        if (isDriving) setCover(true) // leaving the drive view while moving: back to the driving screen
    }

    fun showVideos() {
        if (sectionOff("b:videos")) { showHome(); return } // turned off in Sections
        Stats.track(context, "feature_open", mapOf("feature" to "phone_videos"))
        exitFullscreen()
        hideShip()
        hideGames()
        hideMirror()
        hideSaver(); hidePause()
        hideLyrics()
        hideBooks(pause = true)
        hideRadio(pause = true)
        hideMedia()
        web.evaluateJavascript(Js.PAUSE_ALL, null)
        hideTv()
        home.visibility = GONE; guardDriving() // driving in Home mode: the driving screen covers it at once
        ambient.visibility = GONE
        videos.visibility = VISIBLE
        videos.start()
    }

    /** My media: your Plex, Jellyfin, Emby or Kodi library (Premium). */
    private fun mediaTile(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = rounded(0xFF5B2C83.toInt(), dp(14).toFloat())
        addView(label("🎬", 30f).apply { gravity = Gravity.CENTER })
        addView(label(tr("My media"), 13f, bold = true).apply { gravity = Gravity.CENTER; setPadding(0, dp(2), 0, 0) })
        setOnClickListener { showMedia() }
    }

    fun showMedia() {
        if (sectionOff("b:media")) { showHome(); return } // turned off in Sections
        if (!Premium.unlocked(context)) {
            showGames(force = true)
            games.showLocked(tr("My media (Plex, Jellyfin, Emby and Kodi on the car) is a thank-you for supporting Layby: on your phone, open Layby › Help & settings › Layby Premium."), tr("My media"))
            return
        }
        Stats.track(context, "feature_open", mapOf("feature" to "my_media"))
        exitFullscreen()
        hideShip()
        hideGames()
        hideMirror()
        hideSaver(); hidePause()
        hideLyrics()
        hideBooks(pause = true)
        hideRadio(pause = true)
        hideVideos()
        web.evaluateJavascript(Js.PAUSE_ALL, null)
        hideTv()
        home.visibility = GONE; guardDriving() // driving in Home mode: the driving screen covers it at once
        ambient.visibility = GONE
        media.visibility = VISIBLE
        media.start()
    }

    /** Leaving My media: video stops, music keeps playing until you pause it. */
    private fun hideMedia() {
        if (media.visibility != VISIBLE) return
        media.leave()
        media.visibility = GONE
    }

    private fun hideVideos() {
        videos.pause()
        if (videos.visibility != VISIBLE) return
        videos.visibility = GONE
    }

    fun showBooks() {
        if (sectionOff("b:books")) { showHome(); return } // turned off in Sections
        hideRadio(pause = false)
        Stats.track(context, "feature_open", mapOf("feature" to "books"))
        exitFullscreen()
        hideShip()
        hideGames()
        hideMirror()
        hideSaver(); hidePause()
        hideLyrics()
        hideVideos()
        hideMedia()
        web.evaluateJavascript(Js.PAUSE_ALL, null)
        hideTv()
        home.visibility = GONE; guardDriving() // driving in Home mode: the driving screen covers it at once
        ambient.visibility = GONE
        books.visibility = VISIBLE
        books.start()
    }

    /** Internet radio (parked: the station lists). The sound itself carries on while driving, like music. */
    /** The Listen panel: radio, and from 5.0 podcasts and your music. [tab] opens one of those directly. */
    fun showRadio(tab: String? = null) {
        // Each part follows its own switch in Sections: Podcasts or My music work with the Radio turned off.
        val need = when (tab) { "podcasts" -> "b:podcasts"; "music" -> "b:music"; else -> "b:radio" }
        if (sectionOff(need)) { showHome(); return }
        if (isDriving) { showHome(); return } // choosing a station is for when you're parked; the driving screen has a Radio button
        exitFullscreen()
        hideShip()
        hideGames()
        hideMirror()
        hideSaver(); hidePause()
        hideLyrics()
        hideVideos()
        hideMedia()
        hideBooks(pause = false)
        hideTv()
        home.visibility = GONE
        ambient.visibility = GONE
        radio.visibility = VISIBLE
        radio.start()
        tab?.let { radio.showTab(it) }
    }

    private fun hideRadio(pause: Boolean) {
        if (pause) radio.panelPause() // the radio and a podcast or song alike
        if (radio.visibility != VISIBLE) return
        radio.stop()
        radio.visibility = GONE
    }

    /** A station picked on the phone, or the driving screen's Radio button: plays without opening the lists, so also while driving. */
    fun playRadio(s: Radio.Station?, from: List<Radio.Station> = emptyList()): String? {
        if (sectionOff("b:radio")) return tr("Turned off in Sections")
        web.evaluateJavascript(Js.PAUSE_ALL, null)
        books.pause(); videos.pause(); media.pause()
        if (tv.visibility == VISIBLE) { hideTv(); if (radio.visibility != VISIBLE) showHome() } // Live TV closes: the radio takes over the sound and the car's buttons
        if (s == null) radio.playLast() else radio.play(s, from)
        lastOwn = "radio"
        if (radio.visibility != VISIBLE && home.visibility == VISIBLE) updateHomeNow()
        return null
    }

    private fun hideBooks(pause: Boolean) {
        if (pause) books.pause()
        if (books.visibility != VISIBLE) return
        books.stop()
        books.visibility = GONE
    }

    /** Aerial videos, day or night by the clock. Tap anywhere to come back. */
    fun showSaver() {
        post { applySplit() }
        if (sectionOff("b:saver")) { showHome(); return } // turned off in Sections
        if (isDriving) { showHome(); return } // moving pictures are for when you're parked
        Stats.track(context, "feature_open", mapOf("feature" to "screensaver"))
        // 6.0: a YouTube video, live or channel chosen as the screensaver plays in the web player (parked, like any video).
        SaverLibrary.pinnedYouTube(context)?.let { open(it, false); return }
        exitFullscreen()
        hideMirror() // don't keep sharing the phone's screen unseen underneath
        hideLyrics()
        hideBooks(pause = false) // the screensaver is silent; the reading can go on
        hidePause()
        hideRadio(pause = false)
        hideVideos()
        hideMedia()
        hideShip()
        hideGames()
        web.evaluateJavascript(Js.PAUSE_ALL, null)
        hideTv()
        home.visibility = GONE
        ambient.visibility = GONE // stop drawing the home background underneath
        saver.visibility = VISIBLE
        saver.start()
    }

    /** The break (5.0): timer, charging in EV mode, ambience, photos. Parked only; the timer and ambience go on after. */
    fun showPause() {
        if (sectionOff("b:pause")) { showHome(); return }
        if (isDriving) { showHome(); return }
        Stats.track(context, "feature_open", mapOf("feature" to "break"))
        exitFullscreen()
        hideMirror()
        hideLyrics()
        hideBooks(pause = false)
        hideRadio(pause = false)
        hideVideos()
        hideMedia()
        hideShip()
        hideGames()
        hideSaver()
        web.evaluateJavascript(Js.PAUSE_ALL, null)
        hideTv()
        home.visibility = GONE
        ambient.visibility = GONE
        pause.visibility = VISIBLE
        pause.start()
    }

    private fun hidePause() {
        if (pause.visibility != VISIBLE) return
        pause.stop()
        pause.visibility = GONE
    }

    /** The break timer ran out: the break screen says so. */
    fun pauseOver() { if (pause.visibility == VISIBLE) pause.overNow() }

    /** A podcast started from the break screen: the car's buttons and the driving screen control it. */
    fun listenStarted() { lastOwn = "listen"; books.pause(); videos.pause(); media.pause() }

    private fun hideSaver() {
        post { applySplit() }
        if (saver.visibility != VISIBLE) return
        saver.stop()
        saver.visibility = GONE
    }

    /** Phone screen: shows the phone's screen here, so the car display works as the monitor. */
    private fun mirrorTile(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = rounded(0xFF00439C.toInt(), dp(14).toFloat())
        setPadding(dp(6), dp(8), dp(6), dp(6))
        addView(ImageView(context).apply { setImageResource(app.layby.R.drawable.ms_screen) }, LinearLayout.LayoutParams(dp(40), dp(40)))
        addView(label(tr("Phone screen"), 13f, bold = true).apply {
            gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0)
        })
        setOnClickListener { showMirror() }
    }

    private fun buildMirror() {
        val tex = android.view.TextureView(context)
        tex.surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
            var s: android.view.Surface? = null
            override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                s = android.view.Surface(st); Mirror.setSurface(s, w, h, resources.displayMetrics.densityDpi)
            }
            override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                Mirror.setSurface(s, w, h, resources.displayMetrics.densityDpi)
            }
            override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
                Mirror.setSurface(null, 0, 0, 0); s?.release(); s = null; return true
            }
            override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
        }
        mirror.addView(tex, FrameLayout.LayoutParams(MATCH, MATCH))
        mirrorHint.apply {
            setTextColor(Color.WHITE); textSize = 18f; gravity = Gravity.CENTER
            setPadding(dp(40), 0, dp(40), 0); setBackgroundColor(0xEE0B0F1A.toInt())
        }
        mirror.addView(mirrorHint, FrameLayout.LayoutParams(MATCH, MATCH))
        // The hint follows mirroring through mirrorListener, registered while this screen is attached.
    }

    private val mirrorListener: (Boolean) -> Unit = { updateMirrorHint() }

    override fun onDetachedFromWindow() {
        removeCallbacks(signInWatch)
        removeCallbacks(turnTick)
        removeCallbacks(homeNowTick)
        Night.listeners.remove(nightListener)
        Mirror.listeners.remove(mirrorListener)
        // The car screen is closing (unplugged): nothing may keep playing or running unseen on the phone.
        try { web.evaluateJavascript(Js.PAUSE_ALL, null); web.onPause() } catch (_: Exception) {}
        try { tv.leave() } catch (_: Exception) {}
        hideMirror(); hideSaver(); hidePause(); hideGames(); hideShip()
        if (WatchStore.onChange === watchListener) WatchStore.onChange = null
        // Free the audiobook player and stop following Spotify.
        books.release()
        radio.release()
        videos.release()
        media.release()
        lyrics.stop()
        super.onDetachedFromWindow()
    }

    private val nightListener: () -> Unit = { post { night = null; setNight(Night.isNight(context)) } }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        Night.listeners.add(nightListener)
        removeCallbacks(signInWatch); postDelayed(signInWatch, 3000)
        removeCallbacks(turnTick); post(turnTick)
        if (mirrorListener !in Mirror.listeners) Mirror.listeners.add(mirrorListener)
        web.onResume()
        if (lyrics.visibility == VISIBLE) lyrics.start()
        // A reconnect while moving sets the driving cover before the screen is attached, when the music bar and
        // the clock can't start yet: start them now that they are (children attach after this view, hence post).
        post { if (isAttachedToWindow && cover.visibility == VISIBLE) setCover(true) }
        // A link shared from the phone before Layby was on the car.
        if (!isDriving) CarController.pendingLink?.let { (u, d) -> CarController.pendingLink = null; post { open(u, d) } }
        // Simple controls: something picked in the car's menus before this screen existed.
        CarController.pendingUi?.let { a -> CarController.pendingUi = null; post { a(this) } }
    }

    private fun updateMirrorHint() {
        mirrorHint.setOnClickListener(null); mirrorHint.isClickable = false
        if (Mirror.isRunning && !Mirror.locked) { mirrorHint.visibility = GONE; return }
        mirrorHint.visibility = VISIBLE
        if (Mirror.isRunning) { mirrorHint.text = tr("Your phone is locked. Unlock it and the picture comes back here."); return }
        if (Mirror.failed && !Mirror.isRunning) {
            mirrorHint.text = tr("Screen sharing couldn't start on this phone.\n\nTap here to try again.")
            mirrorHint.setOnClickListener { Mirror.start(context.applicationContext, Mirror.lastApp) }
            return
        }
        if (Mirror.endedAt > 0 && System.currentTimeMillis() - Mirror.endedAt < 30 * 60_000L) {
            mirrorHint.text = tr("Screen sharing stopped (the phone locked).\n\nTap here to share it again, then tap \"Start\" on the phone.")
            mirrorHint.setOnClickListener { Mirror.start(context.applicationContext, Mirror.lastApp) }
            return
        }
        mirrorHint.text = tr("Look at your phone: tap \"Start\" to share the screen (one app or the entire screen).\n\n") +
            tr("Then open the app you want on the phone, for example a game-streaming app with a Bluetooth controller.\n\n") +
            tr("Nothing on the phone? Open Layby on the phone and tap \"Phone screen on the car\".")
    }

    /** A phone app the user put on the car screen: opens it on the phone and shows the phone screen here. */
    private fun phoneAppTile(a: PhoneApps.App): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = rounded(0xFF1C1C26.toInt(), dp(14).toFloat())
        setPadding(dp(6), dp(8), dp(6), dp(6))
        addView(ImageView(context).apply { setImageDrawable(a.icon) }, LinearLayout.LayoutParams(dp(44), dp(44)))
        addView(label(a.label, 13f, bold = true).apply {
            gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0)
        })
        setOnClickListener { showMirror(a.pkg) }
    }

    fun showMirror(openApp: String? = null) {
        post { applySplit() }
        if (sectionOff(if (openApp == null) "b:remoteplay" else "a:$openApp")) { showHome(); return } // turned off in Sections
        Stats.track(context, "feature_open", mapOf("feature" to "phone_screen"))
        exitFullscreen()
        hideSaver(); hidePause()
        hideLyrics()
        hideBooks(pause = true)
        hideRadio(pause = true)
        hideVideos()
        hideMedia()
        hideShip()
        hideGames()
        web.evaluateJavascript(Js.PAUSE_ALL, null)
        hideTv()
        home.visibility = GONE; guardDriving() // driving in Home mode: the driving screen covers it at once
        ambient.visibility = GONE
        mirror.visibility = VISIBLE
        updateMirrorHint()
        if (!Mirror.isRunning) Mirror.start(context.applicationContext, openApp)
        else if (openApp != null && !PhoneApps.launch(context.applicationContext, openApp))
            android.widget.Toast.makeText(context, tr("Open %1\$s on your phone", PhoneApps.info(context, openApp)?.label ?: tr("the app")), android.widget.Toast.LENGTH_LONG).show()
    }

    private fun hideMirror() {
        post { applySplit() }
        if (mirror.visibility != VISIBLE) return
        mirror.visibility = GONE
        Mirror.stop()
    }

    private fun appTile(s: Site): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = rounded(0xFF1C1C26.toInt(), dp(14).toFloat())
        setPadding(dp(6), dp(8), dp(6), dp(6))
        addView(siteIcon(s, 44), LinearLayout.LayoutParams(dp(44), dp(44)))
        addView(label(s.name, 13f, bold = true).apply {
            gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(4), 0, 0)
        })
        setOnClickListener { open(s) }
    }

    /**
     * The service's own icon, fetched from its website the way a browser shows a bookmark icon.
     * Shows the coloured initials until (or if) the icon loads.
     */
    private fun siteIcon(s: Site, sizeDp: Int): View = FrameLayout(context).apply {
        background = rounded(s.color, dp(10).toFloat())
        clipToOutline = true
        addView(TextView(context).apply {
            text = s.badge; textSize = (sizeDp / 4).toFloat(); gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD); setTextColor(Color.WHITE)
        }, FrameLayout.LayoutParams(MATCH, MATCH))
        addView(ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            Images.load(Sites.iconUrl(s), this)
        }, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    // ---------- helpers ----------

    private fun sectionTitle(t: String) = label(t, 18f, bold = true, color = homeP.text).apply {
        setPadding(dp(6), dp(18), 0, dp(6))
    }

    private fun label(t: String, size: Float, bold: Boolean = false, color: Int = Color.WHITE) = TextView(context).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val BG = 0xFF101018.toInt()
        private const val SIDEBAR_DP = 76
        /** About 2 cm on most car screens: Android Auto's own home button can sit in the top-right corner. */
        private const val MODE_SWITCH_END_DP = 120
        private const val WEB_BAR_DP = 52
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}
