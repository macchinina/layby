package app.layby

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.tanh

/**
 * "Team radio" for the Formula One cockpits: short pit-wall messages spoken by the phone's own voice with a
 * radio sound (narrow band, a click and a hiss at each end), lowering the music for a moment like a
 * navigation prompt. From the soundboard on the phone, or by themselves now and then while an F1 look is on.
 *
 * No real team recordings (Layby makes its own). The automatic ones come from real things (fuel, time at the
 * wheel, rain, the distance done) or are calm lines; none tells the driver to go faster, and the alarming ones
 * ("we have damage") only play when parked.
 */
object TeamRadio {
    /** id, text, alarming (parked only). The text goes through tr() so it's spoken in Layby's language. */
    class Line(val id: String, val text: String, val parkedOnly: Boolean = false)

    val BOARD: List<Line> get() = listOf(
        Line("box", tr("Box, box. Box this lap.")),
        Line("check", tr("Radio check. Loud and clear.")),
        Line("gap", tr("Gap to the car behind is thirty seconds. Stay calm.")),
        Line("tyres", tr("Tyres look good. Keep it smooth.")),
        Line("rain", tr("Rain is coming. Track will be wet.")),
        Line("good", tr("Great job. Great stint.")),
        Line("copy", tr("Copy that. All good on our side.")),
        Line("plan", tr("We are on Plan B. I repeat, Plan B.")),
        Line("damage", tr("We have damage. Bring it home."), parkedOnly = true),
        Line("win", tr("And that's the chequered flag. What a race!"), parkedOnly = true),
    )

    // ---------- settings ----------

    const val OFF = 0; const val BUTTONS = 1; const val AUTO = 2
    fun mode(c: Context) = Prefs.sp(c).getInt("team_radio", AUTO)
    fun setMode(c: Context, m: Int) = Prefs.sp(c).edit().putInt("team_radio", m).apply()

    /** The cockpit look is a Formula One one. */
    fun f1Look(c: Context) = Prefs.sp(c).getString("cockpit_theme", "ship")?.startsWith("f1_") == true

    // ---------- speaking ----------

    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null
    @Volatile private var busy = false

    /** Speaks [text] with the radio sound. Returns false if a message is already playing. */
    fun say(c: Context, text: String): Boolean {
        if (busy) return false
        busy = true
        val app = c.applicationContext
        val t = tts
        if (t == null) {
            pending = text
            tts = TextToSpeech(app) { st ->
                ready = st == TextToSpeech.SUCCESS
                if (ready) { pending?.let { p -> pending = null; synth(app, p) } } else busy = false
            }
            return true
        }
        if (!ready) { busy = false; return false }
        synth(app, text)
        return true
    }

