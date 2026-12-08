package app.layby

import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import org.json.JSONArray
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.max

/**
 * Knob navigation for cars without a touchscreen: a highlight that moves across Layby's own buttons and tiles
 * and, on web pages, between the page's links and buttons (see Js.FOCUS_NAV). The car's knob reaches it through
 * Android Auto: turning or nudging in move (pan) mode, or the ▲ ▼ ✓ buttons Layby puts on the car screen.
 *
 * Directions: "next", "prev" (turning), "up", "down", "left", "right" (nudging).
 */
object CarFocus {
    private var current: WeakReference<View>? = null
    /** True while the highlight is inside the web page rather than on one of Layby's own buttons. */
    private var inWeb = false
    private var ring: GradientDrawable? = null
    private var ringHost: View? = null

    private fun ui(): CarUi? = CarController.ui?.takeIf { CarController.activityUi == null }

    /** Shows the highlight where it was, or on the first item, without moving it. */
    fun show() {
        val u = ui() ?: return
        val v = current?.get()
        if (inWeb && u.webFront) return
        if (v != null && v.isShown) { drawRing(u, v); return }
        move("next")
    }

    fun move(dir: String) {
        val u = ui() ?: return
        if (u.webFront) {
            if (inWeb) webMove(u, dir) { edge -> if (edge) leaveWeb(u, dir) }
            else {
                val v = current?.get()
                if (v == null || !v.isShown || !isSidebar(u, v)) { enterWeb(u, if (dir == "prev") "last" else "first"); return }
                // On the sidebar: turning past its ends, or nudging right, goes into the page.
                val side = sidebarItems(u)
                val i = side.indexOf(v)
                when {
                    dir == "right" -> enterWeb(u, "first")
                    dir == "next" && i == side.lastIndex -> enterWeb(u, "first")
                    dir == "prev" && i == 0 -> enterWeb(u, "last")
                    else -> nativeMove(u, dir, side)
                }
            }
            return
        }
        if (inWeb) { inWeb = false; clearWeb(u) }
        nativeMove(u, dir, contentItems(u) + sidebarItems(u))
    }

    /** Opens what's highlighted. */
    fun select() {
        val u = ui() ?: return
        if (inWeb && u.webFront) {
            u.web.evaluateJavascript("window.__lbNav?JSON.stringify(window.__lbNav.target()):null") { r ->
                val a = parseArray(r) ?: return@evaluateJavascript
                val loc = IntArray(2); u.web.getLocationInWindow(loc)
                val scale = if (a.optDouble(2, 0.0) > 0) u.web.width / a.getDouble(2) else 1.0
                CarController.tapAt((loc[0] + a.getDouble(0) * scale).toFloat(), (loc[1] + a.getDouble(1) * scale).toFloat())
            }
            return
        }
        val v = current?.get()?.takeIf { it.isShown } ?: run { move("next"); return }
        v.performClick()
        // The screen often changes (a tile opens a page): redraw or drop the highlight once it has.
        v.postDelayed({ refresh() }, 350)
    }

    /** Hides the highlight (e.g. the car screen went away). */
    fun clear() {
        removeRing()
        current = null
        ui()?.let { if (inWeb) clearWeb(it) }
        inWeb = false
    }

    private fun refresh() {
        val u = ui() ?: return
        val v = current?.get()
        if (v != null && v.isShown && !(u.webFront && !isSidebar(u, v))) drawRing(u, v) else { removeRing(); current = null }
    }

    // ---------- web page ----------

    private fun enterWeb(u: CarUi, where: String) {
        webMove(u, where) { edge ->
            if (edge) { // nothing to highlight in the page: stay on the sidebar
                inWeb = false
                nativeMove(u, "next", sidebarItems(u))
            }
        }
    }

    private fun webMove(u: CarUi, dir: String, done: (edge: Boolean) -> Unit) {
        u.web.evaluateJavascript(Js.FOCUS_NAV + ";window.__lbNav.move('$dir')") { r ->
            val edge = r?.contains("edge") != false
            if (!edge) { inWeb = true; removeRing(); current = null }
            done(edge)
        }
    }

    private fun leaveWeb(u: CarUi, dir: String) {
        val side = sidebarItems(u)
        if (side.isEmpty()) return
        val target = when (dir) {
            "prev" -> side.last()
            "next", "left" -> side.first()
            else -> return // up / down / right at the page's edge: stay where we are
        }
        inWeb = false
        clearWeb(u)
        focusOn(u, target)
    }

    private fun clearWeb(u: CarUi) = u.web.evaluateJavascript("window.__lbNav&&window.__lbNav.clear()", null)

