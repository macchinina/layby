package app.layby

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.media.ImageReader
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import java.io.File

/**
 * Build check only (no screen of its own, nothing sent anywhere): builds Layby's car screen on an invisible display
 * and reports "LaybyCarTest: OK", or crashes so the emulator test fails. Added after 3.2.2-beta6…3.2.3-beta2,
 * where the car screen stayed black on every phone and the start-up check didn't notice.
 *
 * Screen-size test (CI only, `.github/scripts/grid.sh`): started with a size, a density, margins and Android Auto's
 * free area, it builds the car screen at that size and checks what goes wrong on real cars: sidebar buttons cut off
 * or under a margin, a tap on a button that lands on something else, home tiles outside the visible part, a swipe
 * that starts on nothing. It writes "LaybyGrid <name>: OK" or "LaybyGrid <name>: FAIL …" and a picture of the screen
 * (green = the part Layby may use, red = what failed) in the app's own files folder, which the script pulls.
 */
class CarSelfTestActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only on the emulator (the CI tests): on a real phone another app starting it gets nothing.
        if (!onEmulator()) { finish(); return }
        // This screen is open to other apps (the emulator test starts it from outside): the picture's name may only
        // hold plain characters (no folders, no "../"), and sizes stay within real car screens, so another app
        // can't write elsewhere in Layby's folder or make it run out of memory.
        val name = intent.getStringExtra("name")?.replace(Regex("[^A-Za-z0-9_-]"), "_")?.take(60)?.ifEmpty { null }
        val w = (intent.getIntExtra("w", 1280)).coerceIn(200, 2600)
        val h = (intent.getIntExtra("h", 720)).coerceIn(200, 2000)
        val dpi = (intent.getIntExtra("dpi", 160)).coerceIn(80, 640)
        // A guide picture of one screen (see CarUi.testScene), instead of the checks; only known scene names.
        val scene = intent.getStringExtra("scene")?.takeIf { it in SCENES }
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        val vd = getSystemService(DisplayManager::class.java).createVirtualDisplay(
            "LaybyCarTest", w, h, dpi, reader.surface, DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY)
        if (vd == null) { Log.e("LaybyCarTest", "FAIL: no virtual display"); reader.close(); finish(); return }
        // CI stress robot: random actions on the car screen from a seed (see CarStress).
        val stress = intent.getLongExtra("stress", 0L)
        if (stress != 0L) {
            val steps = intent.getIntExtra("steps", 2000).coerceIn(1, 50000)
            // Take every frame the car screen draws: frames left in the picture reader block its drawing (the robot
            // got stuck there, not Layby; on a car Android Auto takes them).
            reader.setOnImageAvailableListener({ r -> try { r.acquireLatestImage()?.close() } catch (_: Throwable) {} }, android.os.Handler(mainLooper))
            val script = intent.getStringExtra("replay")?.split(' ')?.filter { it.isNotBlank() }?.take(2000)
            // Disk or network work on the main thread shows up in the log ("StrictMode policy violation").
            android.os.StrictMode.setThreadPolicy(android.os.StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork().penaltyLog().build())
            var cur = CarPresentation(applicationContext, vd.display).also { it.show() }
            CarStress(stress, steps, makeUi = { cur.uiOrNull },
                replug = { cur.uiOrNull?.let { CarStress.gone += java.lang.ref.WeakReference(it) }
                    try { cur.uiOrNull?.destroy() } catch (_: Throwable) {}; try { cur.dismiss() } catch (_: Throwable) {}
                    cur = CarPresentation(applicationContext, vd.display).also { it.show() } },
                done = { try { cur.uiOrNull?.destroy() } catch (_: Throwable) {}; try { cur.dismiss() } catch (_: Throwable) {}
                    vd.release(); reader.close(); finish() }, script = script,
                trim = { level -> try { (applicationContext as android.app.Application).onTrimMemory(level) } catch (_: Throwable) {} }).start()
            return
        }
        val p = CarPresentation(applicationContext, vd.display)
        try { p.show() } catch (e: Throwable) {
            Log.e("LaybyCarTest", "FAIL", e)
            vd.release(); reader.close()
            throw RuntimeException("Car screen could not be built", e)
        }
        if (name != null) {
            val m = intent.getIntArrayExtra("margins") ?: intArrayOf(0, 0, 0, 0)
            val area = intent.getIntArrayExtra("area")?.takeIf { it.size == 4 }?.let { Rect(it[0], it[1], it[2], it[3]) }
            window.decorView.postDelayed({
                p.uiOrNull?.let { ui ->
                    val pad = CarController.paddingFor(w, h, ui.resources.displayMetrics.density, m.map { it.coerceIn(0, 160) }.toIntArray(), area)
                    ui.setPadding(pad.left, pad.top, pad.right, pad.bottom)
                    if (scene != null) ui.post { ui.testScene(scene) }
                }
            }, 1500)
        }
        window.decorView.postDelayed({
            val ui = p.uiOrNull
            if (name == null) Log.i("LaybyCarTest", if (ui != null) "OK" else "FAIL: no car UI")
            else if (scene != null) try { save("scene-$name", reader, null, emptyList()); Log.i("LaybyGrid", "scene-$name: saved") } catch (e: Throwable) { Log.e("LaybyGrid", "scene-$name: FAIL ${e.message}") }
            else try { grid(name, ui, w, h, dpi, reader) } catch (e: Throwable) { Log.e("LaybyGrid", "$name: FAIL test error ${e.javaClass.simpleName} ${e.message}") }
            try { p.uiOrNull?.destroy() } catch (_: Throwable) {} // its pages and players, like a real car session's end
            try { p.dismiss() } catch (_: Throwable) {}
            vd.release(); reader.close(); finish()
        }, if (name == null) 4000 else if (scene != null) 7000 else 5000)
    }

    private fun grid(name: String, ui: CarUi?, w: Int, h: Int, dpi: Int, reader: ImageReader) {
        if (ui == null) { Log.e("LaybyGrid", "$name: FAIL no car UI"); return }
        val d = ui.resources.displayMetrics.density
        val content = Rect(ui.paddingLeft, ui.paddingTop, w - ui.paddingRight, h - ui.paddingBottom)
        val problems = mutableListOf<String>()
        val bad = mutableListOf<Rect>()
        fun dp(px: Int) = Math.round(px / d)
        fun box(v: View): Rect { val l = IntArray(2); v.getLocationInWindow(l); return Rect(l[0], l[1], l[0] + v.width, l[1] + v.height) }
        fun label(v: View) = (v.contentDescription ?: (v as? android.widget.TextView)?.text)?.toString()?.take(20) ?: v.javaClass.simpleName

        if (content.width() < 200 * d || content.height() < 150 * d) problems += "usable area only ${dp(content.width())}x${dp(content.height())}dp"

        // Sidebar: every button whole, inside the usable part, and a tap at its centre reaches it.
        val side = ui.sidebarView as ViewGroup
        val buttons = (0 until side.childCount).map { side.getChildAt(it) }.filter { it.visibility == View.VISIBLE }
        var smallest = Int.MAX_VALUE
        buttons.forEachIndexed { i, b ->
            val r = box(b); smallest = minOf(smallest, minOf(r.width(), r.height()))
            if (!content.contains(r)) { problems += "sidebar button ${i + 1} outside the usable part $r"; bad += r }
            else if (r.height() < (36 * d).toInt()) { problems += "sidebar button ${i + 1} only ${dp(r.height())}dp tall"; bad += r }
            else {
                val hit = hitAt(ui, r.exactCenterX(), r.exactCenterY())
                if (!isOrInside(hit, b)) { problems += "tap on sidebar button ${i + 1} reaches ${hit?.let(::label)}"; bad += r }
            }
        }
        // A swipe that starts on the sidebar must still scroll what's open (the 4.1.0-beta3 margin bug).
        buttons.firstOrNull()?.let { b ->
            val r = box(b)
            val t = ui.scrollTarget(r.exactCenterX(), r.exactCenterY())
            if (t == null || !content.contains(t.x.toInt(), t.y.toInt())) problems += "swipe from the sidebar starts at ${t?.let { "${it.x.toInt()},${it.y.toInt()}" }} (outside the usable part)"
        }
        // Home tiles: the ones that show must be inside the usable part, right of the sidebar, and take a tap.
        val sideRight = buttons.maxOfOrNull { box(it).right } ?: content.left
        val tiles = mutableListOf<View>(); (ui.homeView as? ViewGroup)?.let { g -> for (i in 0 until g.childCount) clickables(g.getChildAt(i), tiles) }
        var tileCount = 0
        for (t in tiles) {
            val r = box(t)
            if (r.width() <= 0 || r.height() <= 0) continue
            val cy = r.centerY(); if (cy < content.top || cy > content.bottom) continue // scrolled off: reachable by scrolling
            tileCount++
            when {
                r.left < sideRight - 1 -> { problems += "home \"${label(t)}\" under the sidebar"; bad += r }
                r.right > content.right + 1 -> { problems += "home \"${label(t)}\" cut off on the right"; bad += r }
                else -> {
                    val hit = hitAt(ui, r.exactCenterX(), r.exactCenterY())
                    if (!isOrInside(hit, t) && !isOrInside(t, hit)) { problems += "tap on home \"${label(t)}\" reaches ${hit?.let(::label)}"; bad += r }
                }
            }
        }
        val info = "${w}x$h@$dpi = ${dp(w)}x${dp(h)}dp, usable ${dp(content.width())}x${dp(content.height())}dp, sidebar buttons ${if (smallest == Int.MAX_VALUE) 0 else dp(smallest)}dp, home tiles $tileCount"
        save(name, reader, content, bad)
        if (problems.isEmpty()) Log.i("LaybyGrid", "$name: OK $info")
        else Log.e("LaybyGrid", "$name: FAIL $info | " + problems.distinct().take(8).joinToString("; "))
    }

    /** The view a tap at (x, y) would reach: the top-most visible, clickable view under it. */
    private fun hitAt(root: View, x: Float, y: Float): View? {
        var found: View? = null
        fun walk(v: View) {
            if (v.visibility != View.VISIBLE || v.alpha <= 0f) return
            val l = IntArray(2); v.getLocationInWindow(l)
            if (x < l[0] || x >= l[0] + v.width || y < l[1] || y >= l[1] + v.height) return
            if (v.isClickable || v.isLongClickable) found = v
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i)) // later children draw on top
        }
        walk(root)
        return found
    }

    private fun isOrInside(v: View?, parent: View?): Boolean {
        var c: View? = v ?: return false
        while (c != null) { if (c === parent) return true; c = c.parent as? View }
        return false
    }

    private fun clickables(v: View, out: MutableList<View>) {
        if (v.visibility != View.VISIBLE) return
        if (v.isClickable) { out += v; return }
        if (v is ViewGroup) for (i in 0 until v.childCount) clickables(v.getChildAt(i), out)
    }

    private fun save(name: String, reader: ImageReader, content: Rect?, bad: List<Rect>) {
        val img = reader.acquireLatestImage() ?: return
        try {
            val pl = img.planes[0]
            val rowPx = pl.rowStride / pl.pixelStride
            val full = Bitmap.createBitmap(rowPx, img.height, Bitmap.Config.ARGB_8888)
            full.copyPixelsFromBuffer(pl.buffer)
            val bmp = Bitmap.createBitmap(full, 0, 0, img.width, img.height).copy(Bitmap.Config.ARGB_8888, true)
            val c = Canvas(bmp)
            val stroke = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 3f }
            if (content != null) c.drawRect(content, stroke.apply { color = 0xFF00E676.toInt() })
            bad.forEach { c.drawRect(it, stroke.apply { color = 0xFFFF1744.toInt(); strokeWidth = 5f }) }
            val dir = File(getExternalFilesDir(null), "grid").apply { mkdirs() }
            File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally { img.close() }
    }

    /** Guide pictures only on an emulator: on a real phone another app can't set up a made-up screen. */
    private fun onEmulator() = android.os.Build.HARDWARE.let { it == "ranchu" || it == "goldfish" } ||
        android.os.Build.FINGERPRINT.startsWith("generic") || android.os.Build.PRODUCT.contains("sdk")

    private companion object { val SCENES = setOf("home", "music", "clock", "clock-nav", "clock-stops", "split", "clock-player") }
}
