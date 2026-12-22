package app.layby

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer

/**
 * "Team radio" for the Formula One cockpits: 40 short pit-wall messages, recorded once for Layby with a free
 * synthetic voice (CMU Flite, see assets/radio/FLITE_LICENSE.txt and tools/radio/) and given a radio sound. They are
 * in English whatever Layby's language; the phone's list shows them translated. No real team or broadcast
 * recordings. The music is lowered for a moment, like a navigation prompt, and nothing plays while something
 * else is talking (navigation, a call).
 *
 * From the soundboard on the phone, or by themselves now and then while an F1 look is on (Auto: off unless the
 * user turns it on). The automatic ones follow real things (fuel, time at the wheel, rain, the distance done)
 * or are a random line, at least 4 minutes apart.
 */
object TeamRadio {
    /** id (the recording in assets/radio/), and what it says, translated for the list. */
    class Line(val id: String, val text: String)

    val BOARD: List<Line> get() = listOf(
        Line("pit_box_now", tr("Box, box, box. Pit this lap.")),
        Line("pit_box_this_lap", tr("Come in at the end of this lap.")),
        Line("pit_stay_out", tr("Stay out. We will go another lap.")),
        Line("pit_entry", tr("Pit entry confirmed. Watch the line.")),
        Line("pit_limiter", tr("Pit lane limiter. Check the limiter.")),
        Line("pit_exit", tr("Pit exit is clear.")),
        Line("tyre_wear_high", tr("Tyre wear is high. Look after the tyres.")),
        Line("tyre_front", tr("The front tyres are starting to go away.")),
        Line("tyre_rear", tr("Rear tyre temperatures are climbing.")),
        Line("tyre_smooth", tr("Keep it smooth. No sudden inputs.")),
        Line("tyre_save", tr("Manage the tyres through the next few corners.")),
        Line("tyre_good", tr("Tyre temperatures are looking good.")),
        Line("tyre_lockup", tr("We saw a lock-up. Look after the front tyres.")),
        Line("tyre_grip", tr("Grip is coming back now.")),
        Line("fuel_target", tr("Fuel target is looking good.")),
        Line("fuel_save", tr("We need to save a little fuel.")),
        Line("battery_save", tr("Battery charge is low. We need to recover energy.")),
        Line("battery_good", tr("Energy levels are stable.")),
        Line("strategy_plan_b", tr("We are switching to plan B.")),
        Line("strategy_confirm", tr("Strategy confirmed. We'll keep you updated.")),
        Line("pace_manage", tr("Keep it tidy. Focus on rhythm.")),
        Line("pace_consistent", tr("Good pace. Nice and consistent.")),
        Line("pace_gap", tr("The gap behind is stable.")),
        Line("pace_traffic", tr("Traffic ahead. Keep an eye on it.")),
        Line("pace_clean_air", tr("You have clean air now.")),
        Line("pace_lap", tr("That was a clean lap. Well done.")),
        Line("weather_rain", tr("Some rain is reported ahead.")),
        Line("weather_drying", tr("The track is drying in places.")),
        Line("condition_yellow", tr("Yellow flags in the next sector.")),
        Line("condition_green", tr("Green flags. Track is clear.")),
        Line("condition_safety_car", tr("Safety car deployed. Follow the delta.")),
        Line("condition_red", tr("Red flag. Session suspended.")),
        Line("radio_check", tr("Radio check. Loud and clear.")),
        Line("radio_copy", tr("Copy that. Understood.")),
        Line("radio_standby", tr("Stand by. We are checking the data.")),
        Line("radio_update", tr("We have an update for you.")),
        Line("radio_no_action", tr("Everything looks fine. No action needed.")),
        Line("radio_well_done", tr("Well done. Great job out there.")),
        Line("session_complete", tr("Session complete. Nice work.")),
        Line("session_ready", tr("All systems ready. Radio is live."))
    )

    // ---------- settings ----------

    const val OFF = 0; const val BUTTONS = 1; const val AUTO = 2
    /** Automatic messages are off until the user picks Auto. */
    fun mode(c: Context) = Prefs.sp(c).getInt("team_radio", BUTTONS)
    fun setMode(c: Context, m: Int) = Prefs.sp(c).edit().putInt("team_radio", m).apply()

