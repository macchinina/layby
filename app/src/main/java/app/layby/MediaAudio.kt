package app.layby

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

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
    /**
     * Says so on the player when a video's only soundtracks are in a format this phone can't decode (Dolby, DTS…):
     * otherwise the picture just plays silently and looks like a Layby fault (GitHub issue #8).
     */
    fun explainSilence(p: ExoPlayer, view: PlayerView) {
        p.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                val audio = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                view.setCustomErrorMessage(if (audio.isNotEmpty() && audio.none { it.isSupported })
                    tr("This video's sound is in a format this phone can't play (for example Dolby or DTS), so it plays without sound.") else null)
            }
        })
    }
    private fun attrs(type: Int) = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(type).build()
}
