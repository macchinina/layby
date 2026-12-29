package app.layby

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 6.0: the next turn of Google Maps or Waze (read from its navigation notification, see [NavInfo]) as a small card at
 * the top of Layby's driving screens: the cockpit drive view, the music player, radio and the home. Large, calm text,
 * no animation; only while driving, and not on the clock screen, which already has its own turn widget.
 */
class TurnBanner(ctx: Context) : LinearLayout(ctx) {
    private val icon = ImageView(ctx)
    private val dist = TextView(ctx)
    private val what = TextView(ctx)
    private var shownKey = ""

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val p = dp(10)
        setPadding(dp(12), p, dp(16), p)
        background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(0xE6101820.toInt()); setStroke(dp(1), 0x553DDC84) }
        addView(icon, LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) })
        val col = LinearLayout(ctx).apply { orientation = VERTICAL }
        dist.setTextColor(Color.WHITE); dist.textSize = 22f; dist.paint.isFakeBoldText = true; dist.maxLines = 1
        what.setTextColor(0xFFD8DEE4.toInt()); what.textSize = 15f; what.maxLines = 1; what.ellipsize = TextUtils.TruncateAt.END
        col.addView(dist); col.addView(what)
        addView(col, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        visibility = GONE
    }

    /** Shows [s] (or hides the card when null). Only redraws when the turn changes. */
    fun show(s: NavInfo.Step?) {
        if (s == null) { if (visibility != GONE) visibility = GONE; shownKey = ""; return }
        val d = s.trip.nextDistance ?: s.title.takeIf { it.isNotBlank() } ?: ""
        val w = s.trip.instruction ?: (if (d == s.title) s.text else s.title.ifBlank { s.text })
        val key = "$d|$w|${s.icon?.generationId}"
        if (key != shownKey) {
            shownKey = key
            dist.text = d; dist.visibility = if (d.isBlank()) GONE else VISIBLE
            what.text = w; what.visibility = if (w.isBlank()) GONE else VISIBLE
            what.maxWidth = (resources.displayMetrics.widthPixels * 0.45f).toInt()
            if (s.icon != null) { icon.setImageBitmap(s.icon); icon.visibility = VISIBLE } else icon.visibility = GONE
        }
        if (visibility != VISIBLE) visibility = VISIBLE
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
