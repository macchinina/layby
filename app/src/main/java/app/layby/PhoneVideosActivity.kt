package app.layby

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Size
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * 5.1: Phone videos on the phone. Asks for access to the videos right here (no detour through the set-up guide),
 * then lists them with their thumbnails; a tap plays one on the car screen, parked. On Android 14+ the user can give
 * access to only some videos and add more later.
 * Written for Layby (MIT).
 */
class PhoneVideosActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var page: LinearLayout
    private lateinit var list: LinearLayout
    private var query = ""
    private var asked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Phone videos")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        page = ui.page()
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        render()
        if (!VideosView.hasAccess(this)) ask()
    }

    override fun onResume() { super.onResume(); if (asked) render() }
    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun perms(): Array<String> =
        if (Build.VERSION.SDK_INT >= 34) arrayOf(VideosView.PERMISSION, "android.permission.READ_MEDIA_VISUAL_USER_SELECTED")
        else arrayOf(VideosView.PERMISSION)

    private fun ask() { asked = true; requestPermissions(perms(), REQ) }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (requestCode == REQ) render()
    }

    private val full get() = checkSelfPermission(VideosView.PERMISSION) == PackageManager.PERMISSION_GRANTED

    private fun render() {
        page.removeAllViews()
        if (!VideosView.hasAccess(this)) {
            page.addView(ui.note(tr("Layby needs access to the videos on this phone to play them on the car screen, parked. They never leave the phone.")))
            page.addView(ui.bigButton(tr("Allow access to videos")) { ask() }, ui.lp(14))
            // Asked before and refused: Android won't ask again, so open the app's settings.
            if (asked && !shouldShowRequestPermissionRationale(VideosView.PERMISSION)) {
                page.addView(ui.bigButton(tr("Open the app settings"), PhoneUi.BLUE, filled = false) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                }, ui.lp(10))
                page.addView(ui.note(tr("In Permissions › Photos and videos, choose Allow.")))
            }
            return
        }
        page.addView(EditText(this).apply {
            hint = tr("Search your videos")
            setSingleLine(); setText(query)
            setTextColor(PhoneUi.TEXT); setHintTextColor(PhoneUi.MUTED); textSize = 16f
            background = ui.rounded(PhoneUi.CARD, 14, PhoneUi.LINE)
            setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(e: android.text.Editable?) { query = e?.toString()?.trim().orEmpty(); load() }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }, ui.lp(8))
        if (!full && Build.VERSION.SDK_INT >= 34) {
            page.addView(ui.note(tr("You gave access to some videos only.")))
            page.addView(ui.bigButton(tr("Choose more videos"), PhoneUi.BLUE, filled = false) { ask() }, ui.lp(8))
        }
        page.addView(list, ui.lp(10))
        page.addView(ui.note(tr("Tap a video to play it on the car screen. Videos play only when parked.")))
        load()
    }

    private fun load() {
        val q = query
        val app = applicationContext
        Net.io.execute {
            val vids = try { VideosView.load(app, "new", q) } catch (_: Exception) { emptyList() }
            runOnUiThread { if (!isFinishing && q == query) show(vids) }
        }
    }

    private fun show(vids: List<VideosView.Video>) {
        list.removeAllViews()
        if (vids.isEmpty()) {
            list.addView(ui.note(if (query.isEmpty()) tr("No videos found on this phone.") else tr("No videos match “%1\$s”.", query)))
            return
        }
        val card = ui.card()
        vids.take(200).forEach { v ->
            val thumb = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = ui.rounded(0xFF262935.toInt(), 8, 0) ; clipToOutline = true }
            val frame = android.widget.FrameLayout(this).apply { addView(thumb, android.widget.FrameLayout.LayoutParams(ui.dp(96), ui.dp(54))) }
            ui.addRow(card, ui.row(frame, v.name, duration(v.durationMs), { play(v) }, ui.chevron()))
            val app = applicationContext
            Net.thumbs.execute {
                val bmp = if (Build.VERSION.SDK_INT < 29) null else try { app.contentResolver.loadThumbnail(v.uri, Size(224, 126), null) } catch (_: Exception) { null }
                if (bmp != null) runOnUiThread { thumb.setImageBitmap(bmp) }
            }
        }
        list.addView(card)
    }

    private fun play(v: VideosView.Video) {
        val car = CarController.ui
        val why = if (car == null) tr("Open Layby on the car screen first") else car.playVideoFromPhone(v.id)
        Toast.makeText(this, why ?: tr("Playing on the car"), Toast.LENGTH_SHORT).show()
    }

    private fun duration(ms: Long): String {
        if (ms <= 0) return ""
        val s = ms / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }

    companion object { private const val REQ = 4811 }
}
