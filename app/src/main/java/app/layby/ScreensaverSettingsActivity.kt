package app.layby

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import app.layby.ScreensaverView.Phase

/** Choose which screensaver videos play, switch built-in ones off, and add your own. */
class ScreensaverSettingsActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var col: LinearLayout

    private val pickFiles = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) askTime("When should these play?") { time -> addFiles(uris, time) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Screensaver videos"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        col = ui.page()
        render()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun render() {
        col.removeAllViews()
        val u = ui

        val top = u.card()
        u.addRow(top, u.row(u.icon(res = app.layby.R.drawable.ms_play, bg = 0xFF1F4E79.toInt()), "Play the screensaver", "Day, sunset or night videos by the clock",
            { startActivity(Intent(this, ScreensaverActivity::class.java)) }, u.chevron()))
        col.addView(top)

        // Your own videos
        val mine = SaverLibrary.mine(this)
        col.addView(u.section("Your videos"))
        val mc = u.card()
        mine.forEach { m ->
            val on = SaverLibrary.isOn(this, m.clip().id)
            u.addRow(mc, u.row(u.icon(emoji = if (m.uri.startsWith("content:")) "🎞" else "🌐"), m.title,
                SaverLibrary.timeLabel(m.time) + if (m.uri.startsWith("content:")) " · on this phone" else " · web link",
                { askTime("When should “${m.title}” play?") { t -> SaverLibrary.setTime(this, m.id, t); render() } },
                toggle(listOf(m.clip().id), on),
                u.pill("✕", PhoneUi.RED) { confirmRemove(m) }).apply { alpha = if (on) 1f else 0.55f })
        }
        u.addRow(mc, u.row(u.icon(res = app.layby.R.drawable.ms_add), "Add videos from this phone", "Pick video files, e.g. your own drone or travel clips",
            { pickFiles.launch(arrayOf("video/*")) }, u.chevron()))
        u.addRow(mc, u.row(u.icon(res = app.layby.R.drawable.ms_link), "Add a video link", "A direct link to an .mp4 or .m3u8 video", { addLink() }, u.chevron()))
        col.addView(mc)
        col.addView(u.note("Tap one of your videos to change when it plays. Files stay on your phone; if you delete or move one, it's skipped."))

        // Built-in videos, by time of day
        for (p in Phase.values()) {
            val clips = SaverLibrary.builtIn(p)
            val ids = clips.map { it.id }
            val onCount = clips.count { SaverLibrary.isOn(this, it.id) }
            col.addView(u.section("${SaverLibrary.phaseLabel(p)} · $onCount of ${clips.size} on"))
            val c = u.card()
            u.addRow(c, u.row(null, if (onCount == clips.size) "Switch all off" else "Switch all on", null, {
                SaverLibrary.setOn(this, ids, onCount != clips.size); render()
            }))
            clips.forEach { clip ->
                val on = SaverLibrary.isOn(this, clip.id)
                u.addRow(c, u.row(null, clip.title, null, { SaverLibrary.setOn(this, listOf(clip.id), !on); render() },
                    toggle(listOf(clip.id), on)).apply { alpha = if (on) 1f else 0.55f })
            }
            col.addView(c)
        }
        col.addView(u.note("Built-in videos are free-licence clips streamed from Mixkit. " +
            "If everything for a time of day is switched off, the screensaver plays your other videos instead."))
        col.addView(u.space(24))
    }

    private fun toggle(ids: List<String>, on: Boolean) =
        ui.pill(if (on) "On" else "Off", if (on) PhoneUi.GREEN else PhoneUi.MUTED, filled = on) {
            SaverLibrary.setOn(this, ids, !on); render()
        }

    private fun askTime(title: String, done: (String) -> Unit) {
        val labels = SaverLibrary.TIMES.map { it.second }.toTypedArray()
        AlertDialog.Builder(this).setTitle(title)
            .setItems(labels) { _, i -> done(SaverLibrary.TIMES[i].first) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun addFiles(uris: List<Uri>, time: String) {
        var added = 0
        for (uri in uris) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            SaverLibrary.add(this, displayName(uri), uri.toString(), time); added++
        }
        Toast.makeText(this, if (added == 1) "1 video added" else "$added videos added", Toast.LENGTH_SHORT).show()
        render()
    }

    private fun displayName(uri: Uri): String = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.substringBeforeLast('.') else null
        }
    } catch (_: Exception) { null } ?: "My video"

    private fun addLink() {
        val name = EditText(this).apply { hint = "Name (e.g. Alps at dawn)" }
        val url = EditText(this).apply { hint = "https://…/video.mp4" }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0)
            addView(name); addView(url)
        }
        AlertDialog.Builder(this).setTitle("Add a video link").setView(box)
            .setPositiveButton("Next") { _, _ ->
                var link = url.text.toString().trim()
                if (link.isEmpty()) return@setPositiveButton
                if (!link.startsWith("http://") && !link.startsWith("https://")) link = "https://$link"
                val n = name.text.toString().trim().ifEmpty { Uri.parse(link).lastPathSegment?.substringBeforeLast('.') ?: "My video" }
                askTime("When should it play?") { t -> SaverLibrary.add(this, n, link, t); render() }
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun confirmRemove(m: SaverLibrary.Mine) {
        AlertDialog.Builder(this).setTitle("Remove “${m.title}”?")
            .setMessage("It's removed from the screensaver only. The file itself is not deleted.")
            .setPositiveButton("Remove") { _, _ ->
                SaverLibrary.remove(this, m.id)
                try { contentResolver.releasePersistableUriPermission(Uri.parse(m.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                render()
            }
            .setNegativeButton("Cancel", null).show()
    }
}
