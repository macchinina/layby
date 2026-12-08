package app.layby

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/** My media on the phone: add your Plex account, Jellyfin, Emby or Kodi once; the car uses the same sign-in. */
class MediaServersActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var col: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("My media")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        val page = ui.page()
        page.addView(ui.note(tr("Your own media server on the car: continue watching, films, series and music, played in Layby's own player. ") +
            tr("Films and series play while parked; music also while driving. Layby keeps only the server address and a sign-in token on this phone, never your password (Kodi has no tokens, so its password stays on this phone).")))
        if (!Premium.unlocked(this)) page.addView(ui.bigButton(tr("My media is part of Layby Premium"), PhoneUi.BLUE, filled = false) {
            startActivity(Intent(this, PremiumActivity::class.java).putExtra("thanks", true))
        }, ui.lp(12))
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(col, ui.lp(8))
        render()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun render() {
        col.removeAllViews()
        val u = ui
        col.addView(u.section(tr("Your servers")))
        val card = u.card()
        val list = MediaServers.all(this)
        if (list.isEmpty()) u.addRow(card, u.row(u.icon(emoji = "🎬"), tr("No servers yet"), tr("Add your Plex, Jellyfin, Emby or Kodi below")))
        list.forEach { s ->
            u.addRow(card, u.row(u.icon(emoji = when (s.kind) { MediaServers.EMBY -> "🟢"; MediaServers.PLEX -> "🟠"; MediaServers.KODI -> "🔵"; else -> "🟣" }), s.name, "${s.kindName} · ${s.user} · ${s.url}", null,
                u.pill(tr("Remove"), PhoneUi.RED) { MediaServers.remove(this, s.id); render() }))
        }
        col.addView(card)
        col.addView(u.space(12))
        col.addView(u.bigButton(tr("Add Plex account"), 0xFFE5A00D.toInt()) { addPlex() })
        col.addView(u.space(8))
        col.addView(u.bigButton(tr("Add Jellyfin server")) { add(MediaServers.JELLYFIN) })
        col.addView(u.space(8))
        col.addView(u.bigButton(tr("Add Emby server"), PhoneUi.BLUE) { add(MediaServers.EMBY) })
        col.addView(u.space(8))
        col.addView(u.bigButton(tr("Add Kodi"), 0xFF17B2E7.toInt()) { addKodi() })
        col.addView(u.note(tr("The phone must be able to reach the server: at home on the same Wi-Fi, or anywhere with a public address or a VPN (Plex can also relay). For Kodi, turn on Settings › Services › Control › Allow remote control via HTTP.")))
        col.addView(u.space(24))
    }

    private fun add(kind: String) {
        val addr = EditText(this).apply { hint = tr("Server address (e.g. 192.168.1.20:8096)"); inputType = InputType.TYPE_TEXT_VARIATION_URI; setSingleLine() }
        val user = EditText(this).apply { hint = tr("Username"); setSingleLine() }
        val pass = EditText(this).apply { hint = tr("Password"); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD; setSingleLine() }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0); addView(addr); addView(user); addView(pass) }
        AlertDialog.Builder(this).setTitle(if (kind == MediaServers.EMBY) tr("Sign in to Emby") else tr("Sign in to Jellyfin")).setView(box)
            .setPositiveButton(tr("Sign in")) { _, _ ->
                val a = addr.text.toString(); val n = user.text.toString().trim(); val p = pass.text.toString()
                if (a.isBlank() || n.isBlank()) { toast(tr("Enter the address and the username")); return@setPositiveButton }
                toast(tr("Signing in…"))
                Net.io.execute {
                    val res = try { Result.success(MediaServers.signIn(this, kind, a, n, p)) } catch (e: Exception) { Result.failure(e) }
                    runOnUiThread { if (isFinishing || isDestroyed) return@runOnUiThread;
                        res.onSuccess { toast(tr("Signed in to %1\$s", it.name)); render() }
                            .onFailure { AlertDialog.Builder(this).setTitle(tr("Couldn't sign in")).setMessage(it.message ?: "").setPositiveButton("OK", null).show() }
                    }
                }
            }
            .setNegativeButton(tr("Cancel"), null).show()
    }

    /** Plex: a short code to enter at plex.tv/link on any device; Layby never sees your Plex password. */
    private fun addPlex() {
        toast(tr("Asking Plex for a code…"))
        Net.io.execute {
            val pin = try { Plex.newPin(this) } catch (e: Exception) { runOnUiThread { if (isFinishing || isDestroyed) return@runOnUiThread; toast(e.message ?: tr("Couldn't reach Plex")) }; return@execute }
            runOnUiThread { if (isFinishing || isDestroyed) return@runOnUiThread;
                val stop = java.util.concurrent.atomic.AtomicBoolean(false)
                val msg = android.widget.TextView(this).apply {
                    text = pin.code; textSize = 40f; letterSpacing = 0.3f; gravity = android.view.Gravity.CENTER
                    setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD); setPadding(0, ui.dp(16), 0, ui.dp(8))
                }
                val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0)
                    addView(android.widget.TextView(this@MediaServersActivity).apply { text = tr("Go to plex.tv/link (on this phone or any computer), sign in to Plex and enter this code:") })
                    addView(msg)
                    addView(android.widget.TextView(this@MediaServersActivity).apply { text = tr("Layby connects by itself as soon as you've entered it.") }) }
                val dlg = AlertDialog.Builder(this).setTitle(tr("Link your Plex account")).setView(box)
                    .setPositiveButton(tr("Open plex.tv/link"), null)
                    .setNegativeButton(tr("Cancel")) { _, _ -> stop.set(true) }.create()
                dlg.setOnShowListener {
                    dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://plex.tv/link"))) } catch (e: Exception) {}
                    }
                }
                dlg.setOnDismissListener { stop.set(true) }
                dlg.show()
                // Its own thread: this waits up to 10 minutes, and Net.io's three threads are shared by the whole app.
                Thread({
                    val until = System.currentTimeMillis() + 10 * 60_000
                    while (!stop.get() && System.currentTimeMillis() < until) {
                        Thread.sleep(2500)
                        val token = try { Plex.checkPin(this, pin) } catch (e: Exception) { null } ?: continue
                        if (stop.getAndSet(true)) return@Thread
                        val res = try { Result.success(Plex.addServers(this, token)) } catch (e: Exception) { Result.failure(e) }
                        runOnUiThread { if (isFinishing || isDestroyed) return@runOnUiThread;
                            if (!isFinishing) dlg.dismiss()
                            res.onSuccess { if (it.isEmpty()) toast(tr("Signed in, but no Plex servers were found on this account")) else toast(tr("Added: %1\$s", it.joinToString { s -> s.name })); render() }
                                .onFailure { toast(it.message ?: tr("Couldn't reach Plex")) }
                        }
                        return@Thread
                    }
                }, "plex-pin").apply { isDaemon = true }.start()
            }
        }
    }

    private fun addKodi() {
        val addr = EditText(this).apply { hint = tr("Kodi address (e.g. 192.168.1.30:8080)"); inputType = InputType.TYPE_TEXT_VARIATION_URI; setSingleLine() }
        val user = EditText(this).apply { hint = tr("Username"); setText("kodi"); setSingleLine() }
        val pass = EditText(this).apply { hint = tr("Password (as set in Kodi)"); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD; setSingleLine() }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0); addView(addr); addView(user); addView(pass)
            addView(android.widget.TextView(this@MediaServersActivity).apply { text = tr("In Kodi: Settings › Services › Control › Allow remote control via HTTP. Kodi has no sign-in tokens, so this password is kept on this phone."); setPadding(0, ui.dp(8), 0, 0) }) }
        AlertDialog.Builder(this).setTitle(tr("Add Kodi")).setView(box)
            .setPositiveButton(tr("Add")) { _, _ ->
                val a = addr.text.toString(); if (a.isBlank()) { toast(tr("Enter the address and the username")); return@setPositiveButton }
                toast(tr("Signing in…"))
                Net.io.execute {
                    val res = try { Result.success(Kodi.add(this, a, user.text.toString().trim(), pass.text.toString())) } catch (e: Exception) { Result.failure(e) }
                    runOnUiThread { if (isFinishing || isDestroyed) return@runOnUiThread; res.onSuccess { toast(tr("Signed in to %1\$s", it.name)); render() }
                        .onFailure { AlertDialog.Builder(this).setTitle(tr("Couldn't sign in")).setMessage(it.message ?: "").setPositiveButton("OK", null).show() } }
                }
            }.setNegativeButton(tr("Cancel"), null).show()
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
}
