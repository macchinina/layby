package app.layby

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The retro console's library: game files the user added from their own phone, kept in Layby's private
 * storage. Layby includes no games and doesn't say where to get them.
 * Supported: NES (.nes), Game Boy (.gb), Game Boy Color (.gbc), Game Boy Advance (.gba), also inside a .zip.
 */
object Retro {
    private val EXT = mapOf("nes" to "nes", "gb" to "gb", "gbc" to "gbc", "gba" to "gba")
    private const val MAX_BYTES = 64L * 1024 * 1024

    fun dir(c: Context) = File(c.filesDir, "roms").apply { mkdirs() }
    private fun states(c: Context) = File(c.filesDir, "rom-states").apply { mkdirs() }

    /** The console a file is for, from its name (for a .zip, from the file inside). */
    fun systemOf(f: File): String? {
        val ext = f.extension.lowercase()
        EXT[ext]?.let { return it }
        if (ext != "zip") return null
        return try {
            java.util.zip.ZipFile(f).use { z -> z.entries().asSequence().mapNotNull { EXT[it.name.substringAfterLast('.').lowercase()] }.firstOrNull() }
        } catch (e: Exception) { null }
    }

    data class Rom(val file: String, val name: String, val system: String)

    fun all(c: Context): List<Rom> = (dir(c).listFiles() ?: emptyArray())
        .mapNotNull { f -> systemOf(f)?.let { Rom(f.name, nice(f.nameWithoutExtension), it) } }
        .sortedBy { it.name.lowercase() }

    /** "Super_Game (USA) [!]" → "Super Game" */
    private fun nice(n: String) = n.replace('_', ' ').replace(Regex("""\s*[\(\[].*?[\)\]]"""), "").trim().ifBlank { n }

    fun json(c: Context): String = JSONArray().apply {
        all(c).forEach { put(JSONObject().put("file", it.file).put("name", it.name).put("system", it.system)) }
    }.toString()

    /** Copy a file the user picked into the library. Returns its name, or null with the reason. */
    fun import(c: Context, uri: Uri): Pair<String?, String?> {
        var name = "game"; var size = -1L
        c.contentResolver.query(uri, null, null, null, null)?.use { cur ->
            if (cur.moveToFirst()) {
                cur.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { name = cur.getString(it) ?: name }
                cur.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let { if (!cur.isNull(it)) size = cur.getLong(it) }
            }
        }
        val safe = name.replace(Regex("""[/\\:*?"<>|]"""), "_").trimStart('.').take(120).ifBlank { "game" }
        if (size > MAX_BYTES) return null to tr("%1\$s is too big for these consoles.", safe)
        val ext = safe.substringAfterLast('.', "").lowercase()
        if (ext !in EXT && ext != "zip") return null to tr("%1\$s isn't a NES, Game Boy or Game Boy Advance game file.", safe)
        val out = File(dir(c), safe)
        return try {
            c.contentResolver.openInputStream(uri)!!.use { inp -> out.outputStream().use { o ->
                val buf = ByteArray(64 * 1024); var total = 0L
                while (true) { val n = inp.read(buf); if (n < 0) break; total += n; if (total > MAX_BYTES) throw IllegalStateException("big"); o.write(buf, 0, n) }
            } }
            if (systemOf(out) == null) { out.delete(); null to tr("%1\$s isn't a NES, Game Boy or Game Boy Advance game file.", safe) } else safe to null
        } catch (e: Exception) { out.delete(); null to tr("Couldn't add %1\$s.", safe) }
    }

    fun delete(c: Context, file: String) {
        File(dir(c), file).takeIf { it.parentFile == dir(c) }?.delete()
        stateFile(c, file).delete()
    }

    private fun stateFile(c: Context, file: String) = File(states(c), file.replace('/', '_') + ".state")

    fun saveState(c: Context, file: String, b64: String) {
        if (file.contains('/') || b64.length > 40_000_000) return
        try { stateFile(c, file).writeBytes(Base64.decode(b64, Base64.DEFAULT)) } catch (e: Exception) {}
    }

    fun loadState(c: Context, file: String): String {
        val f = stateFile(c, file)
        return if (f.isFile) Base64.encodeToString(f.readBytes(), Base64.NO_WRAP) else ""
    }
}
