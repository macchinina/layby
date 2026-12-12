package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The phone as a game controller for the car screen. Without a game running it lists the games (tap one to start it
 * on the car); with one running it shows the layout that game needs: D-pad, analogue stick or steering by tilt,
 * plus A and B, with a little vibration on every press.
 */
class ControllerActivity : AppCompatActivity(), SensorEventListener {
    private lateinit var pad: PadView
    private var sm: SensorManager? = null
    private val gameListener: () -> Unit = { runOnUiThread { applyGame() } }
    private val stateListener: () -> Unit = { runOnUiThread { pad.invalidate() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        pad = PadView(this)
        setContentView(pad)
        sm = getSystemService(SENSOR_SERVICE) as SensorManager
        startFrom(intent)
    }

    override fun onNewIntent(intent: android.content.Intent) { super.onNewIntent(intent); setIntent(intent); startFrom(intent) }

    /** Opened from the Retro console row: start the console on the car straight away. */
    private fun startFrom(i: android.content.Intent?) {
        val id = i?.getStringExtra("start") ?: return
        i.removeExtra("start")
        Games.byId(id)?.let { g -> pad.post { startGame(g) } }
    }

    override fun onResume() {
        super.onResume()
        GameInput.gameListeners += gameListener
        GameInput.stateListeners += stateListener
        GameInput.rumble = { ms -> vibrate(ms) }
        applyGame()
        GameNotify.hide(this)
        Hub.listeners += hubListener
        Hub.onInvite = { showInvite(it) }
        Hub.onReply = { from, ok ->
            val name = Hub.peers[from]?.name ?: tr("Your friend")
            Toast.makeText(this, if (ok) tr("%1\$s is joining the game", name) else tr("%1\$s can't play right now", name), Toast.LENGTH_LONG).show()
        }
        Hub.freshInvite()?.let { showInvite(it) }
    }

    override fun onPause() {
        GameInput.gameListeners -= gameListener
        GameInput.stateListeners -= stateListener
        GameInput.rumble = null
        Hub.listeners -= hubListener
        Hub.onInvite = null; Hub.onReply = null
        sm?.unregisterListener(this)
        GameInput.set(0f, 0f, false, false)
        super.onPause()
    }

    private fun applyGame() {
        val g = GameInput.current
        pad.game = g
        // The list of games reads best upright; the controller is held sideways once a game is running.
        val want = if (g == null) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        if (requestedOrientation != want) requestedOrientation = want
        sm?.unregisterListener(this)
        if (g?.mode == Game.TILT) sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        pad.invalidate()
    }

    /** Hold the phone sideways like a steering wheel: turning it steers. */
    override fun onSensorChanged(e: SensorEvent) {
        @Suppress("DEPRECATION")
        val rot = if (Build.VERSION.SDK_INT >= 30) display?.rotation ?: Surface.ROTATION_90 else windowManager.defaultDisplay.rotation
        val sign = if (rot == Surface.ROTATION_270) -1f else 1f
        val steer = (e.values[1] / 9.81f * 1.8f * sign).coerceIn(-1f, 1f)
        val dead = if (abs(steer) < 0.06f) 0f else steer
        pad.tilt = dead
        GameInput.set(x = dead)
        pad.invalidate()
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    fun vibrate(ms: Int) {
        try {
            val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java).defaultVibrator
            else @Suppress("DEPRECATION") getSystemService(VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createOneShot(ms.toLong(), min(255, 60 + ms)))
        } catch (_: Exception) {}
    }

    /** What a game is and who can play it, from the "i" on its tile. */
    fun gameInfo(g: Game) {
        android.app.AlertDialog.Builder(this)
            .setTitle(g.icon + "  " + g.title)
            .setMessage(Games.modes(g).let { if (it.isEmpty()) g.blurb else "👥  $it\n\n${g.blurb}" })
            .setPositiveButton(tr("Play")) { _, _ -> startGame(g) }
            .setNegativeButton(tr("Close"), null).show()
    }

    fun editOnlineName() {
        val input = android.widget.EditText(this).apply { setText(Games.onlineName(this@ControllerActivity)); isSingleLine = true; setSelection(text.length) }
        val share = android.widget.CheckBox(this).apply { text = tr("Put my Snake and racer scores on the world high scores"); isChecked = Scores.enabled(this@ControllerActivity) }
        val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; val p = (20 * resources.displayMetrics.density).toInt(); setPadding(p, 0, p, 0); addView(input); addView(share) }
        androidx.appcompat.app.AlertDialog.Builder(this).setTitle(tr("Your name online"))
            .setMessage(tr("Shown to other Layby players in the online lobby. 3 to 16 letters or numbers."))
            .setView(box)
            .setPositiveButton(tr("Save")) { _, _ ->
                Scores.setEnabled(this, share.isChecked)
                val n = Games.cleanName(input.text.toString())
                if (n == null) Toast.makeText(this, tr("Use 3 to 16 letters or numbers"), Toast.LENGTH_LONG).show()
                else { Games.setOnlineName(this, n); pad.invalidate() }
            }.setNegativeButton(tr("Cancel"), null).show()
    }

    private val hubListener: () -> Unit = { pad.invalidate() }
    private var inviteDialog: androidx.appcompat.app.AlertDialog? = null

    /** A friend's ping: accept starts the same online game; it connects you to them by itself. */
    private fun showInvite(inv: Hub.Invite) {
        val g = Games.byId(inv.game) ?: return
        inviteDialog?.dismiss()
        vibrate(120)
        inviteDialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(tr("%1\$s wants to play", inv.fromName))
            .setMessage(g.title)
            .setPositiveButton(tr("Play")) { _, _ ->
                if (GameInput.startOnCar == null) { Toast.makeText(this, tr("Open Layby on the car screen first, then answer again"), Toast.LENGTH_LONG).show(); return@setPositiveButton }
                if (!Premium.canPlay(this)) { Hub.answer(this, false); startGame(g); return@setPositiveButton }
                Hub.answer(this, true)
                GameInput.playWith = inv.fromId to false
                startGame(g)
            }
            .setNegativeButton(tr("Not now")) { _, _ -> Hub.answer(this, false) }
            .setOnCancelListener { Hub.answer(this, false) }
            .show()
    }

    /** Tapping a friend: if they're online, pick a game and ping them; otherwise say so (and offer to remove). */
    fun friendTapped(f: Friends.Friend) {
        val peer = Hub.peerByCode(f.code)
        when {
            peer == null -> androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(f.name)
                .setMessage(tr("Not online right now. Friends show as online while Layby is open on their phone or car.") + "\n\n" + tr("Friend code: %1\$s", Friends.pretty(f.code)))
                .setPositiveButton(tr("OK"), null)
                .setNeutralButton(tr("Remove friend")) { _, _ -> Friends.remove(this, f.code); pad.invalidate() }
                .show()
            peer.busy -> Toast.makeText(this, tr("%1\$s is playing right now. Try again in a bit.", peer.name), Toast.LENGTH_LONG).show()
            else -> {
                val games = Games.PINGABLE.mapNotNull { Games.byId(it) }
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle(tr("Ask %1\$s to play", peer.name))
                    .setItems(games.map { it.icon + "  " + it.title }.toTypedArray()) { _, i ->
                        val g = games[i]
                        if (GameInput.startOnCar == null) { Toast.makeText(this, tr("Open Layby on the car screen first, then pick the game again"), Toast.LENGTH_LONG).show(); return@setItems }
                        if (!Premium.canPlay(this)) { startGame(g); return@setItems }
                        Hub.ping(this, peer, g.id)
                        GameInput.playWith = peer.id to true
                        startGame(g)
                        Toast.makeText(this, tr("Asked %1\$s. The game starts as soon as they say yes.", peer.name), Toast.LENGTH_LONG).show()
                    }
                    .setNegativeButton(tr("Cancel"), null)
                    .show()
            }
        }
    }

