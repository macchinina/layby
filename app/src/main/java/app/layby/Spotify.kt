package app.layby

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent

/** Starts Spotify playback (it resumes whatever you last played there). */
object Spotify {
    private const val PKG = "com.spotify.music"

    fun isInstalled(c: Context): Boolean = try {
        c.packageManager.getPackageInfo(PKG, 0); true
    } catch (e: Exception) { false }

    fun play(c: Context) {
        val now = SystemClock.uptimeMillis()
        for (action in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            val i = Intent(Intent.ACTION_MEDIA_BUTTON)
                .setPackage(PKG)
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(now, now, action, KeyEvent.KEYCODE_MEDIA_PLAY, 0))
            c.sendBroadcast(i)
        }
    }
}
