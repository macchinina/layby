package app.layby

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * World high scores for the games that keep score (Snake, Tilt racer). A score goes up with your online name and
 * your friend code, nothing else. Boards: today, this week, this month, this year (scores.html reads them).
 */
object Scores {
    private const val URL_ = "https://lbxoiugztewxuozsrwda.supabase.co/rest/v1/scores"
    private const val KEY = "sb_publishable_zKf-Ah1pA7b2AJJQQk-iZw_IglNZfkS" // publishable: insert and read scores only
    val GAMES = setOf("snake", "racer")

    fun enabled(c: Context) = Prefs.sp(c).getBoolean("share_scores", true)
    fun setEnabled(c: Context, on: Boolean) = Prefs.sp(c).edit().putBoolean("share_scores", on).apply()

    fun submit(c: Context, game: String, score: Int) {
        if (game !in GAMES || score <= 0 || score >= 1_000_000 || !enabled(c)) return
        val body = JSONObject().put("game", game).put("player", Friends.myCode(c)).put("name", Games.onlineName(c).take(24)).put("score", score)
        Net.io.execute {
            try {
                val conn = (URL(URL_).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 8000; readTimeout = 8000; doOutput = true
                    setRequestProperty("apikey", KEY); setRequestProperty("Content-Type", "application/json"); setRequestProperty("Prefer", "return=minimal")
                }
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
                conn.responseCode; conn.disconnect()
            } catch (e: Exception) {}
        }
    }
}
