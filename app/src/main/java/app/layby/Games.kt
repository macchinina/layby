package app.layby

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat

/** A game shown on the car screen and played with the phone as the controller. */
data class Game(val id: String, val title: String, val blurb: String, val mode: String, val color: Int, val icon: String = "🎮", val genre: String = ARCADE) {
    companion object {
        /** Controller layouts on the phone. */
        const val DPAD = "dpad"     // D-pad + A/B
        const val STICK = "stick"   // analogue stick + A/B
        const val TILT = "tilt"     // hold the phone like a wheel + A/B
        const val CARDS = "cards"   // your hand of cards on the phone, the table on the car
        const val RETRO = "retro"   // a console pad: D-pad, A/B, L/R, Start/Select

        /** Groups on the phone's game picker, in this order. */
        const val ONLINE = "online"; const val CARD = "card"; const val ARCADE = "arcade"; const val BOARD = "board"; const val CONSOLE = "console"
        val GENRES = listOf(ONLINE, CARD, ARCADE, BOARD, CONSOLE)
        fun genreTitle(g: String) = when (g) { ONLINE -> tr("Play online"); CARD -> tr("Card games"); BOARD -> tr("Board games"); CONSOLE -> tr("Retro console"); else -> tr("Arcade") }
    }
}

object Games {
    val ALL = listOf(
        // The flagship: first on the list and shown big at the top of the phone's game picker.
        Game("kart", tr("Layby Grand Prix"), tr("Kart racing on 5 circuits. Cup, computer rivals, or online with up to 4 phones."), Game.TILT, 0xFFE4372E.toInt(), "🏁", Game.ARCADE),
        Game("online", tr("Online · Four in a row"), tr("Challenge Layby players anywhere, live."), Game.DPAD, 0xFF5A1050.toInt(), "🔴", Game.ONLINE),
        Game("onlinebriscola", tr("Online · Briscola"), tr("Briscola against a real person. Each hand on its own phone."), Game.CARDS, 0xFF2D6A4F.toInt(), "🃏", Game.ONLINE),
        Game("burraco", tr("Burraco"), tr("The Italian rummy, for 2 or 4. Against the computer or online."), Game.CARDS, 0xFF7A1F3D.toInt(), "♠️", Game.CARD),
        Game("briscola", tr("Briscola"), tr("The Italian card game. Your hand is on the phone."), Game.CARDS, 0xFF1E6B3A.toInt(), "🪙", Game.CARD),
        Game("racer", tr("Tilt racer"), tr("Steer by turning the phone. A boost, B brake."), Game.TILT, 0xFFE94560.toInt(), "🏎️", Game.ARCADE),
        Game("frontline", tr("Frontline"), tr("Take the flags with your squad, 5 vs 5. Stick to move, A to shoot, B for a grenade."), Game.STICK, 0xFF4B5D2A.toInt(), "🎖️", Game.ARCADE),
        Game("tanks", tr("Tank duel"), tr("Stick to drive, A to fire. Crates give shields and triple shots. First to 5."), Game.STICK, 0xFF3C7A3A.toInt(), "💥", Game.ARCADE),
        Game("hockey", tr("Air hockey"), tr("First to 7. Stick moves your mallet, hold A to strike harder."), Game.STICK, 0xFF1B6FB8.toInt(), "🏒", Game.ARCADE),
        Game("sumo", tr("Bumper sumo"), tr("Push the other cars off the platform. Stick to drive, A to dash."), Game.STICK, 0xFFB8461B.toInt(), "🚙", Game.ARCADE),
        Game("guesswho", tr("Who is it?"), tr("Ask yes/no questions to find the other player's secret face. Against the computer or online."), Game.CARDS, 0xFF6A2C91.toInt(), "🕵️", Game.BOARD),
        Game("fourrow", tr("Four in a row"), tr("Beat the computer. ◀ ▶ and A."), Game.DPAD, 0xFF1F3FA8.toInt(), "🟡", Game.BOARD),
        Game("chase", tr("Car Park Chase"), tr("Layby 8-bit: pick up every coin in the car park and dodge the wardens. A turbo turns the tables. D-pad to drive."), Game.DPAD, 0xFF2B3CFF.toInt(), "🅿️", Game.ARCADE),
        Game("snake", "Snake", tr("The classic. D-pad to turn."), Game.DPAD, 0xFF1D8A4A.toInt(), "🐍", Game.ARCADE),
        Game("scores", tr("High scores"), tr("The world's best at Snake and Tilt racer: today, this week, month and year."), Game.DPAD, 0xFF8A6D00.toInt(), "🏆", Game.ARCADE),
        Game("retro", tr("Retro console"), tr("Your own NES, Game Boy and GBA games."), Game.RETRO, 0xFF4B2A8A.toInt(), "👾", Game.CONSOLE),
    )
    fun byId(id: String?) = ALL.firstOrNull { it.id == id }

