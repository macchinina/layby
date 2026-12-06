package app.layby

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer

/**
 * Every Layby player asks Android for "audio focus" like a normal media app. Android Auto only sends an
 * app's sound to the car while it holds focus: without it the sound stayed silent, came back only while
 * the voice assistant talked, or was lost for good after a notification (GitHub issues #2 and #3).
 * Notifications now just lower the volume for a moment, and the assistant pauses then resumes.
 */
object MediaAudio {
    fun movie(b: ExoPlayer.Builder) = b.setAudioAttributes(attrs(C.AUDIO_CONTENT_TYPE_MOVIE), true).setHandleAudioBecomingNoisy(true)
    fun speech(b: ExoPlayer.Builder) = b.setAudioAttributes(attrs(C.AUDIO_CONTENT_TYPE_SPEECH), true).setHandleAudioBecomingNoisy(true)
    fun player(c: Context) = movie(ExoPlayer.Builder(c)).build()
    private fun attrs(type: Int) = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(type).build()
}
