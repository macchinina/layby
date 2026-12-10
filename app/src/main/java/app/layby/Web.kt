package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient

/** Shared WebView setup for the phone and the car, so both use the same sign-ins (cookies). */
object WebSetup {
    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/%s Safari/537.36"
    /** Real Chrome on Android hides the phone model and exact version this way ("reduced" user agent). */
    private const val ANDROID_UA =
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/%s %sSafari/537.36"

    /**
     * Every page load starts here. The in-app browser adds "X-Requested-With: <our app>" to requests; Chrome
     * never does, and some sites' front doors turn that away (Paramount+: "403 / Error 54113"). Android's switch
     * to stop it doesn't work on every phone, so the first load also overrides it.
     */
    fun load(web: WebView, url: String) = web.loadUrl(url, mapOf("X-Requested-With" to "") + languageHeader())

    /**
     * When a language is picked in Help & settings (not "phone language"), websites are asked for it too, so
     * Prime Video, YouTube and the rest open in Layby's language even on a phone set to another one.
     */
    fun languageHeader(): Map<String, String> =
        if (L10n.picked && L10n.lang != "en") mapOf("Accept-Language" to "${L10n.lang},en;q=0.8")
        else if (L10n.picked) mapOf("Accept-Language" to "en,en-US;q=0.9")
        else phoneLanguages()

    /**
     * With "phone's language", sites are asked for the phone's own languages too (Prime Video started some
     * titles in English otherwise): e.g. "it-IT,it;q=0.9,en;q=0.7".
     */
    private fun phoneLanguages(): Map<String, String> {
        val locs = android.content.res.Resources.getSystem().configuration.locales
        val tags = LinkedHashSet<String>()
        for (i in 0 until locs.size()) { val l = locs[i]; tags += l.toLanguageTag(); tags += l.language }
        if (tags.isEmpty()) return emptyMap()
        val parts = tags.take(5).mapIndexed { i, t -> if (i == 0) t else "$t;q=${"%.1f".format(java.util.Locale.ROOT, maxOf(0.5, 0.9 - (i - 1) * 0.1))}" }
        return mapOf("Accept-Language" to parts.joinToString(","))
    }

    /**
     * Chrome lists its brands in client hints together with a "fake" brand whose spelling, version and order
     * change with each Chrome version (Chromium's GREASE rule). Copy that rule exactly, so we look like the
     * same Chrome version a site would expect (ours used to say "Not_A Brand" in the wrong order).
     */
    private fun chromeBrands(major: Int, full: String): List<androidx.webkit.UserAgentMetadata.BrandVersion> {
        fun brand(b: String, v: String, f: String) =
            androidx.webkit.UserAgentMetadata.BrandVersion.Builder().setBrand(b).setMajorVersion(v).setFullVersion(f).build()
        val chars = listOf(" ", "(", ":", "-", ".", "/", ")", ";", "=", "?", "_")
        val versions = listOf("8", "99", "24")
        val grease = brand("Not" + chars[major % chars.size] + "A" + chars[(major + 1) % chars.size] + "Brand",
            versions[major % versions.size], versions[major % versions.size] + ".0.0.0")
        val orders = listOf(intArrayOf(0, 1, 2), intArrayOf(0, 2, 1), intArrayOf(1, 0, 2), intArrayOf(1, 2, 0), intArrayOf(2, 0, 1), intArrayOf(2, 1, 0))
        val o = orders[major % orders.size]
        val out = arrayOfNulls<androidx.webkit.UserAgentMetadata.BrandVersion>(3)
        out[o[0]] = grease
        out[o[1]] = brand("Chromium", "$major", full)
        out[o[2]] = brand("Google Chrome", "$major", full)
        return out.map { it!! }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun configure(web: WebView, appContext: Context) {
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
        }
        // Don't announce "this is an app's built-in browser" (X-Requested-With header): some sites refuse logins then.
        try {
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST))
                androidx.webkit.WebSettingsCompat.setRequestedWithHeaderOriginAllowList(web.settings, emptySet())
        } catch (e: Throwable) {}
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.addJavascriptInterface(WatchBridge(appContext, web), "CarHubBridge")
    }

    /** Streaming sites block the in-app browser's default identity, so we look like normal Chrome. */
    fun setDesktop(web: WebView, desktop: Boolean) {
        val def = WebSettings.getDefaultUserAgent(web.context)
        val chrome = Regex("Chrome/([\\d.]+)").find(def)?.groupValues?.get(1) ?: "131.0.0.0"
        val major = chrome.substringBefore('.').toIntOrNull() ?: 131
        // Big screens (tablets, unfolded foldables) get the tablet version of sites, as in Chrome.
        val tablet = web.context.resources.configuration.smallestScreenWidthDp >= 600
        web.settings.userAgentString =
            if (desktop) DESKTOP_UA.format("$major.0.0.0")
            else ANDROID_UA.format("$major.0.0.0", if (tablet) "" else "Mobile ")
        web.settings.loadWithOverviewMode = desktop
        // The browser also describes itself in "client hints"; make them match, or sites like DAZN see two
        // different devices at once and reject the login.
        try {
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.USER_AGENT_METADATA)) {
                val meta = androidx.webkit.UserAgentMetadata.Builder()
                    .setBrandVersionList(chromeBrands(major, chrome))
                    .setFullVersion(chrome)
                    .setPlatform(if (desktop) "Windows" else "Android")
                    .setPlatformVersion(if (desktop) "15.0.0" else "15.0.0")
                    .setArchitecture(if (desktop) "x86" else "arm")
                    .setBitness(64)
                    .setMobile(!desktop && !tablet)
                    .setModel(if (desktop) "" else android.os.Build.MODEL)
                    .build()
                androidx.webkit.WebSettingsCompat.setUserAgentMetadata(web.settings, meta)
            }
        } catch (e: Throwable) {}
    }
}

