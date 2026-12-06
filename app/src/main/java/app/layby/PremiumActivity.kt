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
            page.addView(u.section(tr("1 · Contribute")))
            page.addView(u.bigButton(tr("Support Layby on Ko-fi"), PhoneUi.ACCENT) {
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