    /** Add a friend: by their code, or pick someone who is online now. Shows your own code to share. */
    fun addFriend() {
        val pad16 = (16 * resources.displayMetrics.density).toInt()
        val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(pad16 * 3 / 2, pad16 / 2, pad16 * 3 / 2, 0) }
        val mine = Friends.pretty(Friends.myCode(this))
        box.addView(android.widget.TextView(this).apply { text = tr("Your friend code: %1\$s", mine); textSize = 18f; setTypeface(typeface, Typeface.BOLD) })
        box.addView(android.widget.TextView(this).apply { text = tr("Share it with a friend, or type theirs below."); alpha = 0.7f })
        val code = android.widget.EditText(this).apply { hint = "ABCD-1234"; isSingleLine = true; filters = arrayOf(android.text.InputFilter.AllCaps(), android.text.InputFilter.LengthFilter(9)) }
        box.addView(code)
        val online = Hub.peers.values.filter { !Friends.isFriend(this, it.code) }.sortedBy { it.name.lowercase() }.take(30)
        var dialog: androidx.appcompat.app.AlertDialog? = null
        if (online.isNotEmpty()) {
            box.addView(android.widget.TextView(this).apply { text = tr("Online now · tap to add"); alpha = 0.7f; setPadding(0, pad16, 0, pad16 / 3) })
            val list = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL }
            online.forEach { p ->
                list.addView(android.widget.TextView(this).apply {
                    text = "🟢  " + p.name; textSize = 17f; setPadding(0, pad16 / 2, 0, pad16 / 2)
                    setOnClickListener { Friends.add(this@ControllerActivity, p.code, p.name); Toast.makeText(this@ControllerActivity, tr("%1\$s added to your friends", p.name), Toast.LENGTH_SHORT).show(); pad.invalidate(); dialog?.dismiss() }
                })
            }
            box.addView(android.widget.ScrollView(this).apply { addView(list) }, android.widget.LinearLayout.LayoutParams(-1, (180 * resources.displayMetrics.density).toInt()))
        } else if (!Hub.connected) {
            box.addView(android.widget.TextView(this).apply { text = tr("Connecting… people online will appear here."); alpha = 0.7f; setPadding(0, pad16, 0, 0) })
        }
        dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(tr("Add a friend"))
            .setView(android.widget.ScrollView(this).apply { addView(box) })
            .setPositiveButton(tr("Add")) { _, _ ->
                val c = Friends.clean(code.text.toString())
                when {
                    c == null -> Toast.makeText(this, tr("That isn't a friend code. It looks like ABCD-1234."), Toast.LENGTH_LONG).show()
                    c == Friends.myCode(this) -> Toast.makeText(this, tr("That's your own code"), Toast.LENGTH_SHORT).show()
                    else -> { val name = Hub.peerByCode(c)?.name ?: Friends.pretty(c); Friends.add(this, c, name); Toast.makeText(this, tr("%1\$s added to your friends", name), Toast.LENGTH_SHORT).show(); pad.invalidate() }
                }
            }
            .setNeutralButton(tr("Share my code")) { _, _ ->
                val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, tr("Play with me on Layby! My friend code is %1\$s (Games › Add friend).", mine))
                startActivity(android.content.Intent.createChooser(i, tr("Share my code")))
            }
            .setNegativeButton(tr("Cancel"), null)
            .show()
    }

    /** A gamepad connected to the phone works like the on-screen controller. */
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val g = GameInput.current
        if (g == null || g.mode == Game.CARDS) return super.dispatchKeyEvent(e)
        val down = e.action == KeyEvent.ACTION_DOWN; val up = e.action == KeyEvent.ACTION_UP
        if (!down && !up) return super.dispatchKeyEvent(e)
        fun bit(b: Int) = if (down) GameInput.k or b else GameInput.k and b.inv()
        when (e.keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> GameInput.set(a = down)
            KeyEvent.KEYCODE_BUTTON_B -> GameInput.set(b = down)
            KeyEvent.KEYCODE_BUTTON_X -> GameInput.set(k = bit(1))
            KeyEvent.KEYCODE_BUTTON_Y -> GameInput.set(k = bit(2))
            KeyEvent.KEYCODE_BUTTON_L1 -> GameInput.set(k = bit(4))
            KeyEvent.KEYCODE_BUTTON_R1 -> GameInput.set(k = bit(8))
            KeyEvent.KEYCODE_BUTTON_START -> GameInput.set(k = bit(16))
            KeyEvent.KEYCODE_BUTTON_SELECT -> GameInput.set(k = bit(32))
            KeyEvent.KEYCODE_DPAD_LEFT -> GameInput.set(x = if (down) -1f else 0f)
            KeyEvent.KEYCODE_DPAD_RIGHT -> GameInput.set(x = if (down) 1f else 0f)
            KeyEvent.KEYCODE_DPAD_UP -> GameInput.set(y = if (down) -1f else 0f)
            KeyEvent.KEYCODE_DPAD_DOWN -> GameInput.set(y = if (down) 1f else 0f)
            else -> return super.dispatchKeyEvent(e)
        }
        pad.invalidate(); return true
    }

    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        val g = GameInput.current
        if (g != null && g.mode != Game.CARDS && g.mode != Game.TILT && (e.source and android.view.InputDevice.SOURCE_JOYSTICK) != 0 && e.action == MotionEvent.ACTION_MOVE) {
            var x = e.getAxisValue(MotionEvent.AXIS_X); var y = e.getAxisValue(MotionEvent.AXIS_Y)
            val hx = e.getAxisValue(MotionEvent.AXIS_HAT_X); val hy = e.getAxisValue(MotionEvent.AXIS_HAT_Y)
            if (kotlin.math.abs(hx) > 0.5f || kotlin.math.abs(hy) > 0.5f) { x = hx; y = hy }
            if (kotlin.math.abs(x) < 0.2f) x = 0f; if (kotlin.math.abs(y) < 0.2f) y = 0f
            GameInput.set(x = x, y = y); pad.invalidate(); return true
        }
        return super.dispatchGenericMotionEvent(e)
    }

    fun startGame(g: Game) {
        if (g.mode == Game.RETRO && !Premium.unlocked(this)) {
            Toast.makeText(this, tr("The retro console is part of Layby Premium."), Toast.LENGTH_LONG).show()
            startActivity(android.content.Intent(this, PremiumActivity::class.java).putExtra("thanks", true))
            return
        }
        if (g.mode != Game.RETRO && g.id != "scores" && !Premium.canPlay(this)) {
            Toast.makeText(this, tr("You've played today's free game.") + " " + tr("Unlock all games with Layby Premium."), Toast.LENGTH_LONG).show()
            startActivity(android.content.Intent(this, PremiumActivity::class.java).putExtra("thanks", true))
            return
        }
        val ok = GameInput.startOnCar?.invoke(g) ?: false
        if (!ok) Toast.makeText(this, tr("Open Layby on the car screen first, then pick the game again"), Toast.LENGTH_LONG).show()
    }
}

/** Draws and handles the controller (multi-touch: stick and buttons at the same time). */
@SuppressLint("ViewConstructor")
class PadView(private val act: ControllerActivity) : View(act) {
    var game: Game? = null
    var tilt = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private var stickId = -1; private var sx = 0f; private var sy = 0f; private var cx = 0f; private var cy = 0f
    private val buttonIds = HashMap<Int, Char>()
    private var lastDir = ""

    private val CYAN = 0xFF2EF2FF.toInt(); private val PINK = 0xFFFF4D6D.toInt(); private val GOLD = 0xFFFFD23F.toInt()

    init { setBackgroundColor(0xFF070A14.toInt()) }