/**
 * Every Layby page's client. Android can end the web engine behind all pages at once (low memory, or a crash
 * in the engine itself); a page without this handler then takes the whole app down with it. Here the dead page
 * is removed and freed, and [onGone] (given the address it had) can put a fresh one in its place.
 */
open class SafeWebClient(private val onGone: ((String?) -> Unit)? = null) : WebViewClient() {
    override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
        val url = try { view.url } catch (_: Exception) { null }
        try { Stats.track(view.context, "web_engine_gone", mapOf("crash" to detail.didCrash())) } catch (_: Exception) {}
        Perf.webGone++
        WebViews.dispose(view)
        try { onGone?.invoke(url) } catch (_: Exception) {}
        return true // handled: Layby keeps running
    }
}

/** Freeing pages for good (a car session that ended, a page whose engine died). */
object WebViews {
    fun dispose(w: WebView?) {
        if (w == null) return
        try { w.stopLoading() } catch (_: Exception) {}
        try { (w.parent as? android.view.ViewGroup)?.removeView(w) } catch (_: Exception) {}
        try { w.removeAllViews(); w.destroy() } catch (_: Exception) {}
    }
}

class CarHubWebClient(onGone: ((String?) -> Unit)? = null) : SafeWebClient(onGone) {
    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): android.webkit.WebResourceResponse? {
        if (!request.isForMainFrame && AdBlock.blocks(request.url.host)) return AdBlock.emptyResponse()
        return null
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        // Stay inside the app: block "open in the Netflix app", intent:// and store links.
        val scheme = request.url.scheme ?: return true
        if (scheme != "http" && scheme != "https") return true
        if (!request.isForMainFrame) return false
        // "Get our app" pages (Play Store, App Store) instead of the video: stay on the service's page.
        val host = request.url.host.orEmpty()
        val path = request.url.path.orEmpty()
        if ((host == "play.google.com" && path.startsWith("/store")) || host == "apps.apple.com" || host == "itunes.apple.com") {
            android.widget.Toast.makeText(view.context, tr("This service wants its own app here. Layby stays on the website."), android.widget.Toast.LENGTH_SHORT).show()
            return true
        }
        // Every new page, not only the first one, goes without the in-app-browser header (see WebSetup.load).
        // Redirects carry the headers of the page that started them; only plain links and GET forms are redone.
        if (!request.isRedirect && request.method.equals("GET", ignoreCase = true)) {
            val headers = HashMap<String, String>(request.requestHeaders)
            headers["X-Requested-With"] = ""
            headers.putAll(WebSetup.languageHeader())
            view.url?.let { headers["Referer"] = it }
            view.loadUrl(request.url.toString(), headers)
            return true
        }
        return false
    }

    override fun onPageFinished(view: WebView, url: String?) {
        view.evaluateJavascript(Js.WATCH_TRACKER, null)
        view.evaluateJavascript(Js.KEYBOARD_HOOK, null) // does nothing outside the car screen
        view.evaluateJavascript(Js.MEDIA_FOCUS, null)
        if (Site.baseHost(url.orEmpty()) == "netflix.com") view.evaluateJavascript(Js.NETFLIX_NOTE, null)
        val delay = Prefs.sp(view.context).getInt("audio_delay_ms", 0)
        if (delay > 0) view.evaluateJavascript(Js.audioDelay(delay), null)
        CookieManager.getInstance().flush()
    }
}

