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
        if (uris.isNotEmpty()) askTime(tr("When should these play?")) { time -> addFiles(uris, time) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Screensaver videos")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        col = ui.page()
        render()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun render() {
        col.removeAllViews()
        val u = ui

        // What plays, and starting it on the car (it doesn't play here on the phone).
        val top = u.card()
        val pin = SaverLibrary.pinnedClip(this)
        u.addRow(top, u.row(u.icon(res = app.layby.R.drawable.ms_play, bg = 0xFF1F4E79.toInt()), tr("Play on the car"),
            pin?.let { tr("Video: %1\$s", tr(it.title)) } ?: tr("A mix of videos by the time of day"),
            { playOnCar() }, u.chevron()))
        u.addRow(top, u.row(null, tr("Mix by the time of day"), tr("Day, sunset or night videos by the clock"), { SaverLibrary.pin(this, null); render() },
            u.pill(if (pin == null) "✓" else tr("Choose"), if (pin == null) PhoneUi.GREEN else PhoneUi.BLUE, filled = pin == null) { SaverLibrary.pin(this, null); render() }))
        col.addView(top)
        col.addView(u.note(tr("Tap a video below to play just that one.")))

        // Your own videos
        val mine = SaverLibrary.mine(this)
        col.addView(u.section(tr("Your videos")))
        val mc = u.card()
        mine.forEach { m ->
            val on = SaverLibrary.isOn(this, m.clip().id)
            u.addRow(mc, u.row(u.icon(emoji = if (SaverLibrary.pinned(this) == m.clip().id) "✅" else if (m.uri.startsWith("content:")) "🎞" else "🌐"), m.title,
                if (app.layby.core.YtLink.isSaverYouTube(m.uri)) tr("YouTube · tap to play it on its own") else
                    SaverLibrary.timeLabel(m.time) + if (m.uri.startsWith("content:")) tr(" · on this phone") else tr(" · web link"),
                { choose(m.clip(), m) },
                toggle(listOf(m.clip().id), on),
                u.pill("✕", PhoneUi.RED) { confirmRemove(m) }).apply { alpha = if (on) 1f else 0.55f })
        }
        // 6.0: YouTube's "Before you continue" notice (cookies) can't be answered on cars without touch. The phone
        // and the car share Layby's cookies, so answering it once here, on the phone, lets the car go straight in.
        if (mine.any { app.layby.core.YtLink.isSaverYouTube(it.uri) })
            u.addRow(mc, u.row(u.icon(res = app.layby.R.drawable.ms_web), tr("YouTube's notice, on the phone"),
                tr("If the car shows “Before you continue to YouTube”, open YouTube here and accept or reject it once: the car then plays straight away."),
                { startActivity(Intent(this, PhoneWebActivity::class.java).putExtra("url", "https://m.youtube.com/").putExtra("name", "YouTube").putExtra("desktop", false)) },
                u.chevron()))
        u.addRow(mc, u.row(u.icon(res = app.layby.R.drawable.ms_add), tr("Add videos from this phone"), tr("Pick video files, e.g. your own drone or travel clips"),
            { pickFiles.launch(arrayOf("video/*")) }, u.chevron()))
        u.addRow(mc, u.row(u.icon(res = app.layby.R.drawable.ms_link), tr("Add a video link"), tr("A direct link to an .mp4 or .m3u8 video, or a YouTube video, live or channel"), { addLink() }, u.chevron()))
        col.addView(mc)
        col.addView(u.note(tr("Tap one of your videos to change when it plays. Files stay on your phone; if you delete or move one, it's skipped.")))

        // Built-in videos, by time of day
        for (p in Phase.values()) {
            val clips = SaverLibrary.builtIn(p)
            val ids = clips.map { it.id }
            val onCount = clips.count { SaverLibrary.isOn(this, it.id) }
            col.addView(u.section(tr("%1\$s · %2\$s of %3\$s on", SaverLibrary.phaseLabel(p), onCount, clips.size)))
            val c = u.card()
            u.addRow(c, u.row(null, if (onCount == clips.size) tr("Switch all off") else tr("Switch all on"), null, {
                SaverLibrary.setOn(this, ids, onCount != clips.size); render()
            }))
            clips.forEach { clip ->
                val on = SaverLibrary.isOn(this, clip.id)
                val picked = SaverLibrary.pinned(this) == clip.id
                u.addRow(c, u.row(if (picked) u.icon(emoji = "✅") else null, tr(clip.title), if (picked) tr("Plays on its own") else null, { choose(clip, null) },
                    toggle(listOf(clip.id), on)).apply { alpha = if (on || picked) 1f else 0.55f })
            }
            col.addView(c)
        }
        col.addView(u.note(tr("Built-in videos are free-licence clips streamed from Mixkit. ") +
            tr("If everything for a time of day is switched off, the screensaver plays your other videos instead.")))
        col.addView(u.space(24))
    }

    /** A video tapped: play just this one, or (your own videos) change when it plays. */
    private fun choose(clip: ScreensaverView.Clip, mine: SaverLibrary.Mine?) {
        val items = arrayListOf(tr("Play only this video"))
        if (mine != null && !app.layby.core.YtLink.isSaverYouTube(mine.uri)) items += tr("Change when it plays")
        AlertDialog.Builder(this).setTitle(tr(clip.title))
            .setItems(items.toTypedArray()) { _, i ->
                if (i == 0) { SaverLibrary.pin(this, clip.id); render(); playOnCar() }
                else mine?.let { m -> askTime(tr("When should “%1\$s” play?", m.title)) { t -> SaverLibrary.setTime(this, m.id, t); render() } }
            }
            .setNegativeButton(tr("Cancel"), null).show()
    }

    /** Opens the screensaver on the car, or as soon as the phone connects to it. */
    private fun playOnCar() {
        val ui = CarController.ui
        when {
            ui == null -> { SaverLibrary.startOnConnect(this, true); Toast.makeText(this, tr("It starts on the car when you connect."), Toast.LENGTH_LONG).show() }
            ui.isDriving -> Toast.makeText(this, tr("The screensaver plays when you're parked."), Toast.LENGTH_LONG).show()
            else -> { ui.post { ui.showSaver() }; Toast.makeText(this, tr("Playing on the car"), Toast.LENGTH_SHORT).show() }
        }
    }

    private fun toggle(ids: List<String>, on: Boolean) =
        ui.pill(if (on) tr("On") else tr("Off"), if (on) PhoneUi.GREEN else PhoneUi.MUTED, filled = on) {
            SaverLibrary.setOn(this, ids, !on); render()
        }

    private fun askTime(title: String, done: (String) -> Unit) {
        val labels = SaverLibrary.TIMES.map { tr(it.second) }.toTypedArray()
        AlertDialog.Builder(this).setTitle(title)
            .setItems(labels) { _, i -> done(SaverLibrary.TIMES[i].first) }
            .setNegativeButton(tr("Cancel"), null).show()
    }

    private fun addFiles(uris: List<Uri>, time: String) {
        var added = 0
        for (uri in uris) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            SaverLibrary.add(this, displayName(uri), uri.toString(), time); added++
        }
        Toast.makeText(this, if (added == 1) tr("1 video added") else tr("%1\$s videos added", added), Toast.LENGTH_SHORT).show()
        render()
    }

    private fun displayName(uri: Uri): String = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.substringBeforeLast('.') else null
        }
    } catch (_: Exception) { null } ?: tr("My video")

    private fun addLink() {
        val name = EditText(this).apply { hint = tr("Name (e.g. Alps at dawn)") }
        val url = EditText(this).apply { hint = tr("https://…/video.mp4 or a YouTube link") }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0)
            addView(name); addView(url)
        }
        AlertDialog.Builder(this).setTitle(tr("Add a video link")).setView(box)
            .setPositiveButton(tr("Next")) { _, _ ->
                var link = url.text.toString().trim()
                if (link.isEmpty()) return@setPositiveButton
                if (!link.startsWith("http://") && !link.startsWith("https://")) link = "https://$link"
                val host = Uri.parse(link).host.orEmpty().lowercase()
                if (host == "youtu.be" || app.layby.core.YtLink.isYouTube(host)) {
                    // 6.0: YouTube plays in Layby's web player, on its own (not mixed into the cross-fade), only when parked.
                    val yt = app.layby.core.YtLink.saverUrl(link)
                    if (yt == null) { Toast.makeText(this, tr("Use a link to a YouTube video, live, playlist or channel."), Toast.LENGTH_LONG).show(); return@setPositiveButton }
                    val n = name.text.toString().trim().ifEmpty { tr("YouTube") }
                    SaverLibrary.add(this, n, yt, "any")
                    SaverLibrary.mine(this).lastOrNull()?.let { SaverLibrary.pin(this, it.clip().id) }
                    render()
                    Toast.makeText(this, tr("Added: the screensaver now opens it on YouTube. A channel plays its live, if it has one."), Toast.LENGTH_LONG).show()
                    // Answer YouTube's cookie notice here on the phone, where there's a keyboard and a touchscreen.
                    AlertDialog.Builder(this).setTitle(tr("YouTube's notice, on the phone"))
                        .setMessage(tr("YouTube may first ask you to accept or reject its cookies. On the car that can be hard to answer, so do it once here: the car then plays straight away."))
                        .setPositiveButton(tr("Open YouTube")) { _, _ -> startActivity(Intent(this, PhoneWebActivity::class.java).putExtra("url", "https://m.youtube.com/").putExtra("name", "YouTube").putExtra("desktop", false)) }
                        .setNegativeButton(tr("Not now"), null).show()
                    return@setPositiveButton
                }
                val n = name.text.toString().trim().ifEmpty { Uri.parse(link).lastPathSegment?.substringBeforeLast('.') ?: tr("My video") }
                askTime(tr("When should it play?")) { t -> SaverLibrary.add(this, n, link, t); render() }
            }
            .setNegativeButton(tr("Cancel"), null).show()
    }

    private fun confirmRemove(m: SaverLibrary.Mine) {
        AlertDialog.Builder(this).setTitle(tr("Remove “%1\$s”?", m.title))
            .setMessage(tr("It's removed from the screensaver only. The file itself is not deleted."))
            .setPositiveButton(tr("Remove")) { _, _ ->
                SaverLibrary.remove(this, m.id)
                try { contentResolver.releasePersistableUriPermission(Uri.parse(m.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                render()
            }
            .setNegativeButton(tr("Cancel"), null).show()
    }
}