    // button geometry (right side)
    private fun aCenter() = floatArrayOf(width * 0.84f, height * 0.62f)
    private fun bCenter() = floatArrayOf(width * 0.68f, height * 0.78f)
    private fun btnR() = min(width, height) * 0.13f

    override fun onDraw(c: Canvas) {
        val g = game
        val w = width.toFloat(); val h = height.toFloat()
        if (g == null) { drawPicker(c, w, h); return }
        if (g.mode == Game.CARDS) { drawCards(c, w, h); return }
        if (g.mode == Game.RETRO) skin()?.let { drawRetroSkin(c, w, h, it); return }
        t.textSize = h * 0.05f; t.color = 0xFF9C9EAD.toInt()
        c.drawText(tr("%1\$s · on the car screen", g.title), w / 2, h * 0.09f, t)
        when (g.mode) {
            Game.TILT -> drawWheel(c, w * 0.3f, h * 0.55f, min(w, h) * 0.32f)
            else -> drawStick(c, g.mode == Game.DPAD || g.mode == Game.RETRO)
        }
        if (g.mode == Game.RETRO) drawRetroExtras(c)
        drawButton(c, aCenter(), "A", PINK, GameInput.a)
        drawButton(c, bCenter(), "B", GOLD, GameInput.b)
        t.textSize = h * 0.035f; t.color = 0xFF5A6070.toInt()
        c.drawText(when (g.mode) { Game.TILT -> tr("Turn the phone like a steering wheel"); Game.DPAD, Game.RETRO -> tr("Swipe left side for the D-pad"); else -> tr("Left side: stick") }, w * 0.3f, h * 0.95f, t)
    }

    // ---- Card games: your hand on the phone ----
    private val suitEmoji = arrayOf("🏆", "🪙", "🗡️", "🪵")
    private val suitColor = intArrayOf(0xFFE5383B.toInt(), 0xFFE0A800.toInt(), 0xFF3A86FF.toInt(), 0xFF2D9A4B.toInt())
    private fun rankLabel(r: Int) = when (r) { 1 -> "A"; 8 -> "🧑"; 9 -> "🐴"; 10 -> "🤴"; else -> r.toString() }
    private val cardRects = ArrayList<android.graphics.RectF>()
    private var newGameRect: android.graphics.RectF? = null

    private fun state(): org.json.JSONObject? = try { GameInput.phoneState?.let { org.json.JSONObject(it) } } catch (e: Exception) { null }

    private fun drawCards(c: Canvas, w: Float, h: Float) {
        c.drawColor(0xFF0B2E18.toInt())
        cardRects.clear(); newGameRect = null
        t.textAlign = Paint.Align.CENTER
        val st = state()
        t.color = Color.WHITE; t.textSize = h * 0.05f
        if (st == null) { c.drawText(tr("Waiting for the car screen…"), w / 2, h / 2, t); return }
        st.optJSONObject("menu")?.let { drawMenu(c, w, h, it); return }
        if (st.optString("game") == "burraco") { drawBurraco(c, w, h, st); return }
        val myTurn = st.optBoolean("turn")
        t.color = if (myTurn) 0xFFFFD23F.toInt() else 0xFFCFE8D6.toInt(); t.textSize = h * 0.048f
        c.drawText(st.optString("msg"), w / 2, h * 0.1f, t)
        st.optJSONObject("trump")?.let { tc ->
            t.color = 0xFFFFE9A8.toInt(); t.textSize = h * 0.04f
            c.drawText("${suitEmoji[tc.optInt("s")]} ${rankLabel(tc.optInt("r"))}   ·   ${st.optInt("deck")} 🂠", w / 2, h * 0.17f, t)
        }
        val hand = st.optJSONArray("hand") ?: org.json.JSONArray()
        val n = hand.length()
        val ch = h * 0.6f; val cw = ch * 0.64f; val gap = cw * 0.12f
        val total = n * cw + (n - 1).coerceAtLeast(0) * gap
        var x = (w - total) / 2; val y = h * 0.23f
        for (i in 0 until n) {
            val card = hand.getJSONObject(i); val s = card.optInt("s"); val r = card.optInt("r")
            val rect = android.graphics.RectF(x, y, x + cw, y + ch); cardRects.add(rect)
            p.style = Paint.Style.FILL; p.color = 0xFFFBF6EA.toInt()
            if (myTurn) p.setShadowLayer(cw * 0.12f, 0f, 0f, 0xFFFFD23F.toInt())
            c.drawRoundRect(rect, cw * 0.1f, cw * 0.1f, p); p.clearShadowLayer()
            t.color = suitColor[s]; t.textAlign = Paint.Align.LEFT; t.textSize = cw * 0.3f
            c.drawText(rankLabel(r), x + cw * 0.08f, y + cw * 0.34f, t)
            t.textAlign = Paint.Align.CENTER; t.textSize = cw * 0.5f
            c.drawText(suitEmoji[s], x + cw / 2, y + ch * 0.62f, t)
            x += cw + gap
        }
        t.textSize = h * 0.04f; t.color = 0xFF7FA88E.toInt()
        if (st.optBoolean("over")) {
            val bw = w * 0.36f; val bh = h * 0.12f; val bx = (w - bw) / 2; val by = h * 0.9f
            val rr = android.graphics.RectF(bx, by - bh / 2, bx + bw, by + bh / 2); newGameRect = rr
            p.style = Paint.Style.FILL; p.color = 0xFFE94560.toInt(); c.drawRoundRect(rr, bh / 2, bh / 2, p)
            t.color = Color.WHITE; t.textSize = bh * 0.45f; c.drawText(tr("New game"), w / 2, by + bh * 0.16f, t)
        } else c.drawText(if (myTurn) tr("Tap a card to play it") else tr("Wait for your turn"), w / 2, h * 0.93f, t)
    }

    // A simple list of buttons the game asks for (online lobby: players, accept/decline, rematch…)
    private val menuRects = ArrayList<Pair<android.graphics.RectF, String>>()

    private fun drawMenu(c: Canvas, w: Float, h: Float, m: org.json.JSONObject) {
        menuRects.clear()
        t.textAlign = Paint.Align.CENTER
        t.color = Color.WHITE; t.textSize = h * 0.05f
        c.drawText(m.optString("title"), w / 2, h * 0.1f, t)
        m.optString("note").takeIf { it.isNotEmpty() }?.let { t.color = 0xFF9C9EAD.toInt(); t.textSize = h * 0.036f; c.drawText(it, w / 2, h * 0.17f, t) }
        val items = m.optJSONArray("items") ?: org.json.JSONArray()
        // Up to 4 buttons in one column, then 2, then 3 columns; rows shrink so every button fits on screen.
        val n = minOf(items.length(), 24)
        val cols = if (n <= 4) 1 else if (n <= 10) 2 else 3
        val rows = (n + cols - 1) / cols
        val gap = h * 0.02f
        val bh = minOf(h * 0.12f, (h * 0.74f) / rows.coerceAtLeast(1) - gap)
        val bw = if (cols == 1) w * 0.6f else (w * 0.92f - (cols - 1) * w * 0.02f) / cols
        for (i in 0 until n) {
            val it = items.getJSONObject(i)
            val col = i % cols; val row = i / cols
            val x = if (cols == 1) (w - bw) / 2 else w * 0.04f + col * (bw + w * 0.02f)
            val y = h * 0.23f + row * (bh + gap)
            val r = android.graphics.RectF(x, y, x + bw, y + bh)
            menuRects.add(r to it.optString("id"))
            p.style = Paint.Style.FILL
            p.color = when (it.optString("style")) { "main" -> 0xFF1DB954.toInt(); "danger" -> 0xFFE94560.toInt(); "dim" -> 0xFF262935.toInt(); else -> 0xFF1F3FA8.toInt() }
            c.drawRoundRect(r, bh / 2, bh / 2, p)
            t.color = Color.WHITE; t.textSize = bh * 0.38f
            var label = it.optString("label"); while (t.measureText(label) > bw * 0.9f && label.length > 4) label = label.dropLast(2) + "…"
            c.drawText(label, r.centerX(), r.centerY() + bh * 0.13f, t)
        }
    }

