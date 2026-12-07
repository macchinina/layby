package app.layby

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** Help & settings › VPN for Layby: pick a provider, enter its proxy login, test, turn on. */
class VpnActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var page: LinearLayout
    private var providerId = "nordvpn"
    private var on = false
    private lateinit var server: EditText
    private lateinit var port: EditText
    private lateinit var user: EditText
    private lateinit var pass: EditText
    private var result: TextView? = null
    private var region = ""
    private var regionName = ""
    private var wgConf = ""

    private val pickFile = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        val text = try { contentResolver.openInputStream(uri)!!.use { it.bufferedReader().readText().take(20000) } } catch (e: Exception) { "" }
        Net.io.execute {
            val msg = try { WgTunnel.check(text); null } catch (e: Exception) { e.message }
            runOnUiThread {
                if (msg != null) toast(msg) else { wgConf = text; result = null; render() }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("VPN for Layby")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        page = ui.page()
        val cfg = Vpn.load(this)
        providerId = cfg.providerId; on = cfg.on
        region = cfg.region; regionName = cfg.regionName; wgConf = cfg.wgConf
        server = field(cfg.server, tr("Server address")); port = field(cfg.port.toString(), "Port", InputType.TYPE_CLASS_NUMBER)
        user = field(cfg.user, "Username"); pass = field(cfg.pass, "Password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        render()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun field(v: String, hint: String, type: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) = EditText(this).apply {
        setText(v); this.hint = hint; inputType = type; isSingleLine = true
        setTextColor(PhoneUi.TEXT); setHintTextColor(PhoneUi.MUTED)
        background = ui.rounded(0xFF262935.toInt(), 10)
        setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
    }

    private fun current() = Vpn.Config(on, providerId, server.text.toString().trim(), port.text.toString().toIntOrNull() ?: 0,
        user.text.toString().trim(), pass.text.toString(), region, regionName, wgConf)

    private fun chooseRegion() {
        toast(tr("Loading PIA locations…"))
        Net.io.execute {
            val list = try { WgTunnel.piaRegions() } catch (e: Exception) { runOnUiThread { toast(e.message ?: tr("Couldn't load the locations")) }; return@execute }
            runOnUiThread { if (isFinishing || isDestroyed) return@runOnUiThread
                androidx.appcompat.app.AlertDialog.Builder(this).setTitle(tr("PIA location"))
                    .setItems(list.map { it.second }.toTypedArray()) { _, i -> region = list[i].first; regionName = list[i].second; result = null; render() }
                    .setNegativeButton(tr("Cancel"), null).show()
            }
        }
    }

    private fun detach(v: View) { (v.parent as? android.view.ViewGroup)?.removeView(v) }

    private fun render() {
        page.removeAllViews()
        val u = ui
        val p = Vpn.provider(providerId) ?: Vpn.PROVIDERS[0]
        page.addView(u.title(tr("VPN for Layby"), tr("Only Layby's web pages and Live TV go through your VPN provider. The rest of the phone and Android Auto keep the normal connection.")))

        // On / off
        val sw = u.card()
        val active = Vpn.active != null
        u.addRow(sw, u.row(u.icon(res = R.drawable.ms_shield, bg = if (active) PhoneUi.GREEN else 0xFF455A64.toInt()), tr("Use VPN for Layby"),
            Vpn.summary(this), null,
            u.pill(if (on) tr("On") else tr("Off"), if (on) PhoneUi.GREEN else PhoneUi.MUTED, filled = on) {
                on = !on
                if (on && !current().complete) { on = false; toast(tr("Fill in the details first")) }
                else { Vpn.save(this, current()); render() }
            }))
        page.addView(sw)
        if (!Vpn.webSupported) page.addView(u.note(tr("⚠ This phone's Android System WebView is too old for this. Update \"Android System WebView\" from Google Play.")))

        // Provider
        page.addView(u.section(tr("Provider")))
        val pc = u.card()
        Vpn.PROVIDERS.forEach { pr ->
            val sel = pr.id == providerId
            u.addRow(pc, u.row(null, pr.name, if (sel) pr.help else null, {
                if (providerId != pr.id) {
                    providerId = pr.id
                    port.setText(pr.port.toString())
                    server.setText(pr.servers.firstOrNull()?.second ?: "")
                    result = null; render()
                }
            }, u.pill(if (sel) "✓" else " ", if (sel) PhoneUi.GREEN else PhoneUi.MUTED, filled = sel) {}))
        }
        page.addView(pc)

        when (p.kind) {
            Vpn.Kind.WG_PIA -> {
                page.addView(u.section(tr("Location")))
                val rc = u.card()
                u.addRow(rc, u.row(null, regionName.ifBlank { tr("Choose a location") }, tr("Where websites will think you are"), { chooseRegion() }, u.chevron()))
                page.addView(rc)
            }
            Vpn.Kind.WG_FILE -> {
                page.addView(u.section(tr("WireGuard file")))
                val fc = u.card()
                u.addRow(fc, u.row(u.icon(res = R.drawable.ms_folder), if (wgConf.isBlank()) tr("Choose a WireGuard file (.conf)") else tr("Server: %1\$s", WgTunnel.describe(wgConf)),
                    if (wgConf.isBlank()) tr("Download it from your VPN provider's website, then pick it here") else tr("Tap to choose another file"),
                    { pickFile.launch(arrayOf("*/*")) }, u.chevron()))
                page.addView(fc)
            }
            else -> {
        // Server
                page.addView(u.section(tr("Server")))
                val sc = u.card().apply { setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12)) }
                if (p.servers.isNotEmpty()) {
                    val chips = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    p.servers.forEach { (label, host) ->
                        val sel = server.text.toString() == host
                        chips.addView(u.pill(label, PhoneUi.BLUE, filled = sel) { server.setText(host); render() },
                            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = u.dp(6) })
                    }
                    sc.addView(chips)
                    sc.addView(u.text(tr("Or type another server of %1\$s:", p.name.substringBefore(" · ")), 13f, PhoneUi.MUTED).apply { setPadding(0, u.dp(4), 0, u.dp(6)) })
                }
                detach(server); detach(port)
                sc.addView(server)
                sc.addView(u.space(8)); sc.addView(port)
                page.addView(sc)
            }
        }

        // Login
        if (p.kind != Vpn.Kind.WG_FILE) {
        page.addView(u.section(tr("Login")))
        val lc = u.card().apply { setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12)) }
        user.hint = p.userHint
        detach(user); detach(pass)
        lc.addView(user); lc.addView(u.space(8)); lc.addView(pass)
        page.addView(lc)
        }
        page.addView(u.note(if (p.kind == Vpn.Kind.WG_PIA) tr("Your login is stored encrypted on this phone only, is never in the settings backup, and is sent only to PIA.")
            else tr("Your login and WireGuard file are stored encrypted on this phone only and are never in the settings backup.")))

        // Test + save
        page.addView(u.space(12))
        page.addView(u.bigButton(tr("Test connection"), PhoneUi.BLUE) { test() })
        page.addView(u.space(8))
        page.addView(u.bigButton(if (on) tr("Save") else tr("Save and turn on")) {
            if (!current().complete) { toast(tr("Fill in the details first")); return@bigButton }
            on = true; Vpn.save(this, current())
            toast(Vpn.problem ?: tr("VPN for Layby is on"))
            render()
        })
        result?.let { detach(it); page.addView(it) }
        page.addView(u.note(tr("If the VPN server can't be reached, Layby's pages won't load rather than going out over your normal connection. ") +
            tr("Some streaming services block VPN addresses, and many don't allow using a VPN to watch another country's catalogue: check their terms.")))
    }

    private fun test() {
        val cfg = current()
        val r = result ?: ui.text("", 14f).apply { setPadding(ui.dp(6), ui.dp(12), ui.dp(6), 0) }.also { result = it }
        r.text = tr("Testing…"); r.setTextColor(PhoneUi.MUTED)
        if (r.parent == null) page.addView(r, page.childCount - 1)
        Net.io.execute {
            val t = Vpn.test(cfg)
            runOnUiThread { r.text = (if (t.ok) "✓ " else "✗ ") + t.text; r.setTextColor(if (t.ok) PhoneUi.GREEN else PhoneUi.RED) }
        }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
}