    private fun synth(app: Context, text: String) {
        val t = tts ?: run { busy = false; return }
        try {
            val loc = if (L10n.picked) Locale(L10n.lang) else Locale.getDefault()
            if (t.isLanguageAvailable(loc) >= TextToSpeech.LANG_AVAILABLE) t.language = loc
            t.setSpeechRate(1.12f); t.setPitch(0.95f)
        } catch (_: Exception) {}
        val f = File(app.cacheDir, "radio.wav")
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { Thread { try { play(app, f) } catch (_: Exception) {} ; busy = false }.start() }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { busy = false }
        })
        if (t.synthesizeToFile(text, null, f, "radio") != TextToSpeech.SUCCESS) busy = false
    }

    /** Reads the spoken words (16-bit PCM wave), makes them sound like a pit radio, and plays them with the music lowered. */
    private fun play(app: Context, f: File) {
        val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        var rate = 22050; var ch = 1; var pos = 12; var data: ShortArray? = null
        while (pos + 8 <= b.limit()) {
            val id = String(ByteArray(4) { b.get(pos + it) }); val len = b.getInt(pos + 4)
            if (id == "fmt ") { ch = b.getShort(pos + 10).toInt(); rate = b.getInt(pos + 12) }
            if (id == "data") { val n = minOf(len, b.limit() - pos - 8) / 2; data = ShortArray(n) { b.getShort(pos + 8 + it * 2) }; break }
            pos += 8 + len + (len and 1)
        }
        val src = data ?: return
        val mono = if (ch == 2) ShortArray(src.size / 2) { ((src[it * 2] + src[it * 2 + 1]) / 2).toShort() } else src
        val rnd = java.util.Random(7)
        val squelch = (rate * 0.12).toInt()
        val out = FloatArray(mono.size + squelch * 2)
        // Click and hiss before and after, like a push-to-talk radio.
        for (i in 0 until squelch) { out[i] = (rnd.nextGaussian() * 0.06).toFloat(); out[out.size - 1 - i] = (rnd.nextGaussian() * 0.06).toFloat() }
        out[0] = 0.6f; out[out.size - 1] = -0.6f
        for (i in mono.indices) out[squelch + i] = mono[i] / 32768f + (rnd.nextGaussian() * 0.012).toFloat()
        // Narrow band (about 400–3000 Hz) and a little overdrive: the radio sound.
        val hp = exp(-2 * PI * 400 / rate).toFloat(); val lp = 1 - exp(-2 * PI * 3000 / rate).toFloat()
        var x1 = 0f; var y1 = 0f; var l1 = 0f; var l2 = 0f
        val pcm = ShortArray(out.size)
        for (i in out.indices) {
            val y = hp * (y1 + out[i] - x1); x1 = out[i]; y1 = y          // high-pass
            l1 += lp * (y - l1); l2 += lp * (l1 - l2)                      // two low-passes
            pcm[i] = (tanh(l2 * 2.2) * 0.85 * 32767).toInt().toShort()
        }
        val am = app.getSystemService(AudioManager::class.java)
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).setOnAudioFocusChangeListener { }.build()
        if (am.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return // something else is talking (navigation, a call)
        try {
            val track = AudioTrack.Builder().setAudioAttributes(attrs)
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(pcm.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
            track.write(pcm, 0, pcm.size); track.play()
            Thread.sleep(pcm.size * 1000L / rate + 150)
            track.release()
        } finally { am.abandonAudioFocusRequest(focus) }
    }

    // ---------- automatic messages ----------

    private var lastAuto = 0L
    private var nextFun = 0L
    private val said = HashSet<String>()
    private var wasNight: Boolean? = null
    private var lastHundred = 0

    /** A new car session: the once-only messages can play again. */
    fun newSession() { said.clear(); lastAuto = 0; nextFun = 0; wasNight = null; lastHundred = 0 }

    /**
     * Called about once a minute while the F1 cockpit is on the car screen. Plays at most one message,
     * at least 4 minutes apart: real events first, otherwise now and then a calm line.
     */
    fun tick(c: Context, fuelPct: Float?, driveMin: Long, tripKm: Double, night: Boolean, rainSoon: Boolean) {
        if (mode(c) != AUTO) return
        val now = System.currentTimeMillis()
        if (now - lastAuto < 4 * 60_000L) return
        if (nextFun == 0L) nextFun = now + (6 + (Math.random() * 8).toLong()) * 60_000L
        val msg = when {
            fuelPct != null && fuelPct <= 15 && said.add("fuel") -> tr("Fuel is low. Box, box. Box this lap.")
            driveMin >= 120 && said.add("break" + driveMin / 120) -> tr("Two hours on track. Box this lap and take a break.")
            rainSoon && said.add("rain") -> tr("Rain is coming. Track will be wet.")
            wasNight == false && night && said.add("dark") -> tr("Track is getting dark. Lights on.")
            tripKm.toInt() / 100 > lastHundred -> { lastHundred = tripKm.toInt() / 100
                if (Prefs.miles(c)) tr("Good stint. %1\$s miles done.", (lastHundred * 100).toString()) else tr("Good stint. %1\$s kilometres done.", (lastHundred * 100).toString()) }
            now >= nextFun -> { nextFun = now + (12 + (Math.random() * 10).toLong()) * 60_000L
                BOARD.filter { !it.parkedOnly && it.id in setOf("check", "tyres", "good", "copy", "gap") }.random().text }
            else -> null
        }
        wasNight = night
        if (msg != null && say(c, msg)) lastAuto = now
    }

    /** From the phone's soundboard. Alarming lines wait until the car is parked. */
    fun press(c: Context, l: Line): String? {
        if (l.parkedOnly && CarController.isDriving) return tr("That one plays when you're parked.")
        if (!say(c, l.text)) return tr("A message is already playing.")
        return null
    }
}