    /** Who can play: shown under the game's name ("i") and on its start screen. */
    fun modes(g: Game): String = when (g.id) {
        "kart" -> tr("1 player vs computer · online up to 4")
        "online", "onlinebriscola" -> tr("1 vs 1 · a real person, online")
        "burraco" -> tr("Vs computer, 2 vs 2 with a computer partner, or online for 2 or 4")
        "guesswho" -> tr("1 vs computer · 1 vs 1 online")
        "briscola", "tanks", "fourrow", "hockey" -> tr("1 vs computer")
        "frontline" -> tr("You and 4 computer teammates vs 5")
        "sumo" -> tr("You vs 3 computer cars")
        "racer", "snake" -> tr("1 player · world high scores")
        "chase" -> tr("1 player · 8-bit")
        "scores" -> tr("World high scores")
        "retro" -> tr("1 player · your own games")
        else -> ""
    }

    /** Games that open on a start screen (the others have their own first screen: a menu, a lobby, a list). */
    val TITLED = setOf("racer", "tanks", "snake", "chase", "fourrow", "frontline", "hockey", "sumo")
    /** Games a friend can be asked to play (online). */
    val PINGABLE = listOf("onlinebriscola", "online", "burraco", "kart", "guesswho")

    /** Your name in the online lobby (letters, numbers and spaces, 3–16), and a random id that never changes. */
    fun onlineName(c: Context): String = Prefs.sp(c).getString("online_name", null) ?: ("Player " + onlineId(c).takeLast(3).uppercase())
    fun setOnlineName(c: Context, n: String) { Prefs.sp(c).edit().putString("online_name", n).apply(); Hub.nameChanged() }
    fun cleanName(n: String): String? = n.trim().replace(Regex("\\s+"), " ").takeIf { it.length in 3..16 && it.all { ch -> ch.isLetterOrDigit() || ch == ' ' } }
    /** 5.2: music and race commentary in the games (Settings › Music in games). */
    fun musicOn(c: Context) = Prefs.sp(c).getBoolean("game_music", true)
    fun setMusic(c: Context, v: Boolean) = Prefs.sp(c).edit().putBoolean("game_music", v).apply()

    fun onlineId(c: Context): String {
        val sp = Prefs.sp(c)
        return sp.getString("online_id", null) ?: ("p" + java.util.UUID.randomUUID().toString().replace("-", "").take(12)).also { sp.edit().putString("online_id", it).apply() }
    }
}

/**
 * What the phone's controller is doing right now, and which game is on the car. The phone and the car screen
 * are the same app on the same phone, so this is shared directly: no pairing, no network.
 */
object GameInput {
    @Volatile var x = 0f; @Volatile var y = 0f
    @Volatile var a = false; @Volatile var b = false
    /** Retro pad's other buttons: X 1, Y 2, L 4, R 8, Start 16, Select 32. */
    @Volatile var k = 0
    /** The car game view that runs the current game: only it may clear the links below (an old, detached view can't). */
    @Volatile var owner: Any? = null
    /** The game on the car screen (null = none). The controller follows it. */
    @Volatile var current: Game? = null
        private set
    val listeners = mutableSetOf<() -> Unit>()      // input changed
    val gameListeners = mutableSetOf<() -> Unit>()  // game started / stopped
    /** Set by the controller screen: vibrate the phone. */
    var rumble: ((Int) -> Unit)? = null
    /** Set by the car screen: start a game chosen on the phone. False if Layby isn't on the car. */
    var startOnCar: ((Game) -> Boolean)? = null