    /** The cockpit look is a Formula One one. */
    fun f1Look(c: Context) = Prefs.sp(c).getString("cockpit_theme", "ship")?.startsWith("f1_") == true

    // ---------- playing ----------

    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    /** The clips last under 4 s: if the player never says it finished (the audio route went away), give the sound back anyway. */
    private val watchdog = Runnable { appRef?.let { stop(it) } }
    private var appRef: Context? = null
    /** Why the last [play] said no, for the phone's soundboard. */
    private var busyBecause: String? = null

    /** Plays the recording [id] with the music lowered. False if a message is already playing or the sound is busy. */
    fun play(c: Context, id: String): Boolean {
        if (player != null) { busyBecause = tr("A message is already playing."); return false }
        val app = c.applicationContext
        val am = app.getSystemService(AudioManager::class.java)
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        val f = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { if (it == AudioManager.AUDIOFOCUS_LOSS || it == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) stop(app) }.build()
        if (am.requestAudioFocus(f) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { busyBecause = tr("The sound is busy, for example with a call."); return false }
        focus = f
        appRef = app
        return try {
            val mp = MediaPlayer()
            player = mp
            app.assets.openFd("radio/$id.ogg").use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            mp.setAudioAttributes(attrs)
            mp.setOnCompletionListener { stop(app) }
            mp.setOnErrorListener { _, _, _ -> stop(app); true }
            mp.setOnPreparedListener { if (player === it) it.start() }
            mp.prepareAsync()
            main.postDelayed(watchdog, 6_000)
            true
        } catch (_: Exception) { stop(app); busyBecause = tr("A message is already playing."); false }
    }

    /** Stops the message playing, if any, and gives the sound back. */
    fun stop(c: Context) {
        main.removeCallbacks(watchdog)
        player?.let { try { it.release() } catch (_: Exception) {} }
        player = null
        focus?.let { try { c.applicationContext.getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) } catch (_: Exception) {} }
        focus = null
    }

    // ---------- automatic messages ----------

    private var lastAuto = 0L
    private var nextFun = 0L
    private val said = HashSet<String>()
    private var lastHundred = 0

    /** A new car session: the once-only messages can play again. */
    fun newSession() { said.clear(); lastAuto = 0; nextFun = 0; lastHundred = 0 }

    /**
     * Called about once a minute while the F1 cockpit is on the car screen. Plays at most one message,
     * at least 4 minutes apart: real events first, otherwise now and then a random line.
     */
    fun tick(c: Context, fuelPct: Float?, driveMin: Long, tripKm: Double, rainSoon: Boolean) {
        if (mode(c) != AUTO) return
        val now = System.currentTimeMillis()
        if (now - lastAuto < 4 * 60_000L) return
        if (nextFun == 0L) nextFun = now + (6 + (Math.random() * 8).toLong()) * 60_000L
        // Real events first; each is marked as said only once it really played, so a call doesn't swallow it.
        val fuelKey = "fuel"; val breakKey = "break" + driveMin / 120; val hundred = tripKm.toInt() / 100
        val (id, done) = when {
            fuelPct != null && fuelPct <= 15 && fuelKey !in said -> "pit_box_now" to { said.add(fuelKey); Unit }
            driveMin >= 120 && breakKey !in said -> "pit_box_this_lap" to { said.add(breakKey); Unit }
            rainSoon && "rain" !in said -> "weather_rain" to { said.add("rain"); Unit }
            hundred > lastHundred -> "radio_well_done" to { lastHundred = hundred }
            now >= nextFun -> CALM.random() to { nextFun = now + (12 + (Math.random() * 10).toLong()) * 60_000L }
            else -> null to {}
        }
        if (id != null && play(c, id)) { lastAuto = now; done() }
    }

    /** Random lines while driving are only calm ones: the alerts above (box, rain, warnings) never play at random. */
    private val CALM = listOf("radio_check", "radio_copy", "radio_no_action", "pace_consistent", "pace_manage", "tyre_good", "tyre_smooth", "battery_good", "strategy_confirm")
        .filter { id -> BOARD.any { it.id == id } }.ifEmpty { listOf("radio_check") }

    /** From the phone's soundboard. */
    fun press(c: Context, l: Line): String? = if (play(c, l.id)) null else busyBecause ?: tr("A message is already playing.")
}