    private fun parseArray(r: String?): JSONArray? {
        if (r == null || r == "null") return null
        return try {
            val s = if (r.startsWith("\"")) org.json.JSONTokener(r).nextValue() as String else r
            JSONArray(s)
        } catch (e: Exception) { null }
    }

    // ---------- Layby's own screens ----------

    private fun isSidebar(u: CarUi, v: View): Boolean {
        var p: Any? = v.parent
        while (p is View) { if (p === u.sidebarView) return true; p = p.parent }
        return false
    }

    private fun sidebarItems(u: CarUi): List<View> =
        if (!u.sidebarUsable) emptyList() else clickables(u.sidebarView)

    /** The clickable things on the panel on top, in reading order (top to bottom, left to right). */
    private fun contentItems(u: CarUi): List<View> {
        val panel = u.focusPanel() ?: return emptyList()
        val items = clickables(panel)
        val pos = items.associateWith { r(it) }
        return items.sortedWith { a, b ->
            val ra = pos.getValue(a); val rb = pos.getValue(b)
            if (abs(ra.centerY() - rb.centerY()) < minOf(ra.height(), rb.height()) / 2) ra.left - rb.left else ra.centerY() - rb.centerY()
        }
    }

    private fun clickables(root: View): List<View> {
        val out = ArrayList<View>()
        fun walk(v: View) {
            if (v.visibility != View.VISIBLE) return
            if (v.isClickable && v.isEnabled && v.width > 0 && v.height > 0 && v !== root) { out += v; return }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        if (root.isShown) walk(root)
        return out
    }

    private fun r(v: View): Rect {
        val loc = IntArray(2); v.getLocationInWindow(loc)
        return Rect(loc[0], loc[1], loc[0] + v.width, loc[1] + v.height)
    }

    private fun nativeMove(u: CarUi, dir: String, items: List<View>) {
        if (items.isEmpty()) return
        val cur = current?.get()?.takeIf { it.isShown && it in items }
        if (cur == null) { focusOn(u, if (dir == "prev") items.last() else items.first()); return }
        val i = items.indexOf(cur)
        val next = when (dir) {
            "next" -> items[(i + 1) % items.size]
            "prev" -> items[(i - 1 + items.size) % items.size]
            else -> nearest(cur, dir, items) ?: return
        }
        focusOn(u, next)
    }

    /** The closest item in a direction, preferring ones in line with the current one. */
    private fun nearest(from: View, dir: String, items: List<View>): View? {
        val c = r(from)
        var best: View? = null; var bs = Long.MAX_VALUE
        for (v in items) {
            if (v === from) continue
            val o = r(v)
            val (main, side) = when (dir) {
                "down" -> if (o.top < c.bottom - 4) continue else (o.top - c.bottom) to abs(o.centerX() - c.centerX())
                "up" -> if (o.bottom > c.top + 4) continue else (c.top - o.bottom) to abs(o.centerX() - c.centerX())
                "right" -> if (o.left < c.right - 4) continue else (o.left - c.right) to abs(o.centerY() - c.centerY())
                else -> if (o.right > c.left + 4) continue else (c.left - o.right) to abs(o.centerY() - c.centerY())
            }
            val s = max(main, 0).toLong() + (side * 5L) / 2
            if (s < bs) { bs = s; best = v }
        }
        return best
    }

    private fun focusOn(u: CarUi, v: View) {
        current = WeakReference(v)
        // Scroll lists so the highlighted item is on screen, then draw once they have moved.
        v.requestRectangleOnScreen(Rect(0, 0, v.width, v.height), false)
        drawRing(u, v)
        v.postDelayed({ if (current?.get() === v) drawRing(u, v) }, 120)
    }

    private fun drawRing(u: CarUi, v: View) {
        val host = u.rootView ?: return
        val d = ring?.takeIf { ringHost === host } ?: run {
            removeRing()
            GradientDrawable().apply {
                setColor(0x00000000)
                setStroke((host.resources.displayMetrics.density * 3).toInt(), 0xFF4FC3F7.toInt())
                cornerRadius = host.resources.displayMetrics.density * 12
            }.also { host.overlay.add(it); ring = it; ringHost = host }
        }
        val pad = (host.resources.displayMetrics.density * 3).toInt()
        val rect = r(v)
        d.setBounds(rect.left - pad, rect.top - pad, rect.right + pad, rect.bottom + pad)
        host.invalidate()
    }

    private fun removeRing() {
        val d = ring ?: return
        try { ringHost?.overlay?.remove(d); ringHost?.invalidate() } catch (_: Exception) {}
        ring = null; ringHost = null
    }
}