    // ---------- Burraco: your hand, with several cards selected at once ----------
    private val burSel = LinkedHashSet<Int>()
    private val burCards = ArrayList<Pair<android.graphics.RectF, Int>>()
    private val burMelds = ArrayList<Pair<android.graphics.RectF, Int>>()
    private val burButtons = ArrayList<Pair<android.graphics.RectF, String>>()
    private val frSuit = arrayOf("♥", "♦", "♣", "♠", "🃏")
    private val frRank = arrayOf("", "A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K")
    private fun frColor(s: Int, r: Int) = if (s == 4) 0xFF7B2CBF.toInt() else if (r == 2) 0xFF7B2CBF.toInt() else if (s < 2) 0xFFD62839.toInt() else 0xFF1D1D1F.toInt()
    private fun frName(o: org.json.JSONObject) = if (o.optInt("s") == 4) "🃏" else frRank[o.optInt("r")] + frSuit[o.optInt("s")]

    private fun drawBurraco(c: Canvas, w: Float, h: Float, st: org.json.JSONObject) {
        burCards.clear(); burMelds.clear(); burButtons.clear()
        val phase = st.optString("phase") // draw | play | wait
        val hand = st.optJSONArray("hand") ?: org.json.JSONArray()
        val ids = (0 until hand.length()).map { hand.getJSONObject(it).optInt("id") }.toSet()
        burSel.retainAll(ids)
        // status lines
        t.textAlign = Paint.Align.LEFT
        t.color = if (st.optBoolean("error")) 0xFFFF8A80.toInt() else if (phase != "wait") 0xFFFFD23F.toInt() else 0xFFCFE8D6.toInt()
        t.textSize = h * 0.05f
        var m = st.optString("msg"); while (t.measureText(m) > w * 0.94f && m.length > 10) m = m.dropLast(2) + "…"
        c.drawText(m, w * 0.03f, h * 0.075f, t)
        t.color = 0xFF9FD8B4.toInt(); t.textSize = h * 0.036f
        val top = st.optJSONObject("top")
        c.drawText(st.optString("score") + "    ·    🂠 " + st.optInt("deck") + "    ·    " + tr("Pile") + " " + st.optInt("pile") + (top?.let { "  (" + frName(it) + ")" } ?: ""), w * 0.03f, h * 0.135f, t)
        // your side's melds: tap one to add the selected cards
        val melds = st.optJSONArray("melds") ?: org.json.JSONArray()
        var mx = w * 0.03f; var my = h * 0.17f; val mh = h * 0.085f
        t.textSize = mh * 0.48f
        for (i in 0 until melds.length()) {
            val mo = melds.getJSONObject(i); val cs = mo.optJSONArray("cards") ?: continue
            val names = (0 until cs.length()).map { frName(cs.getJSONObject(it)) }
            val label = (if (names.size > 5) names.first() + " … " + names.last() else names.joinToString(" ")) + "  ·" + names.size
            val cwid = t.measureText(label) + mh * 0.8f
            if (mx + cwid > w * 0.97f) { mx = w * 0.03f; my += mh * 1.15f }
            if (my > h * 0.36f) break
            val r = android.graphics.RectF(mx, my, mx + cwid, my + mh); burMelds.add(r to mo.optInt("i"))
            p.style = Paint.Style.FILL
            p.color = if (burSel.isNotEmpty() && phase == "play") 0xFF1F3FA8.toInt() else if (names.size >= 7) 0xFF6B5310.toInt() else 0xFF1E4D33.toInt()
            c.drawRoundRect(r, mh * 0.3f, mh * 0.3f, p)
            if (names.size >= 7) { p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = if (mo.optBoolean("clean")) 0xFFFFD23F.toInt() else 0xFFFFB347.toInt(); c.drawRoundRect(r, mh * 0.3f, mh * 0.3f, p) }
            t.color = Color.WHITE; c.drawText(label, mx + mh * 0.4f, my + mh * 0.66f, t)
            mx += cwid + mh * 0.3f
        }
        if (melds.length() == 0) { t.color = 0xFF5F8A70.toInt(); c.drawText(tr("Your melds will appear here. Select cards, then tap a meld to add to it."), w * 0.03f, my + mh * 0.66f, t) }
        // the hand
        val n = hand.length()
        val rows = if (n > 16) 2 else 1
        val perRow = (n + rows - 1) / rows
        val ch = if (rows == 1) h * 0.34f else h * 0.22f; val cw = ch * 0.66f
        val areaTop = h * 0.40f
        for (row in 0 until rows) {
            val from = row * perRow; val to = minOf(n, from + perRow); val k = to - from
            if (k <= 0) continue
            val step = if (k > 1) minOf(cw * 1.04f, (w * 0.94f - cw) / (k - 1)) else 0f
            var x = (w - (cw + step * (k - 1))) / 2
            val y0 = areaTop + row * (ch + h * 0.02f) + h * 0.03f
            for (i in from until to) {
                val o = hand.getJSONObject(i); val id = o.optInt("id"); val sel = id in burSel
                val y = if (sel) y0 - h * 0.035f else y0
                val r = android.graphics.RectF(x, y, x + cw, y + ch)
                burCards.add(r to id)
                p.style = Paint.Style.FILL; p.color = 0xFFFBF8F1.toInt()
                if (sel) p.setShadowLayer(cw * 0.15f, 0f, 0f, 0xFFFFD23F.toInt())
                c.drawRoundRect(r, cw * 0.1f, cw * 0.1f, p); p.clearShadowLayer()
                p.style = Paint.Style.STROKE; p.strokeWidth = if (sel) 5f else 1.5f; p.color = if (sel) 0xFFFFD23F.toInt() else 0x55000000
                c.drawRoundRect(r, cw * 0.1f, cw * 0.1f, p)
                val s = o.optInt("s"); val rk = o.optInt("r")
                t.color = frColor(s, rk); t.textAlign = Paint.Align.LEFT
                if (s == 4) { t.textSize = cw * 0.4f; c.drawText("🃏", x + cw * 0.06f, y + cw * 0.45f, t) }
                else {
                    t.textSize = cw * 0.36f; c.drawText(frRank[rk], x + cw * 0.06f, y + cw * 0.38f, t)
                    t.textSize = cw * 0.34f; c.drawText(frSuit[s], x + cw * 0.06f, y + cw * 0.76f, t)
                }
                x += step
            }
        }
        // buttons
        fun button(id: String, label: String, enabled: Boolean, color: Int, x: Float, bw: Float) {
            val by = h * 0.83f; val bh = h * 0.13f
            val r = android.graphics.RectF(x, by, x + bw, by + bh)
            p.style = Paint.Style.FILL; p.color = if (enabled) color else 0xFF262935.toInt()
            c.drawRoundRect(r, bh / 2, bh / 2, p)
            t.textAlign = Paint.Align.CENTER; t.color = if (enabled) Color.WHITE else 0xFF6B7080.toInt(); t.textSize = bh * 0.36f
            var lb = label; while (t.measureText(lb) > bw * 0.9f && lb.length > 4) lb = lb.dropLast(2) + "…"
            c.drawText(lb, r.centerX(), r.centerY() + bh * 0.13f, t)
            if (enabled) burButtons.add(r to id)
        }
        val k = burSel.size
        when (phase) {
            "draw" -> {
                button("draw", tr("Draw from the deck"), true, 0xFF1F3FA8.toInt(), w * 0.03f, w * 0.45f)
                button("pile", tr("Take the pile") + " (" + st.optInt("pile") + ")", st.optInt("pile") > 0, 0xFF2D6A4F.toInt(), w * 0.52f, w * 0.45f)
            }
            "play" -> {
                button("meld", tr("Meld") + if (k > 0) " ($k)" else "", k >= 3, 0xFF1DB954.toInt(), w * 0.03f, w * 0.3f)
                button("discard", tr("Discard") + if (st.optBoolean("canClose")) " · " + tr("close") else "", k == 1, 0xFFE94560.toInt(), w * 0.35f, w * 0.3f)
                button("clear", tr("Clear"), k > 0, 0xFF3A3F55.toInt(), w * 0.67f, w * 0.3f)
            }
            else -> {
                t.textAlign = Paint.Align.CENTER; t.color = 0xFF7FA88E.toInt(); t.textSize = h * 0.045f
                c.drawText(tr("Wait for your turn. You can already pick cards."), w / 2, h * 0.9f, t)
                button("clear", tr("Clear"), k > 0, 0xFF3A3F55.toInt(), w * 0.78f, w * 0.19f)
            }
        }
    }