class CarHubChromeClient(
    private val onShow: ((View, WebChromeClient.CustomViewCallback) -> Unit)? = null,
    private val onHide: (() -> Unit)? = null,
) : WebChromeClient() {

    /** Allows protected (DRM) video — Netflix, Disney+, Prime, DAZN, Sky need this. */
    override fun onPermissionRequest(request: PermissionRequest) {
        val ok = request.resources.filter { it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID }
        if (ok.isNotEmpty()) request.grant(ok.toTypedArray()) else request.deny()
    }

    override fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback) {
        val show = onShow
        if (show != null) show(view, callback) else super.onShowCustomView(view, callback)
    }

    override fun onHideCustomView() {
        val hide = onHide
        if (hide != null) hide() else super.onHideCustomView()
    }
}

/** Receives "now playing" reports from the page (see Js.WATCH_TRACKER). Runs on a background thread. */
/** Car screen only: a page's text box was tapped, so open the car's keyboard (what you type goes into that box). */
object CarKeys {
    private var last = 0L

    @JavascriptInterface
    fun focused() {
        Net.main.post {
            val now = System.currentTimeMillis()
            if (now - last < 2000) return@post
            last = now
            CarController.openKeyboard?.invoke()
        }
    }
}

/**
 * What pages may tell Layby. Every page (and frame) can call these, so each input is checked: sizes, formats,
 * how often, and for "continue watching", that the report comes from the site actually open.
 */
class WatchBridge(private val appContext: Context, private val web: android.webkit.WebView? = null) {
    private var lastToast = 0L
    private var lastWatch = 0L

    /** The site part of an address ("netflix.com" for "www.netflix.com"), to compare a report with the open page. */
    private fun site(u: String?): String? {
        if (u == null) return null
        return try { android.net.Uri.parse(u).host?.lowercase()?.split('.')?.takeLast(2)?.joinToString(".") } catch (_: Exception) { null }
    }
    private fun httpOk(u: String) = u.length <= 2048 && (u.startsWith("https://") || u.startsWith("http://"))

    /** A page's video or sound with audio started or stopped (Js.MEDIA_FOCUS). */
    @JavascriptInterface
    fun media(playing: Boolean) { WebFocus.set(appContext, playing) }

    /** Netflix showed its "session expired" error (Js.NETFLIX_NOTE). */
    @JavascriptInterface
    fun netflixRefused(code: String) {
        if (!Regex("""^(M\d{4}-\d{1,5}|E\d{3})$""").matches(code)) return
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            val now = System.currentTimeMillis()
            if (now - lastToast < 60_000) return@post   // once a minute at most
            lastToast = now
            val msg = if (code.startsWith("M7111")) tr("Netflix doesn't allow playback inside apps like Layby. Try Reset sign-in in Your services; if it keeps happening, it's Netflix's restriction.")
                      else tr("Netflix doesn't play inside apps like Layby (%1\$s). To watch it on the car, add the Netflix app in “Phone apps on the car”: it plays through screen sharing.", code)
            android.widget.Toast.makeText(appContext, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    @JavascriptInterface
    fun watching(url: String, title: String, subtitle: String, art: String, position: Int, duration: Int) {
        if (!httpOk(url) || title.length > 300 || subtitle.length > 300 || (art.isNotEmpty() && !httpOk(art))) return
        if (position < 0 || duration < 0 || position > 1_000_000 || duration > 1_000_000) return
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            val now = System.currentTimeMillis()
            if (now - lastWatch < 2000) return@post
            // Only the site that is open may report what's playing (not an ad or another site in a frame).
            if (web != null && site(web.url) != site(url)) return@post
            lastWatch = now
            Net.io.execute { WatchStore.report(appContext, url, title, subtitle, art, position, duration) }
        }
    }
}

/**
 * Websites' sound takes audio focus like a normal media app, so Spotify or the radio pause instead of
 * playing over the video (feedback from testers). Released when the page's sound stops.
 */
object WebFocus {
    private var req: android.media.AudioFocusRequest? = null
    @Synchronized fun set(c: Context, playing: Boolean) {
        val am = c.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        if (android.os.Build.VERSION.SDK_INT < 26) {
            @Suppress("DEPRECATION")
            if (playing) am.requestAudioFocus(null, android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.AUDIOFOCUS_GAIN)
            else am.abandonAudioFocus(null)
            return
        }
        if (playing) {
            if (req != null) return
            val r = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MOVIE).build())
                .setOnAudioFocusChangeListener { }
                .build()
            if (am.requestAudioFocus(r) == android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED) req = r
        } else {
            req?.let { am.abandonAudioFocusRequest(it) }
            req = null
        }
    }
}
