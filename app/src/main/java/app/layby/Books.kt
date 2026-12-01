package app.layby

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Free audiobooks from LibriVox (public-domain books read by volunteers) with the book's text and
 * pictures from Project Gutenberg. Both are free and legal to use: the books are out of copyright.
 */
object Books {
    class Chapter(val title: String, val url: String, val seconds: Int)

    class Book(
        val id: String, val title: String, val author: String, val language: String,
        val cover: String, val textUrl: String, val chapters: List<Chapter>,
        val seconds: Int = 0, val genres: List<String> = emptyList(),
    ) {
        /** The Gutenberg page with pictures, when the book comes from Gutenberg. */
        val readUrl: String? get() {
            val g = Regex("gutenberg\\.org/(?:etext|ebooks|files)/(\\d+)").find(textUrl)?.groupValues?.get(1)
            return when {
                g != null -> "https://www.gutenberg.org/cache/epub/$g/pg$g-images.html"
                textUrl.startsWith("http") -> textUrl.replace("http://", "https://")
                else -> null
            }
        }
        val totalSeconds get() = chapters.sumOf { it.seconds }.takeIf { it > 0 } ?: seconds
    }

    /** Ready-made shelf: classics for children and grown-ups, Italian and English. */
    val SHELF = listOf(
        "Le avventure di Pinocchio", "Cuore", "Il Corsaro Nero", "I pirati della Malesia", "Il giro del mondo in ottanta giorni",
        "Alice's Adventures in Wonderland", "The Jungle Book", "Peter Pan", "The Wonderful Wizard of Oz",
        "Treasure Island", "Twenty Thousand Leagues Under the Sea", "Around the World in 80 Days",
        "The Adventures of Sherlock Holmes", "The Call of the Wild", "Pride and Prejudice", "Just So Stories",
    )

    /** Filters for the shelf, search and genres: language, genre, length (0 any, 1 short, 2 medium, 3 long). */
    class Filter(val language: String? = null, val genre: String? = null, val length: Int = 0) {
        fun keep(b: Book): Boolean {
            if (language != null && !b.language.equals(language, true)) return false
            if (genre != null && b.genres.isNotEmpty() && b.genres.none { it.equals(genre, true) }) return false
            val h = b.totalSeconds / 3600.0
            return when (length) { 1 -> h > 0 && h < 3; 2 -> h in 3.0..10.0; 3 -> h > 10; else -> true }
        }
        val active get() = language != null || genre != null || length != 0
    }

    /** LibriVox languages (its own names) with how they're shown. */
    val LANGUAGES = listOf("Italian" to "Italiano", "English" to "English", "French" to "Français", "German" to "Deutsch",
        "Spanish" to "Español", "Portuguese" to "Português", "Dutch" to "Nederlands", "Latin" to "Latina")

    /** LibriVox genres. */
    val GENRES = listOf(
        "Children's Fiction", "Action & Adventure Fiction", "Fantastic Fiction", "Detective Fiction", "Humorous Fiction",
        "Myths, Legends & Fairy Tales", "Science Fiction", "Romance", "Historical Fiction", "Horror & Supernatural Fiction",
        "Nautical & Marine Fiction", "Poetry", "Plays", "Short Stories", "Classics (Greek & Latin Antiquity)",
        "History", "Biography & Autobiography", "Travel & Geography", "Nature", "Philosophy", "Religion", "Science",
    )

    val LENGTHS = listOf("Any length", "Under 3 h", "3–10 h", "Over 10 h")

    /** Books of a genre (newest recordings first), [offset] for more. Runs on a background thread. */
    fun genre(g: String, offset: Int = 0): List<Book> = fetch("genre=${enc(g)}&limit=60&offset=$offset&extended=1&sort_order=desc")

    private const val API = "https://librivox.org/api/feed/audiobooks/"
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun fetch(query: String): List<Book> = try {
        val o = JSONObject(Net.getText("$API?format=json&coverart=1&$query"))
        val a = o.optJSONArray("books") ?: JSONArray()
        (0 until a.length()).mapNotNull { parse(a.getJSONObject(it)) }
    } catch (e: Exception) { emptyList() }

    /** Books whose title (or author) matches. Runs on a background thread. */
    fun search(q: String, withGenres: Boolean = false): List<Book> {
        val t = q.trim()
        if (t.isEmpty()) return emptyList()
        val ext = if (withGenres) "&extended=1" else ""
        val byTitle = fetch("title=${enc(t)}&limit=40$ext")
        val byAuthor = fetch("author=${enc(t)}&limit=40$ext")
        return (byTitle + byAuthor).distinctBy { it.id }
    }

    /** The first recording of a title (for the shelf). */
    fun first(title: String): Book? = fetch("title=${enc("^$title")}&limit=3").firstOrNull()

    /** Full details with chapters. */
    fun load(id: String): Book? = fetch("id=${enc(id)}&extended=1").firstOrNull()

    private fun parse(o: JSONObject): Book? {
        val id = o.optString("id").ifEmpty { return null }
        val authors = o.optJSONArray("authors")?.let { a ->
            (0 until a.length()).joinToString(", ") { i -> a.getJSONObject(i).let { "${it.optString("first_name")} ${it.optString("last_name")}".trim() } }
        }.orEmpty()
        val secs = o.optJSONArray("sections")
        val chapters = if (secs == null) emptyList() else (0 until secs.length()).mapNotNull { i ->
            val s = secs.getJSONObject(i)
            val url = s.optString("listen_url").ifEmpty { return@mapNotNull null }
            Chapter(s.optString("title").ifEmpty { "Chapter ${i + 1}" }, url.replace("http://", "https://"), s.optString("playtime").toIntOrNull() ?: 0)
        }
        val cover = o.optString("coverart_thumbnail").ifEmpty { o.optString("coverart_jpg") }
            .ifEmpty { o.optString("url_iarchive").substringAfterLast("/details/", "").takeIf { it.isNotEmpty() }?.let { "https://archive.org/services/img/$it" }.orEmpty() }
        val genres = o.optJSONArray("genres")?.let { g -> (0 until g.length()).mapNotNull { g.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } } }.orEmpty()
        return Book(id, o.optString("title"), authors, o.optString("language"), cover.replace("http://", "https://"),
            o.optString("url_text_source"), chapters, o.optString("totaltimesecs").toIntOrNull() ?: 0, genres)
    }

    // ---------- where you got to ----------

    private fun prefs(c: Context) = c.getSharedPreferences("books", Context.MODE_PRIVATE)

    fun saveProgress(c: Context, b: Book, chapter: Int, posMs: Long) {
        prefs(c).edit().putString("p_${b.id}", "$chapter:$posMs")
            .putString("recent", (listOf(b.id + "|" + b.title + "|" + b.cover) + recentRaw(c).filterNot { it.startsWith(b.id + "|") }).take(8).joinToString("\n"))
            .apply()
    }

    fun progress(c: Context, id: String): Pair<Int, Long> {
        val p = prefs(c).getString("p_$id", null)?.split(':') ?: return 0 to 0L
        return (p.getOrNull(0)?.toIntOrNull() ?: 0) to (p.getOrNull(1)?.toLongOrNull() ?: 0L)
    }

    private fun recentRaw(c: Context) = prefs(c).getString("recent", "")!!.lines().filter { it.isNotBlank() }

    /** Books you started: (id, title, cover). */
    fun recent(c: Context): List<Triple<String, String, String>> =
        recentRaw(c).mapNotNull { l -> l.split('|').takeIf { it.size >= 3 }?.let { Triple(it[0], it[1], it[2]) } }
}