    private fun burracoTouch(e: MotionEvent) {
        if (e.actionMasked != MotionEvent.ACTION_UP) return
        fun send(o: org.json.JSONObject) { GameInput.sendToCar?.invoke(o.toString()) }
        val sel = org.json.JSONArray(burSel.toList())
        burButtons.firstOrNull { it.first.contains(e.x, e.y) }?.let { (_, id) ->
            act.vibrate(20)
            when (id) {
                "draw" -> send(org.json.JSONObject().put("act", "draw"))
                "pile" -> send(org.json.JSONObject().put("act", "pile"))
                "meld" -> { send(org.json.JSONObject().put("act", "meld").put("cards", sel)); burSel.clear() }
                "discard" -> { send(org.json.JSONObject().put("act", "discard").put("card", burSel.first())); burSel.clear() }
                "clear" -> burSel.clear()
            }
            invalidate(); return
        }
        if (burSel.isNotEmpty()) burMelds.firstOrNull { it.first.contains(e.x, e.y) }?.let { (_, i) ->
            act.vibrate(25); send(org.json.JSONObject().put("act", "attach").put("meld", i).put("cards", sel)); burSel.clear(); invalidate(); return
        }
        // cards overlap: the last drawn is on top
        burCards.lastOrNull { it.first.contains(e.x, e.y) }?.let { (_, id) ->
            act.vibrate(12); if (!burSel.remove(id)) burSel.add(id); invalidate()
        }
    }

    private fun cardsTouch(e: MotionEvent) {
        if (state()?.optString("game") == "burraco" && state()?.has("menu") != true) { burracoTouch(e); return }
        if (e.actionMasked != MotionEvent.ACTION_UP) return
        if (state()?.has("menu") == true) {
            menuRects.firstOrNull { it.first.contains(e.x, e.y) }?.let { (_, id) ->
                act.vibrate(20); GameInput.sendToCar?.invoke(org.json.JSONObject().put("pick", id).toString())
            }
            return
        }
        newGameRect?.let { if (it.contains(e.x, e.y)) { act.vibrate(20); GameInput.sendToCar?.invoke("{\"new\":true}"); return } }
        val st = state() ?: return
        if (!st.optBoolean("turn")) return
        cardRects.forEachIndexed { i, r -> if (r.contains(e.x, e.y)) { act.vibrate(25); GameInput.sendToCar?.invoke("{\"play\":$i}"); return } }
    }

    // ---------- game picker: small tiles with an icon, grouped by kind, scrolls up and down ----------
    private var pickScroll = 0f
    private var pickMax = 0f
    private var pickDownY = 0f; private var pickLastY = 0f; private var pickDragging = false
    private val pickRects = ArrayList<Pair<android.graphics.RectF, Any>>() // Game, Friends.Friend or ADD
    private val infoRects = ArrayList<Pair<android.graphics.RectF, Game>>() // the "i" on each game tile
    private val ADD = "add"
    private val RETRO_LIB = "retrolib"
    private fun pickHeader() = height * (if (width > height) 0.2f else 0.16f)

    /** Up to [maxLines] lines of [text] in [width] (last one ends with … if it doesn't fit). */
    private fun wrap(text: String, paint: Paint, width: Float, maxLines: Int): List<String> {
        val out = ArrayList<String>(); var rest = text.trim()
        while (rest.isNotEmpty() && out.size < maxLines) {
            var n = paint.breakText(rest, true, width, null)
            if (n < rest.length) { val sp = rest.lastIndexOf(' ', n); if (sp > 0) n = sp }
            var line = rest.substring(0, n).trim(); rest = rest.substring(n).trim()
            if (out.size == maxLines - 1 && rest.isNotEmpty()) {
                while (line.isNotEmpty() && paint.measureText("$line…") > width) line = line.dropLast(1)
                line = "$line…"; rest = ""
            }
            out.add(line)
        }
        return out
    }

    /** One picker tile: an icon in a soft circle, a title and up to two lines of text. */
    private fun tile(c: Canvas, r: android.graphics.RectF, color: Int, icon: String, title: String, text: String) {
        val th = r.height(); val tw = r.width(); val x = r.left; val ty = r.top
        p.style = Paint.Style.FILL; p.color = color
        c.drawRoundRect(r, th * 0.16f, th * 0.16f, p)
        if (tw < th * 2.6f) { // narrow tile (phone held upright): icon on top, then the words across the whole width
            val pad = tw * 0.08f; val ic = th * 0.16f; val icx = x + pad + ic; val icy = ty + pad + ic
            p.color = 0x33FFFFFF; c.drawCircle(icx, icy, ic, p)
            t.textAlign = Paint.Align.CENTER; t.textSize = ic * 1.05f; t.color = Color.WHITE
            c.drawText(icon, icx, icy + ic * 0.38f, t)
            val textW = tw - 2 * pad
            t.textAlign = Paint.Align.LEFT; t.typeface = Typeface.DEFAULT_BOLD; t.textSize = if (text.isEmpty()) th * 0.17f else th * 0.15f
            while (t.measureText(title) > textW && t.textSize > th * 0.09f) t.textSize *= 0.93f
            val titleY = icy + ic + th * (if (text.isEmpty()) 0.27f else 0.2f)
            c.drawText(title, x + pad, titleY, t)
            t.typeface = Typeface.DEFAULT; t.textSize = th * 0.1f; t.color = 0xDDFFFFFF.toInt()
            wrap(text, t, textW, 2).forEachIndexed { k, line -> c.drawText(line, x + pad, titleY + th * 0.15f + k * th * 0.125f, t) }
            t.typeface = Typeface.DEFAULT_BOLD
            return
        }
        val ic = th * 0.36f; val icx = x + th * 0.5f; val icy = ty + th / 2
        p.color = 0x33FFFFFF; c.drawCircle(icx, icy, ic, p)
        t.textAlign = Paint.Align.CENTER; t.textSize = ic * 1.05f; t.color = Color.WHITE
        c.drawText(icon, icx, icy + ic * 0.38f, t)
        val tx = x + th; val textW = tw - th - th * 0.12f
        t.textAlign = Paint.Align.LEFT; t.typeface = Typeface.DEFAULT_BOLD; t.textSize = th * (if (text.isEmpty()) 0.23f else 0.2f)
        while (t.measureText(title) > textW && t.textSize > th * 0.12f) t.textSize *= 0.93f
        c.drawText(title, tx, ty + th * (if (text.isEmpty()) 0.58f else 0.38f), t)
        t.typeface = Typeface.DEFAULT; t.textSize = th * 0.12f; t.color = 0xDDFFFFFF.toInt()
        wrap(text, t, textW, 2).forEachIndexed { k, line -> c.drawText(line, tx, ty + th * 0.6f + k * th * 0.15f, t) }
        t.typeface = Typeface.DEFAULT_BOLD
    }