    /** Card games: what the game wants the phone to show (JSON), and the way to answer it. */
    @Volatile var phoneState: String? = null
        private set
    val stateListeners = mutableSetOf<() -> Unit>()
    var sendToCar: ((String) -> Unit)? = null
    /** Set just before an online game starts with a friend: their online id, and whether we invite (true) or wait for their invite. */
    var playWith: Pair<String, Boolean>? = null

    fun setPhoneState(json: String?) { phoneState = json; stateListeners.toList().forEach { it() } }

    /** The retro console's system while one of its games plays (see Retro.SYSTEMS; null on its list): the phone's pad takes that console's look. */
    @Volatile var retroSystem: String? = null
        private set
    fun setRetroSystem(s: String?) { if (s != retroSystem) { retroSystem = s; stateListeners.toList().forEach { it() } } }

    fun set(x: Float = this.x, y: Float = this.y, a: Boolean = this.a, b: Boolean = this.b, k: Int = this.k) {
        this.x = x.coerceIn(-1f, 1f); this.y = y.coerceIn(-1f, 1f); this.a = a; this.b = b; this.k = k
        listeners.toList().forEach { it() }
    }

    fun setGame(g: Game?) {
        current = g; set(0f, 0f, false, false, 0)
        gameListeners.toList().forEach { it() }
    }
}

/**
 * Controller health, kept on this phone only: shown as a small light on the car's game screen and listed in
 * Help › Performance report (shared only by the user). No game content is kept.
 */
object GameDiag {
    @Volatile var inputs = 0; @Volatile var delivered = 0; @Volatile var notReady = 0
    @Volatile var toPhone = 0; @Volatile var fromPhone = 0; @Volatile var jsErrors = 0
    @Volatile var lastDeliveredAt = 0L
    @Volatile var probe = ""
    fun reset() { inputs = 0; delivered = 0; notReady = 0; toPhone = 0; fromPhone = 0; jsErrors = 0; lastDeliveredAt = 0L; probe = "" }
    fun summary() = "game ${GameInput.current?.id ?: "none"}, page '$probe', phone→car $inputs (delivered $delivered, page not ready $notReady), " +
        "taps→car $fromPhone, car→phone $toPhone, page errors $jsErrors, listeners ${GameInput.listeners.size}"
}

