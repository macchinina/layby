package app.layby

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import app.layby.core.db.Track

/**
 * Your music (5.0): add folders with Android's picker (Layby can read only those), then play on the car.
 * No permission to read all your files is ever asked.
 */
class MusicActivity : AppCompatActivity() {
    private lateinit var u: PhoneUi
    private lateinit var col: LinearLayout
    private var tracks: List<Track> = emptyList()
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("My music")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        u = PhoneUi(this)
        col = u.page()
        load()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun load() {
        Net.io.execute {
            val t = try { LocalMusic.all(this) } catch (_: Exception) { emptyList() }
            Net.main.post { tracks = t; if (!isFinishing) render() }
        }
        render()
    }

    private fun render() {
        col.removeAllViews()
        val folders = LocalMusic.folders(this)
        col.addView(u.section(tr("Folders")))
        val fc = u.card()
        folders.forEach { f ->
            u.addRow(fc, u.row(u.icon(res = R.drawable.ms_folder), folderName(f), null, null,
                u.pill(tr("Scan again"), PhoneUi.BLUE) { scan { LocalMusic.scan(this, f) } },
                u.pill(tr("Remove"), PhoneUi.RED) { Net.io.execute { LocalMusic.removeFolder(this, f); Net.main.post { load() } } }))
        }
        u.addRow(fc, u.row(u.icon(res = R.drawable.ms_add), tr("Add a folder"), tr("Pick a folder with your songs. Layby can read only the folders you add."), {
            try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), PICK) } catch (_: Exception) { toast(tr("This phone has no folder picker.")) }
        }, u.chevron()))
        col.addView(fc)
        if (busy) col.addView(u.note(tr("Reading your songs…")))

        col.addView(u.section(tr("Songs · %1\$s", tracks.size.toString())))
        val tc = u.card()
        if (tracks.isEmpty()) u.addRow(tc, u.row(null, tr("No songs yet")))
        val items = tracks.map { LocalMusic.asItem(it) }
        tracks.take(300).forEachIndexed { i, t ->
            u.addRow(tc, u.row(null, t.title, listOf(t.artist, t.album).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null }, null,
                u.pill(tr("Play media"), PhoneUi.ACCENT, filled = true) { if (CarController.ui == null) toast(tr("Open Layby on the car screen first")) else { Listen.play(this, items, i); CarController.ui?.let { u -> u.post { u.listenStarted() } }; toast(tr("Playing on the car")) } }))
        }
        col.addView(tc)
        if (tracks.size > 300) col.addView(u.note(tr("The first 300 are listed here; all of them are on the car screen: Listen › My music.")))
        col.addView(u.space(24))
    }

    private fun folderName(f: Uri) = Uri.decode(f.lastPathSegment.orEmpty()).substringAfterLast(':').ifBlank { tr("Folder") }

    private fun scan(work: () -> Int) {
        busy = true; render()
        Net.io.execute {
            val n = try { work() } catch (_: Exception) { -1 }
            Net.main.post { busy = false; if (n < 0) toast(tr("This folder couldn't be read.")) else toast(tr("%1\$s songs", n.toString())); load() }
        }
    }

    @Deprecated("Android's folder picker answers here")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == PICK && resultCode == RESULT_OK && uri != null) scan { LocalMusic.addFolder(this, uri) }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
    private companion object { const val PICK = 4901 }
}
