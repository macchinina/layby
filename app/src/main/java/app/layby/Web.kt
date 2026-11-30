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
        web.addJavascriptInterface(WatchBridge(appContext), "CarHubBridge")
    }

    /** Streaming sites block the in-app browser's default identity, so we look like normal Chrome. */
    fun setDesktop(web: WebView, desktop: Boolean) {
        val def = WebSettings.getDefaultUserAgent(web.context)
        val chrome = Regex("Chrome/([\\d.]+)").find(def)?.groupValues?.get(1) ?: "131.0.0.0"
        web.settings.userAgentString =
            if (desktop) DESKTOP_UA.format(chrome)
            else def.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+ "), "")
        web.settings.loadWithOverviewMode = desktop
        // The browser also describes itself in "client hints"; make them match, or sites like DAZN see two
        // different devices at once and reject the login.
        try {
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.USER_AGENT_METADATA)) {
                val major = chrome.substringBefore('.')
                fun brand(b: String, v: String, full: String) =
                    androidx.webkit.UserAgentMetadata.BrandVersion.Builder().setBrand(b).setMajorVersion(v).setFullVersion(full).build()
                val meta = androidx.webkit.UserAgentMetadata.Builder()
                    .setBrandVersionList(listOf(brand("Google Chrome", major, chrome), brand("Chromium", major, chrome), brand("Not_A Brand", "24", "24.0.0.0")))
                    .setFullVersion(chrome)
                    .setPlatform(if (desktop) "Windows" else "Android")
                    .setPlatformVersion(if (desktop) "15.0.0" else "15.0.0")
                    .setArchitecture(if (desktop) "x86" else "arm")
                    .setBitness(64)
                    .setMobile(!desktop)
                    .setModel(if (desktop) "" else android.os.Build.MODEL)
                    .build()
                androidx.webkit.WebSettingsCompat.setUserAgentMetadata(web.settings, meta)
            }
        } catch (e: Throwable) {}
    }
}

class CarHubWebClient : WebViewClient() {
    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): android.webkit.WebResourceResponse? {
        if (!request.isForMainFrame && AdBlock.blocks(request.url.host)) return AdBlock.emptyResponse()
        return null
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        // Stay inside the app: block "open in the Netflix app", intent:// and store links.
        val scheme = request.url.scheme ?: return true
        return scheme != "http" && scheme != "https"
    }

    override fun onPageFinished(view: WebView, url: String?) {
        view.evaluateJavascript(Js.WATCH_TRACKER, null)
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
class WatchBridge(private val appContext: Context) {
    @JavascriptInterface
    fun watching(url: String, title: String, subtitle: String, art: String, position: Int, duration: Int) {
        WatchStore.report(appContext, url, title, subtitle, art, position, duration)
    }
}
