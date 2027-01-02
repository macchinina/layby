package app.layby

import android.content.Context
import android.view.View
import android.view.ViewGroup

/**
 * A row of pills or chips that goes on to the next line when it runs out of room, so nothing is hidden past the
 * edge of the phone (the old rows scrolled sideways with no scroll bar, and people didn't know more was there).
 * Children keep their own size; [hGap] and [vGap] are the spaces between them.
 */
class FlowRow(context: Context, private val hGap: Int, private val vGap: Int) : ViewGroup(context) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxW = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        val unbounded = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
        var x = 0; var y = 0; var lineH = 0; var widest = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == View.GONE) continue
            val lp = c.layoutParams
            c.measure(
                childSpec(lp.width, maxW, unbounded),
                childSpec(lp.height, 0, true),
            )
            val w = c.measuredWidth; val h = c.measuredHeight
            if (x > 0 && !unbounded && x + w > maxW) { y += lineH + vGap; x = 0; lineH = 0 }
            x += w + hGap
            lineH = maxOf(lineH, h)
            widest = maxOf(widest, x - hGap)
        }
        val height = y + lineH + paddingTop + paddingBottom
        val width = if (unbounded) widest + paddingLeft + paddingRight else MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    private fun childSpec(size: Int, max: Int, unbounded: Boolean): Int = when {
        size >= 0 -> MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
        size == LayoutParams.MATCH_PARENT && !unbounded -> MeasureSpec.makeMeasureSpec(max, MeasureSpec.EXACTLY)
        unbounded -> MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        else -> MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxW = r - l - paddingLeft - paddingRight
        var x = 0; var y = 0; var lineH = 0
        val rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == View.GONE) continue
            val w = c.measuredWidth; val h = c.measuredHeight
            if (x > 0 && x + w > maxW) { y += lineH + vGap; x = 0; lineH = 0 }
            val left = if (rtl) r - l - paddingRight - x - w else paddingLeft + x
            c.layout(left, paddingTop + y, left + w, paddingTop + y + h)
            x += w + hGap
            lineH = maxOf(lineH, h)
        }
    }

    override fun generateDefaultLayoutParams(): LayoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
    override fun generateLayoutParams(p: LayoutParams): LayoutParams = LayoutParams(p)
    override fun checkLayoutParams(p: LayoutParams?) = p != null
}
