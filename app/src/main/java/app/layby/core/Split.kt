package app.layby.core

/**
 * 5.0 MultiView: a Layby panel beside what is on the car screen (a page, a video, the radio…). Pure sizing and
 * choice logic, written for Layby (MIT). The main area keeps 70, 60 or 50 % of the width; the side never gets too
 * narrow to read and the main area never too narrow to use, so small screens simply don't offer it.
 */
object Split {
    val RATIOS = listOf(70, 60, 50)
    const val MIN_SIDE_DP = 260
    const val MIN_MAIN_DP = 480
    const val MIN_ASPECT = 1.5f
    val PANELS = listOf("now", "clock", "charge")

    /** Width in px of the side panel for [contentW] px of content, or null when the screen is too small. */
    fun sideWidth(contentW: Int, ratio: Int, density: Float): Int? {
        if (contentW <= 0 || density <= 0f) return null
        val r = if (ratio in RATIOS) ratio else RATIOS[0]
        val side = maxOf(contentW * (100 - r) / 100, (MIN_SIDE_DP * density).toInt())
        return side.takeIf { contentW - it >= MIN_MAIN_DP * density }
    }

    /** Can this screen show a side panel at all. */
    fun fits(screenW: Int, screenH: Int, contentW: Int, density: Float): Boolean =
        screenH > 0 && screenW.toFloat() / screenH >= MIN_ASPECT && sideWidth(contentW, RATIOS[0], density) != null

    // 6.1: on a tall screen (Volvo, Polestar and other portrait screens) the panel goes under the main area,
    // across its whole width, instead of beside it. The main area keeps 70, 60 or 50 % of the height.
    const val MIN_BOTTOM_DP = 300
    const val MIN_TOP_DP = 420
    const val MIN_TALL = 1.2f

    /** Height in px of the panel under the main area for [contentH] px of content, or null when it doesn't fit. */
    fun bottomHeight(contentH: Int, ratio: Int, density: Float): Int? {
        if (contentH <= 0 || density <= 0f) return null
        val r = if (ratio in RATIOS) ratio else RATIOS[0]
        val bottom = maxOf(contentH * (100 - r) / 100, (MIN_BOTTOM_DP * density).toInt())
        return bottom.takeIf { contentH - it >= MIN_TOP_DP * density }
    }

    /** Can this tall screen show the panel under the main area. */
    fun fitsStacked(screenW: Int, screenH: Int, contentH: Int, density: Float): Boolean =
        screenW > 0 && screenH.toFloat() / screenW >= MIN_TALL && bottomHeight(contentH, RATIOS[0], density) != null

    fun nextRatio(r: Int): Int { val i = RATIOS.indexOf(r); return if (i < 0) RATIOS[0] else RATIOS[(i + 1) % RATIOS.size] }

    /** The side panels this car offers: the charging one only for cars that charge. */
    fun panels(charges: Boolean): List<String> = if (charges) PANELS else PANELS - "charge"

    fun nextPanel(p: String, charges: Boolean): String { val l = panels(charges); return l[(l.indexOf(p).coerceAtLeast(-1) + 1) % l.size] }

    /** A remembered panel that this car no longer offers falls back to the first one. */
    fun valid(p: String?, charges: Boolean): String = p?.takeIf { it in panels(charges) } ?: PANELS[0]
}
