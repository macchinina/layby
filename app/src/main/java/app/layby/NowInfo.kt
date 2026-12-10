package app.layby

import android.net.Uri

/**
 * What's playing on the car screen, as the car's own displays show it (media card, instrument cluster):
 * title, a second line (channel, series, author, site), a picture, and progress. Times in ms; 0 = unknown.
 */
class NowInfo(
    val playing: Boolean,
    val title: String,
    val subtitle: String = "",
    val art: String? = null,       // a picture on the web
    val artUri: Uri? = null,       // a video on the phone (its thumbnail)
    val positionMs: Long = 0,
    val durationMs: Long = 0,
) {
    /** Same item and picture (the progress may differ). */
    fun sameItem(o: NowInfo?) = o != null && o.title == title && o.subtitle == subtitle && o.art == art && o.artUri == artUri && o.durationMs == durationMs

    companion object { val NONE = NowInfo(false, "") }
}