/** "Your phone is the controller": a notification that opens the controller when a game starts on the car. */
object GameNotify {
    private const val CH = "games"
    fun show(c: Context, g: Game) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CH, tr("Games controller"), NotificationManager.IMPORTANCE_HIGH))
        val pi = PendingIntent.getActivity(c, 3, Intent(c, ControllerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(c, CH)
            .setSmallIcon(R.drawable.ms_games)
            .setContentTitle(tr("%1\$s is on the car screen", g.title))
            .setContentText(tr("Tap to use your phone as the controller"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi).setAutoCancel(true)
            .build()
        try { nm.notify(31, n) } catch (_: SecurityException) {}
    }
    fun hide(c: Context) { try { c.getSystemService(NotificationManager::class.java).cancel(31) } catch (_: Exception) {} }
}

/** Car screen: the list of games, and the game itself (an HTML5 game in a web view, fed by the phone controller). */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
class GamesView(ctx: Context) : FrameLayout(ctx) {
    private val list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(14), dp(20), dp(14)) }
    private var web: WebView? = null
    private var lastPush = 0L
    private var pending = false
    private var lastButtons = 0
    private val push = Runnable { pending = false; sendInput() }
    /** The game page has answered once (its helper exists): before that, a "no" only means it is still loading. */
    private var pageReady = false
    private var startedAt = 0L
    private var lastOk: Boolean? = null
    /** This view's way for the phone to start a game here; cleared on detach only if it is still ours. */
    private var startFn: ((Game) -> Boolean)? = null
    private val inputListener: () -> Unit = {
        GameDiag.inputs++
        // A button press or release goes to the game at once (a quick tap must never be lost); stick and tilt
        // movements at most ~60 times a second, always ending with the latest value. On the main looper, not the
        // view's queue: a view's queue waits while the view isn't attached to a window.
        val buttons = (if (GameInput.a) 1 else 0) or (if (GameInput.b) 2 else 0) or (GameInput.k shl 2)
        if (buttons != lastButtons && android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            Net.main.removeCallbacks(push); pending = false; sendInput()
        } else if (!pending) {
            pending = true
            Net.main.postDelayed(push, (16 - (android.os.SystemClock.uptimeMillis() - lastPush)).coerceIn(0L, 16L))
        }
    }

    init {
        setBackgroundColor(0xFF070A14.toInt())
        addView(android.widget.ScrollView(ctx).apply { addView(list) }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        startFn = { g: Game -> post { play(g) }; true }.also { GameInput.startOnCar = it }
        renderList()
    }

    val playing: Boolean get() = web?.visibility == VISIBLE

    private fun renderList() {
        list.removeAllViews()
        list.addView(TextView(context).apply { text = lockTitle ?: tr("Games"); textSize = 24f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD) })
        lockMsg?.let { m ->
            list.addView(TextView(context).apply {
                text = "🔒  $m"; textSize = 16f; setTextColor(Color.WHITE)
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = GradientDrawable().apply { setColor(0xFF5A1050.toInt()); cornerRadius = dp(14).toFloat() }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(5), dp(8), dp(5), dp(8)) })
        }
        // Something other than a game is locked (the cockpit, the retro console): only its own message, no games
        // list underneath, so it doesn't look as if its tile opened Games.
        if (lockTitle != null) return
        list.addView(TextView(context).apply {
            text = tr("Your phone is the controller: pick a game here, then tap the notification on the phone (or open Layby › Games on the phone).")
            textSize = 13f; setTextColor(0xFF9C9EAD.toInt()); setPadding(0, dp(4), 0, dp(10))
        })
        // Compact tiles, three to a row: the game's icon and name (the rules are shown when it starts).
        val cols = 3
        Games.ALL.filter { it.mode != Game.RETRO }.chunked(cols).forEach { group -> // the retro console has its own home tile
            val row = LinearLayout(context)
            group.forEach { g ->
                row.addView(LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    background = GradientDrawable().apply { setColor(g.color); cornerRadius = dp(14).toFloat() }
                    addView(TextView(context).apply { text = g.icon; textSize = 24f; gravity = Gravity.CENTER },
                        LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(8) })
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(TextView(context).apply {
                            text = g.title; textSize = 15f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD)
                            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                        })
                        // Who can play, in one short line (the full description stays on the phone, behind "i").
                        Games.modes(g).takeIf { it.isNotEmpty() }?.let { m -> addView(TextView(context).apply {
                            text = m; textSize = 11f; setTextColor(0xCCFFFFFF.toInt())
                            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                        }) }
                    })
                    contentDescription = g.title + ". " + g.blurb
                    setOnClickListener { play(g) }
                }, LinearLayout.LayoutParams(0, dp(62), 1f).apply { setMargins(dp(5), dp(5), dp(5), dp(5)) })
            }
            repeat(cols - group.size) { row.addView(android.view.View(context), LinearLayout.LayoutParams(0, dp(62), 1f)) }
            list.addView(row)
        }
    }

    /** Shown instead of the list when a game can't start (Premium), until the list is opened again. */
    private var lockMsg: String? = null
    /** Set when the locked thing isn't a game: the screen then carries its name and no games list. */
    private var lockTitle: String? = null

    fun clearLock() { if (lockMsg != null || lockTitle != null) { lockMsg = null; lockTitle = null; renderList() } }

    fun showLocked(msg: String, title: String? = null) {
        Premium.askOnPhone(context) // a tap on the phone leads straight to the Premium page
        stopGame()
        lockMsg = msg; lockTitle = title
        renderList()
    }

    fun play(g: Game) {
        val retro = g.mode == Game.RETRO
        if (!Tiles.on(context, if (retro) "b:retro" else "b:games")) return // turned off in Sections
        val free = g.id == "scores" // looking at the boards isn't a game
        if (retro && !Premium.unlocked(context)) {
            showLocked(tr("The retro console is a thank-you for supporting Layby: on your phone, open Layby › Help & settings › Layby Premium."), tr("Retro console"))
            return
        }
        if (!retro && !free && !Premium.canPlay(context)) {
            showLocked(tr("You've played today's free game.") + "\n\n" + tr("Games are a thank-you for supporting Layby: on your phone, open Layby › Help & settings › Layby Premium."))
            return
        }
        lockMsg = null; lockTitle = null
        // The free game of the day counts only once you've really played (a minute), not for opening a game and leaving.
        removeCallbacks(chargeFree); if (!retro && !free) postDelayed(chargeFree, 60_000)
        val w = web ?: WebView(context).also { v ->
            v.settings.javaScriptEnabled = true
            v.settings.domStorageEnabled = true
            v.settings.mediaPlaybackRequiresUserGesture = false
            v.webViewClient = RetroClient(context) { web = null; stopGame(); lockMsg = tr("The game stopped because the phone ran low on memory. Pick it again to carry on."); lockTitle = if (RetroClient.active) tr("Retro console") else null; renderList() }
            v.webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(m: android.webkit.ConsoleMessage): Boolean {
                    if (m.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) GameDiag.jsErrors++
                    return false
                }
            }
            v.addJavascriptInterface(Bridge, "LaybyGame")
            v.setBackgroundColor(Color.BLACK)
            addView(v, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            web = v
        }
        w.visibility = VISIBLE
        GameInput.setPhoneState(null)
        GameDiag.reset()
        pageReady = false; lastOk = null; startedAt = android.os.SystemClock.uptimeMillis()
        GameInput.owner = this
        // The games declare their helper with `const L`, which is NOT window.L: call it by name.
        GameInput.sendToCar = { json -> Net.main.post {
            GameDiag.fromPhone++
            web?.evaluateJavascript("(typeof L!=='undefined'&&L.fromPhone)?(L.fromPhone($json),true):false") { r -> answered(r) }
        } }
        val enc = { s: String -> java.net.URLEncoder.encode(s, "UTF-8") }
        val with = GameInput.playWith?.let { (id, host) -> "&with=${enc(id)}&host=${if (host) 1 else 0}" } ?: ""
        GameInput.playWith = null
        Bridge.app = context.applicationContext
        Bridge.retroOn = false
        GameInput.setRetroSystem(null)
        RetroClient.active = retro
        val base = if (retro) "${RetroClient.ORIGIN}/assets/games/retro/retro.html" else "file:///android_asset/games/${g.id}.html"
        val title = if (g.id in Games.TITLED) "&title=1&tname=${enc(g.title)}&tmodes=${enc(Games.modes(g))}&tgo=${enc(tr("START"))}" +
            "&thint=${enc(tr("A on the phone, or tap START"))}" else ""
        w.loadUrl("$base?lang=${L10n.lang}&music=${if (Games.musicOn(context)) 1 else 0}&pid=${Games.onlineId(context)}&name=${enc(Games.onlineName(context))}&me=${Friends.myCode(context)}$with$title")
        Hub.setBusy(true)
        GameInput.listeners += inputListener
        GameInput.setGame(g)
        GameNotify.show(context, g)
        Net.main.postDelayed({ probePage() }, 2500)
        Stats.track(context, "game_start", mapOf("game" to g.id))
    }

    /** Back: from a game to the list. False when already on the list. */
    fun back(): Boolean {
        if (!playing) return false
        // In the retro console, Back first leaves the game for the console's own list of games (saving it).
        if (Bridge.retroOn) { Bridge.retroOn = false; web?.evaluateJavascript("(typeof L!=='undefined'&&L.back)?L.back():false", null); return true }
        // From the console's own list, Back goes home: the console opens from its own home tile, not from Games.
        val wasRetro = RetroClient.active
        stopGame(); return !wasRetro
    }

    private val chargeFree = Runnable { Premium.useFreeGame(context) }

    fun stopGame() {
        removeCallbacks(chargeFree)
        GameInput.setRetroSystem(null)
        // Online games say goodbye first, so the other player isn't left waiting.
        // On the main looper, not the view's queue: after a detach the view's queue never runs.
        web?.apply { val w = this; evaluateJavascript("window.onLaybyExit&&onLaybyExit()", null); visibility = GONE; Net.main.postDelayed({ if (web !== w || !playing) try { w.loadUrl("about:blank") } catch (_: Exception) {} }, 250) }
        GameInput.listeners -= inputListener
        Net.main.removeCallbacks(push); pending = false
        diag.visibility = GONE; lastOk = null
        Net.main.removeCallbacks(diagOff)
        if (GameInput.owner !== this) return // another car view runs the game now: leave its links alone
        GameInput.owner = null
        GameInput.sendToCar = null
        GameInput.setPhoneState(null)
        Hub.setBusy(false)
        if (GameInput.current != null) GameInput.setGame(null)
        GameNotify.hide(context)
    }

    private fun sendInput() {
        lastPush = android.os.SystemClock.uptimeMillis()
        lastButtons = (if (GameInput.a) 1 else 0) or (if (GameInput.b) 2 else 0) or (GameInput.k shl 2)
        val w = web ?: return
        w.evaluateJavascript("(typeof L!=='undefined'&&L.input)?(L.input(${GameInput.x},${GameInput.y},${GameInput.a},${GameInput.b},${GameInput.k}),true):false") { r -> answered(r) }
    }

    /** The page's answer to an input or a tap: true = it reached the game. */
    private fun answered(r: String?) {
        when (r) {
            "true" -> { pageReady = true; GameDiag.delivered++; GameDiag.lastDeliveredAt = android.os.SystemClock.uptimeMillis() }
            "false" -> {
                // While the page is still loading a "no" is normal: say nothing (the probe checks again later).
                if (!pageReady && android.os.SystemClock.uptimeMillis() - startedAt < LOAD_GRACE_MS) return
                GameDiag.notReady++
            }
            else -> { GameDiag.jsErrors++; return } // the game threw: counted for the report, not shown as "not ready"
        }
        showDiag()
    }

    /** Small light on the game screen: green while the phone's buttons reach the game, red if the game page isn't ready. */
    private val diag = TextView(context).apply {
        textSize = 12f; setTextColor(Color.WHITE); setPadding(dp(10), dp(4), dp(10), dp(4)); visibility = GONE
        background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(0x99000000.toInt()) }
    }
    private val diagOff = Runnable { if (playing) { diag.text = "📱 " + tr("Controller"); diag.alpha = 0.55f } }
    private fun showDiag() {
        if (!playing) return
        if (diag.parent == null) addView(diag, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply { setMargins(0, dp(8), dp(8), 0) })
        val ok = pageReady || GameDiag.delivered > 0
        // Busy games send ~60 inputs a second: redraw the light only when it changes or comes back from dim.
        if (ok == lastOk && diag.visibility == VISIBLE && diag.alpha == 1f) { Net.main.removeCallbacks(diagOff); Net.main.postDelayed(diagOff, 3000); return }
        lastOk = ok
        diag.bringToFront(); diag.visibility = VISIBLE; diag.alpha = 1f
        diag.text = if (ok) "📱 " + tr("Controller connected") else "📱 " + tr("The game isn't ready for the controller")
        (diag.background as? GradientDrawable)?.setColor(if (ok) 0xCC1E7A46.toInt() else 0xCCB0303A.toInt())
        Net.main.removeCallbacks(diagOff); Net.main.postDelayed(diagOff, 3000)
    }

    /** Checks once that the game page can talk to the phone (kept for the Performance report). */
    private fun probePage() {
        if (!playing) return
        web?.evaluateJavascript("(typeof L)+':'+(typeof LaybyGame)") { r ->
            GameDiag.probe = r.trim('"')
            if (!playing) return@evaluateJavascript
            if (GameDiag.probe.startsWith("object")) pageReady = true
            else if (android.os.SystemClock.uptimeMillis() - startedAt < LOAD_GRACE_MS) { Net.main.postDelayed({ probePage() }, 1500); return@evaluateJavascript }
            else GameDiag.notReady++
            showDiag()
        }
    }

    /** The car session is over for good: free the game page. */
    fun destroy() { stopGame(); WebViews.dispose(web); web = null }

    override fun onDetachedFromWindow() {
        stopGame()
        if (GameInput.startOnCar === startFn) GameInput.startOnCar = null
        super.onDetachedFromWindow()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startFn = { g: Game ->
            // the retro console and the other games each follow their own switch in Sections
            val key = if (g.mode == Game.RETRO) "b:retro" else "b:games"
            if (!Tiles.on(context, key)) false
            else { post { (parent as? CarUi)?.showGames(force = true); if (visibility == VISIBLE) play(g) }; true }
        }.also { GameInput.startOnCar = it }
    }

    private companion object { const val LOAD_GRACE_MS = 8000L }

    private object Bridge {
        @Volatile var app: Context? = null
        @JavascriptInterface fun score(game: String, value: Int) { app?.let { Scores.submit(it, game, value) } }
        @JavascriptInterface fun roms(): String = app?.let { Retro.json(it) } ?: "[]"
        @JavascriptInterface fun saveState(file: String, b64: String) { app?.let { Retro.saveState(it, file, b64) } }
        @JavascriptInterface fun backupState(file: String) { app?.let { Retro.backupState(it, file) } }
        @JavascriptInterface fun loadState(file: String): String = app?.let { Retro.loadState(it, file) } ?: ""
        /** The retro console says whether a game is playing (Back then returns to its list, not to Games). */
        @Volatile var retroOn = false
        @JavascriptInterface fun retroPlaying(on: Boolean) { retroOn = on; if (!on) Net.main.post { GameInput.setRetroSystem(null) } }
        @JavascriptInterface fun retroSystem(s: String) { Net.main.post { GameInput.setRetroSystem(s.takeIf { it in Retro.SYSTEMS }) } }
        @JavascriptInterface fun rumble(ms: Int) { Net.main.post { GameInput.rumble?.invoke(ms.coerceIn(5, 600)) } }
        @JavascriptInterface fun toPhone(json: String) { if (json.length < 20000) Net.main.post { GameDiag.toPhone++; GameInput.setPhoneState(json) } }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}