    /** The "i" in a game tile's top-right corner. */
    private fun info(c: Canvas, r: android.graphics.RectF, g: Game) {
        val s = r.height() * 0.13f; val cx = r.right - s * 1.5f; val cy = r.top + s * 1.5f
        p.style = Paint.Style.FILL; p.color = 0x44FFFFFF; c.drawCircle(cx, cy, s, p)
        t.textAlign = Paint.Align.CENTER; t.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC); t.textSize = s * 1.3f; t.color = Color.WHITE
        c.drawText("i", cx, cy + s * 0.45f, t); t.typeface = Typeface.DEFAULT_BOLD
        // A finger-sized place to tap, bigger than the circle.
        infoRects.add(android.graphics.RectF(cx - s * 2.2f, cy - s * 2.2f, cx + s * 2.2f, cy + s * 2.2f) to g)
    }

    private fun drawPicker(c: Canvas, w: Float, h: Float) {
        val land = w > h
        val cols = if (land) 4 else 2
        val m = w * 0.03f; val gap = w * 0.02f
        val tw = (w - 2 * m - (cols - 1) * gap) / cols
        val th = if (land) h * 0.16f else tw * 0.82f
        val headH = if (land) h * 0.065f else h * 0.04f
        // tiles (drawn first, under the fixed header)
        pickRects.clear(); infoRects.clear()
        c.save(); c.clipRect(0f, pickHeader(), w, h)
        var y = pickHeader() + h * 0.01f - pickScroll
        // The flagship game, big at the top
        Games.byId("kart")?.let { g ->
            val kh = if (land) th * 1.35f else tw * 0.55f
            val r = android.graphics.RectF(m, y, w - m, y + kh)
            pickRects.add(r to g)
            tile(c, r, g.color, g.icon, g.title, Games.modes(g))
            info(c, r, g)
            y += kh + gap + h * 0.01f
        }
        // Friends: who is online, and a tile to add one
        run {
            t.textAlign = Paint.Align.LEFT; t.color = 0xFF9C9EAD.toInt(); t.textSize = headH * 0.5f
            val mine = Friends.all(context)
            val n = mine.count { Hub.peerByCode(it.code) != null }
            c.drawText(tr("Friends").uppercase() + if (n > 0) "  ·  " + tr("%1\$s online", n) else "", m, y + headH * 0.7f, t)
            y += headH
            val friends = mine.sortedWith(compareBy({ f -> Hub.peerByCode(f.code)?.let { if (it.busy) 1 else 0 } ?: 2 }, { it.name.lowercase() }))
            val items: List<Any> = friends + ADD
            items.forEachIndexed { i, it ->
                val x = m + (i % cols) * (tw + gap); val ty = y + (i / cols) * (th + gap)
                val r = android.graphics.RectF(x, ty, x + tw, ty + th)
                pickRects.add(r to it)
                if (it is Friends.Friend) {
                    val peer = Hub.peerByCode(it.code)
                    val (color, icon, line) = when {
                        peer == null -> Triple(0xFF262935.toInt(), "💤", tr("Offline"))
                        peer.busy -> Triple(0xFF5A4A12.toInt(), "🎮", tr("Playing"))
                        else -> Triple(0xFF146B3A.toInt(), "🟢", tr("Online · tap to play"))
                    }
                    tile(c, r, color, icon, peer?.name ?: it.name, line)
                } else tile(c, r, 0xFF1A2A4A.toInt(), "➕", tr("Add friend"), tr("Friend code %1\$s", Friends.pretty(Friends.myCode(context))))
            }
            y += ((items.size + cols - 1) / cols) * (th + gap) + h * 0.015f
        }
        for (genre in Game.GENRES) {
            if (genre == Game.CONSOLE) continue // the retro console has its own row on Layby's home screen
            val games = Games.ALL.filter { it.genre == genre && it.id != "kart" }
            if (games.isEmpty()) continue
            t.textAlign = Paint.Align.LEFT; t.color = 0xFF9C9EAD.toInt(); t.textSize = headH * 0.5f
            c.drawText(Game.genreTitle(genre).uppercase(), m, y + headH * 0.7f, t)
            y += headH
            val items: List<Any> = if (genre == Game.CONSOLE) games + RETRO_LIB else games
            items.forEachIndexed { i, g ->
                val x = m + (i % cols) * (tw + gap); val ty = y + (i / cols) * (th + gap)
                val r = android.graphics.RectF(x, ty, x + tw, ty + th)
                pickRects.add(r to g)
                // Just the game's name: what it is and who can play are one tap away, on the "i".
                if (g is Game) { tile(c, r, g.color, g.icon, if (g.genre == Game.ONLINE) g.title.substringAfter(" · ") else g.title, ""); info(c, r, g) }
                else tile(c, r, 0xFF1A2A4A.toInt(), "📁", tr("My retro games"), tr("%1\$s games · tap to add", Retro.all(context).size))
            }
            y += ((items.size + cols - 1) / cols) * (th + gap) + h * 0.015f
        }
        pickMax = (y + pickScroll - h + h * 0.03f).coerceAtLeast(0f)
        c.restore()
        // fixed header
        p.style = Paint.Style.FILL; p.color = 0xFF070A14.toInt(); c.drawRect(0f, 0f, w, pickHeader(), p)
        val hh = pickHeader()
        if (land) {
            t.textAlign = Paint.Align.LEFT; t.color = Color.WHITE; t.textSize = h * 0.06f
            c.drawText(tr("Games on the car screen"), m, hh * 0.48f, t)
            t.typeface = Typeface.DEFAULT; t.textSize = h * 0.034f; t.color = 0xFF9C9EAD.toInt()
            c.drawText(tr("Tap a game to start it on the car. This phone becomes the controller."), m, hh * 0.8f, t)
            t.typeface = Typeface.DEFAULT_BOLD
            t.textAlign = Paint.Align.RIGHT; t.color = 0xFF2EF2FF.toInt(); t.textSize = h * 0.04f
            c.drawText("🌐 " + Games.onlineName(context) + "  ✎", w - m, hh * 0.48f, t)
        } else {
            // Upright: title, then your online name, then the hint on up to two lines.
            t.textAlign = Paint.Align.LEFT; t.color = Color.WHITE; t.textSize = w * 0.06f
            while (t.measureText(tr("Games on the car screen")) > w - 2 * m && t.textSize > w * 0.04f) t.textSize *= 0.95f
            c.drawText(tr("Games on the car screen"), m, hh * 0.36f, t)
            t.color = 0xFF2EF2FF.toInt(); t.textSize = w * 0.042f
            c.drawText("🌐 " + Games.onlineName(context) + "  ✎", m, hh * 0.58f, t)
            t.typeface = Typeface.DEFAULT; t.textSize = w * 0.034f; t.color = 0xFF9C9EAD.toInt()
            wrap(tr("Tap a game to start it on the car. This phone becomes the controller."), t, w - 2 * m, 2)
                .forEachIndexed { k, line -> c.drawText(line, m, hh * 0.76f + k * w * 0.042f, t) }
            t.typeface = Typeface.DEFAULT_BOLD
        }
        t.textAlign = Paint.Align.CENTER
        // a thin bar on the right when there is more to scroll
        if (pickMax > 0) {
            val track = h - pickHeader(); val bar = track * (track / (track + pickMax))
            val by = pickHeader() + (track - bar) * (pickScroll / pickMax)
            p.color = 0x552EF2FF; c.drawRoundRect(w - w * 0.008f, by, w - w * 0.003f, by + bar, 6f, 6f, p)
        }
    }

    /** Taps start a game, drags scroll the list. */
    private fun pickerTouch(e: MotionEvent) {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { pickDownY = e.y; pickLastY = e.y; pickDragging = false }
            MotionEvent.ACTION_MOVE -> {
                if (!pickDragging && kotlin.math.abs(e.y - pickDownY) > height * 0.025f) pickDragging = true
                if (pickDragging) { pickScroll = (pickScroll - (e.y - pickLastY)).coerceIn(0f, pickMax); pickLastY = e.y; invalidate() }
            }
            MotionEvent.ACTION_UP -> {
                if (pickDragging) return
                val onName = if (width > height) e.y < pickHeader() * 0.65f && e.x > width * 0.6f else e.y > pickHeader() * 0.42f && e.y < pickHeader() * 0.66f
                if (onName) { act.editOnlineName(); return }
                if (e.y < pickHeader()) return
                infoRects.firstOrNull { it.first.contains(e.x, e.y) }?.let { (_, g) -> act.vibrate(10); act.gameInfo(g); return }
                pickRects.firstOrNull { it.first.contains(e.x, e.y) }?.let { (_, item) ->
                    act.vibrate(20)
                    when (item) { is Game -> act.startGame(item); is Friends.Friend -> act.friendTapped(item); ADD -> act.addFriend(); RETRO_LIB -> act.startActivity(android.content.Intent(act, RetroLibraryActivity::class.java)) }
                }
            }
        }
    }

    private fun drawStick(c: Canvas, dpad: Boolean) {
        val r = min(width, height) * 0.2f
        val bx = if (stickId >= 0) sx else width * 0.24f; val by = if (stickId >= 0) sy else height * 0.6f
        p.style = Paint.Style.STROKE; p.strokeWidth = 5f; p.color = 0x552EF2FF
        c.drawCircle(bx, by, r, p)
        if (dpad) { // a cross to show it's a D-pad
            p.style = Paint.Style.FILL; p.color = 0x332EF2FF
            c.drawRoundRect(bx - r * 0.28f, by - r * 0.9f, bx + r * 0.28f, by + r * 0.9f, 12f, 12f, p)
            c.drawRoundRect(bx - r * 0.9f, by - r * 0.28f, bx + r * 0.9f, by + r * 0.28f, 12f, 12f, p)
        }
        val kx = bx + GameInput.x * r; val ky = by + GameInput.y * r
        p.style = Paint.Style.FILL; p.color = CYAN; p.setShadowLayer(r * 0.3f, 0f, 0f, CYAN)
        c.drawCircle(kx, ky, r * 0.38f, p); p.clearShadowLayer()
    }

    private fun drawWheel(c: Canvas, x: Float, y: Float, r: Float) {
        c.save(); c.rotate(tilt * 90f, x, y)
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.14f; p.color = CYAN; p.setShadowLayer(r * 0.1f, 0f, 0f, CYAN)
        c.drawCircle(x, y, r, p); p.clearShadowLayer()
        p.strokeWidth = r * 0.1f
        c.drawLine(x - r, y, x + r, y, p); c.drawLine(x, y, x, y + r, p)
        p.style = Paint.Style.FILL; p.color = PINK; c.drawCircle(x, y - r, r * 0.09f, p)
        c.restore()
    }

    // Retro pad: shoulder buttons in the top corners (only on consoles that have them), Select and Start in the middle.
    private fun retroRects(): List<Pair<Int, android.graphics.RectF>> {
        val w = width.toFloat(); val h = height.toFloat(); val bw = w * 0.16f; val bh = h * 0.11f
        val sw = w * 0.11f; val sh = h * 0.075f; val sy = h * 0.83f
        val shoulders = skin()?.shoulders ?: true
        return (if (shoulders) listOf(
            4 to android.graphics.RectF(w * 0.02f, h * 0.14f, w * 0.02f + bw, h * 0.14f + bh),
            8 to android.graphics.RectF(w * 0.98f - bw, h * 0.14f, w * 0.98f, h * 0.14f + bh),
        ) else emptyList()) + listOf(
            32 to android.graphics.RectF(w * 0.5f - sw - w * 0.015f, sy, w * 0.5f - w * 0.015f, sy + sh),
            16 to android.graphics.RectF(w * 0.5f + w * 0.015f, sy, w * 0.5f + sw + w * 0.015f, sy + sh),
        )
    }

    /**
     * The pad dressed like the console whose game plays on the car: its body colour, the colour of its buttons and
     * which buttons it has. Colours and layout only, no names or logos.
     */
    private class Skin(val body: Int, val body2: Int, val face: Int?, val dpad: Int, val ab: Int, val abText: Int,
                       val small: Int, val text: Int, val shoulder: Int, val shoulders: Boolean)

    private fun skin(): Skin? = when (GameInput.retroSystem) {
        "gba" -> Skin(0xFF5146B0.toInt(), 0xFF2E2672.toInt(), null, 0xFF2A2A33.toInt(), 0xFF2C2C36.toInt(), 0xFFD8D6EC.toInt(),
            0xFF26262F.toInt(), 0xFFDCD8FA.toInt(), 0xFF9A97B4.toInt(), true)
        "gb" -> Skin(0xFFD4D2CA.toInt(), 0xFFB4B2AA.toInt(), null, 0xFF1E1E22.toInt(), 0xFF9C2457.toInt(), 0xFFF3E9EE.toInt(),
            0xFF8C8A84.toInt(), 0xFF2B2E6E.toInt(), 0xFF8C8A84.toInt(), false)
        "gbc" -> Skin(0xFF7454BC.toInt(), 0xFF46308A.toInt(), null, 0xFF1E1E26.toInt(), 0xFF24242E.toInt(), 0xFFE4DEF5.toInt(),
            0xFF2A2A35.toInt(), 0xFFEDE6FF.toInt(), 0xFF2A2A35.toInt(), false)
        "nes" -> Skin(0xFFCBCBCB.toInt(), 0xFFA6A6A6.toInt(), 0xFF1B1B1B.toInt(), 0xFF101010.toInt(), 0xFFC8102E.toInt(), 0xFFFFFFFF.toInt(),
            0xFF101010.toInt(), 0xFFC8102E.toInt(), 0xFF101010.toInt(), false)
        else -> null
    }

    /** Where the drawn cross is: the D-pad works around this point (pressing an arm moves that way at once). */
    private fun dpadCenter() = floatArrayOf(width * 0.22f, height * 0.58f)

    private fun drawRetroSkin(c: Canvas, w: Float, h: Float, k: Skin) {
        // Body, with a soft light from the top like moulded plastic.
        p.style = Paint.Style.FILL
        p.shader = android.graphics.LinearGradient(0f, 0f, 0f, h, k.body, k.body2, android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p); p.shader = null
        k.face?.let { f -> p.color = f; val m = min(w, h) * 0.06f; c.drawRoundRect(m, h * 0.2f, w - m, h - m, m, m, p) }
        // Shoulder buttons
        for ((b, r) in retroRects()) if (b == 4 || b == 8) {
            val on = GameInput.k and b != 0
            p.color = if (on) lighten(k.shoulder, 0.3f) else k.shoulder
            p.setShadowLayer(r.height() * 0.18f, 0f, r.height() * 0.08f, 0x66000000)
            c.drawRoundRect(r, r.height() * 0.45f, r.height() * 0.45f, p); p.clearShadowLayer()
            t.color = k.text; t.textSize = r.height() * 0.42f; c.drawText(retroLabel(b), r.centerX(), r.centerY() + t.textSize * 0.35f, t)
        }
        // Cross pad: a fixed cross; the arm being pressed lights up.
        val (dx, dy) = dpadCenter().let { it[0] to it[1] }
        val r = min(w, h) * 0.2f; val arm = r * 0.34f
        p.color = k.dpad; p.setShadowLayer(r * 0.12f, 0f, r * 0.06f, 0x88000000)
        c.drawRoundRect(dx - arm, dy - r, dx + arm, dy + r, arm * 0.35f, arm * 0.35f, p)
        c.drawRoundRect(dx - r, dy - arm, dx + r, dy + arm, arm * 0.35f, arm * 0.35f, p); p.clearShadowLayer()
        p.color = lighten(k.dpad, 0.35f)
        if (GameInput.y < -0.4f) c.drawRoundRect(dx - arm, dy - r, dx + arm, dy - arm, arm * 0.35f, arm * 0.35f, p)
        if (GameInput.y > 0.4f) c.drawRoundRect(dx - arm, dy + arm, dx + arm, dy + r, arm * 0.35f, arm * 0.35f, p)
        if (GameInput.x < -0.4f) c.drawRoundRect(dx - r, dy - arm, dx - arm, dy + arm, arm * 0.35f, arm * 0.35f, p)
        if (GameInput.x > 0.4f) c.drawRoundRect(dx + arm, dy - arm, dx + r, dy + arm, arm * 0.35f, arm * 0.35f, p)
        p.color = lighten(k.dpad, 0.12f); c.drawCircle(dx, dy, arm * 0.45f, p)
        // A and B
        for ((at, label, down) in listOf(Triple(aCenter(), "A", GameInput.a), Triple(bCenter(), "B", GameInput.b))) {
            val br = btnR() * 0.85f
            p.color = if (down) lighten(k.ab, 0.3f) else k.ab
            if (!down) p.setShadowLayer(br * 0.25f, 0f, br * 0.12f, 0x88000000)
            c.drawCircle(at[0], at[1], br, p); p.clearShadowLayer()
            p.color = 0x22FFFFFF; c.drawCircle(at[0] - br * 0.2f, at[1] - br * 0.25f, br * 0.45f, p) // a highlight
            t.color = k.text; t.textSize = br * 0.55f
            c.drawText(label, at[0] + br * 0.95f, at[1] + br * 1.25f, t)
        }
        // Select and Start: small pills with their names underneath.
        for ((b, rr) in retroRects()) if (b == 16 || b == 32) {
            val on = GameInput.k and b != 0
            val pill = android.graphics.RectF(rr.left + rr.width() * 0.12f, rr.top, rr.right - rr.width() * 0.12f, rr.top + rr.height() * 0.42f)
            p.color = if (on) lighten(k.small, 0.35f) else k.small
            c.drawRoundRect(pill, pill.height() / 2, pill.height() / 2, p)
            t.color = k.text; t.textSize = rr.height() * 0.34f
            c.drawText(retroLabel(b), rr.centerX(), rr.bottom, t)
        }
    }

    private fun lighten(c: Int, f: Float) = Color.rgb(
        (Color.red(c) + (255 - Color.red(c)) * f).toInt(), (Color.green(c) + (255 - Color.green(c)) * f).toInt(), (Color.blue(c) + (255 - Color.blue(c)) * f).toInt())
    private fun retroLabel(b: Int) = when (b) { 4 -> "L"; 8 -> "R"; 32 -> "SELECT"; else -> "START" }

    private fun drawRetroExtras(c: Canvas) {
        for ((b, r) in retroRects()) {
            val on = GameInput.k and b != 0
            p.style = Paint.Style.FILL; p.color = if (on) CYAN else 0xFF262A3A.toInt()
            c.drawRoundRect(r, r.height() / 2, r.height() / 2, p)
            t.color = if (on) 0xFF070A14.toInt() else Color.WHITE; t.textSize = r.height() * (if (b >= 16) 0.36f else 0.5f)
            c.drawText(retroLabel(b), r.centerX(), r.centerY() + t.textSize * 0.35f, t)
        }
    }

    private fun drawButton(c: Canvas, at: FloatArray, label: String, color: Int, down: Boolean) {
        val r = btnR()
        p.style = Paint.Style.FILL; p.color = if (down) color else (color and 0x00FFFFFF) or 0x66000000
        if (down) p.setShadowLayer(r * 0.5f, 0f, 0f, color)
        c.drawCircle(at[0], at[1], r, p); p.clearShadowLayer()
        t.textSize = r * 0.8f; t.color = Color.WHITE
        c.drawText(label, at[0], at[1] + r * 0.28f, t)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val g = game
        if (g == null) { pickerTouch(e); return true }
        if (g.mode == Game.CARDS) { cardsTouch(e); return true }
        val i = e.actionIndex
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> down(e.getPointerId(i), e.getX(i), e.getY(i), g)
            MotionEvent.ACTION_MOVE -> for (k in 0 until e.pointerCount) if (e.getPointerId(k) == stickId) moveStick(e.getX(k), e.getY(k), g)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> up(e.getPointerId(i))
            MotionEvent.ACTION_CANCEL -> { stickId = -1; buttonIds.clear(); GameInput.set(if (g.mode == Game.TILT) GameInput.x else 0f, 0f, false, false, 0) }
        }
        invalidate(); return true
    }

    private fun hit(at: FloatArray, x: Float, y: Float) = hypot(x - at[0], y - at[1]) < btnR() * 1.25f

    private fun down(id: Int, x: Float, y: Float, g: Game) {
        when {
            g.mode == Game.RETRO && retroRects().any { it.second.contains(x, y) } -> {
                val b = retroRects().first { it.second.contains(x, y) }.first
                buttonIds[id] = ('0' + b); GameInput.set(k = GameInput.k or b); act.vibrate(14)
            }
            hit(aCenter(), x, y) -> { buttonIds[id] = 'A'; GameInput.set(a = true); act.vibrate(18) }
            hit(bCenter(), x, y) -> { buttonIds[id] = 'B'; GameInput.set(b = true); act.vibrate(18) }
            x < width * 0.55f && g.mode != Game.TILT && stickId < 0 -> {
                stickId = id
                // With a console's look the cross is drawn in one place: directions count from its centre.
                if (g.mode == Game.RETRO && skin() != null) { val d = dpadCenter(); sx = d[0]; sy = d[1] } else { sx = x; sy = y }
                moveStick(x, y, g)
            }
        }
    }

    private fun moveStick(x: Float, y: Float, g: Game) {
        val r = min(width, height) * 0.2f
        var dx = (x - sx) / r; var dy = (y - sy) / r
        val len = hypot(dx, dy); if (len > 1f) { dx /= len; dy /= len }
        if (g.mode == Game.RETRO) { // console D-pad: 8 directions (diagonals matter in old games)
            if (max(abs(dx), abs(dy)) < 0.35f) { dx = 0f; dy = 0f }
            else { val ang = kotlin.math.atan2(dy, dx); val oct = Math.round(ang / (Math.PI / 4)).toInt()
                dx = listOf(1f, 1f, 0f, -1f, -1f, -1f, 0f, 1f)[(oct + 8) % 8]; dy = listOf(0f, 1f, 1f, 1f, 0f, -1f, -1f, -1f)[(oct + 8) % 8] }
            val d = "$dx,$dy"; if (d != lastDir && (dx != 0f || dy != 0f)) act.vibrate(10); lastDir = d
        } else if (g.mode == Game.DPAD) { // snap to 4 directions
            if (max(abs(dx), abs(dy)) < 0.35f) { dx = 0f; dy = 0f }
            else if (abs(dx) > abs(dy)) { dx = if (dx > 0) 1f else -1f; dy = 0f } else { dy = if (dy > 0) 1f else -1f; dx = 0f }
            val d = "$dx,$dy"; if (d != lastDir && (dx != 0f || dy != 0f)) act.vibrate(10); lastDir = d
        }
        GameInput.set(x = dx, y = dy)
    }

    private fun up(id: Int) {
        when (val ch = buttonIds.remove(id)) {
            'A' -> GameInput.set(a = false)
            'B' -> GameInput.set(b = false)
            null -> if (id == stickId) { stickId = -1; lastDir = ""; GameInput.set(x = 0f, y = 0f) }
            else -> GameInput.set(k = GameInput.k and (ch - '0').inv()) // a retro pad button (L/R/Start/Select)
        }
    }
}
