package app.layby

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** Help & settings › Premium: what it is, the Ko-fi link and where to enter the code. */
class PremiumActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var page: LinearLayout
    private lateinit var code: EditText
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Layby Premium")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        page = ui.page()
        code = EditText(this).apply {
            hint = "LAYBY-XXXX-XXXX-XXXX"; isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setTextColor(PhoneUi.TEXT); setHintTextColor(PhoneUi.MUTED)
            background = ui.rounded(0xFF262935.toInt(), 10)
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
        }
        render()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private var kofi: android.webkit.WebView? = null

    /**
     * Ko-fi's own tip panel (amount, message, pay) inside the page, so a contribution doesn't leave Layby.
     * Payment pages that insist on a new window open in the phone's browser instead, so they always work.
     */
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private fun koFiPanel(): android.view.View {
        kofi?.let { (it.parent as? android.view.ViewGroup)?.removeView(it); return it }
        return android.webkit.WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.setSupportMultipleWindows(true)
            settings.javaScriptCanOpenWindowsAutomatically = true
            setBackgroundColor(0xFF15171F.toInt())
            webViewClient = object : android.webkit.WebViewClient() {
                override fun shouldOverrideUrlLoading(view: android.webkit.WebView, r: android.webkit.WebResourceRequest): Boolean {
                    val s = r.url.scheme
                    if (s == "http" || s == "https") return false
                    try { startActivity(Intent(Intent.ACTION_VIEW, r.url)) } catch (_: Exception) {}
                    return true
                }
            }
            webChromeClient = object : android.webkit.WebChromeClient() {
                override fun onCreateWindow(view: android.webkit.WebView, dialog: Boolean, gesture: Boolean, msg: android.os.Message): Boolean {
                    // A pop-up (PayPal, card check): catch its address and open it in the browser.
                    val probe = android.webkit.WebView(this@PremiumActivity)
                    probe.webViewClient = object : android.webkit.WebViewClient() {
                        override fun shouldOverrideUrlLoading(v: android.webkit.WebView, r: android.webkit.WebResourceRequest): Boolean {
                            try { startActivity(Intent(Intent.ACTION_VIEW, r.url)) } catch (_: Exception) {}
                            v.destroy(); return true
                        }
                        override fun onPageStarted(v: android.webkit.WebView, url: String?, f: android.graphics.Bitmap?) {
                            if (url.isNullOrEmpty() || url == "about:blank") return
                            v.stopLoading()
                            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
                            v.post { v.destroy() }
                        }
                    }
                    (msg.obj as android.webkit.WebView.WebViewTransport).webView = probe
                    msg.sendToTarget(); return true
                }
            }
            loadUrl(Premium.KOFI + "/?hidefeed=true&widget=true&embed=true&preview=true")
            kofi = this
        }
    }

    override fun onDestroy() { kofi?.destroy(); kofi = null; super.onDestroy() }

    private fun render() {
        page.removeAllViews()
        val u = ui
        val on = Premium.unlocked(this)
        page.addView(u.title(tr("Layby Premium"), tr("Layby is free and stays free. Games, Spaceship mode, and Spotify lyrics and music videos are a thank-you for any contribution, of any amount, which helps keep Layby going.")))
        val st = u.card()
        u.addRow(st, u.row(u.icon(res = R.drawable.ms_rocket, bg = if (on) PhoneUi.GREEN else 0xFF5A1050.toInt()),
            if (on) tr("Premium is on · thank you!") else tr("Premium is off"),
            if (on) tr("Games, Spaceship mode, lyrics and music videos are unlocked on this phone.")
            else tr("Without it: one free game a day. Spotify's player and the drive view while moving are always free, and phones that had Layby before keep Spaceship mode, lyrics and videos."), null))
        page.addView(st)
        if (!on) {
            if (intent.getBooleanExtra("thanks", false)) page.addView(u.note(tr("Thank you for using Layby! Pick any amount below and write your email in the message: your code will be sent there.")))
            page.addView(u.section(tr("1 · Contribute")))
            page.addView(koFiPanel(), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, u.dp(640)))
            page.addView(u.bigButton(tr("Open Ko-fi in the browser"), PhoneUi.ACCENT, filled = false) {
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Premium.KOFI))) } catch (_: Exception) {}
            })
            page.addView(u.note(tr("Any amount unlocks Premium: there is no set price. Important: write your email in the Ko-fi message, and your code will be sent there.")))
            page.addView(u.section(tr("2 · Enter your code")))
            val cc = u.card().apply { setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12)) }
            (code.parent as? android.view.ViewGroup)?.removeView(code)
            cc.addView(code)
            page.addView(cc)
            page.addView(u.space(8))
            page.addView(u.bigButton(tr("Activate")) {
                if (busy) return@bigButton
                if (code.text.isBlank()) { toast(tr("Enter the code first")); return@bigButton }
                busy = true; toast(tr("Checking…"))
                Premium.redeem(this, code.text.toString()) { ok, msg -> busy = false; toast(msg); if (ok) render() }
            })
            page.addView(u.note(tr("A code works on up to 3 of your phones. Layby sends only the code and an anonymous fingerprint of this phone.")))
        }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
}