/**
 * Games load from Layby's own files. The retro console runs on a private "https://appassets…" address so its
 * emulator can load its files and the user's game files (from Layby's storage) like a normal web page.
 * Nothing on that page may reach the internet.
 */
class RetroClient(private val c: Context, onGone: ((String?) -> Unit)? = null) : SafeWebClient(onGone) {
    companion object {
        const val ORIGIN = "https://appassets.androidplatform.net"
        /** True while the retro console is the page (set on the main thread; requests arrive on other threads). */
        @Volatile var active = false
    }
    private val loader = androidx.webkit.WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", androidx.webkit.WebViewAssetLoader.AssetsPathHandler(c))
        .addPathHandler("/roms/", androidx.webkit.WebViewAssetLoader.InternalStoragePathHandler(c, Retro.dir(c)))
        .build()

    override fun shouldInterceptRequest(view: WebView, req: android.webkit.WebResourceRequest): android.webkit.WebResourceResponse? {
        val u = req.url
        if (u.host == "appassets.androidplatform.net") return loader.shouldInterceptRequest(u)
            ?: android.webkit.WebResourceResponse("text/plain", "utf-8", 404, "Not found", emptyMap(), java.io.ByteArrayInputStream(ByteArray(0)))
        // Pages on the private address stay offline.
        return if (active && (u.scheme == "http" || u.scheme == "https"))
            android.webkit.WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), java.io.ByteArrayInputStream(ByteArray(0)))
        else null
    }
}
