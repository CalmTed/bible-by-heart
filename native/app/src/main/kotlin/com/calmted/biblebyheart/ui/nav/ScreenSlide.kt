package com.calmted.biblebyheart.ui.nav

/**
 * Where the screens of a transition are, for a progress from 0 (the top screen is just off the
 * right edge) to 1 (it covers the display). The progress rides a spring, so it can pass 1 for
 * a moment: the screens stop at the edge, while the parts carry the overshoot as a small bounce
 * of the content.
 */
object ScreenSlide {
    /** How far the screen below moves left while the top one comes in, as a share of the width. */
    const val UNDER_SHIFT = 0.25f

    /** How dark the screen below gets once fully covered. */
    const val SCRIM_ALPHA = 0.2f

    /** How far behind its predecessor each part trails, as a share of the progress. */
    const val PART_LAG = 0.05f

    /** Parts after this many trail no further, so a long column is not slow to arrive. */
    const val MAX_LAGGING_PARTS = 5

    /** The top screen's offset from its place, in pixels. */
    fun overOffset(progress: Float, width: Int): Float = (1f - screen(progress)) * width

    /** The offset of the screen below, in pixels. */
    fun underOffset(progress: Float, width: Int): Float = -UNDER_SHIFT * screen(progress) * width

    /** The opacity of the shade over the screen below. */
    fun scrimAlpha(progress: Float): Float = SCRIM_ALPHA * screen(progress)

    /**
     * The offset of part [index] of the top screen in pixels, relative to the screen: how far it
     * trails behind the screen's edge.
     */
    fun partOffset(progress: Float, index: Int, width: Int): Float {
        val lag = PART_LAG * index.coerceAtMost(MAX_LAGGING_PARTS)
        val part = ((progress - lag) / (1f - lag)).coerceAtLeast(0f)
        return (screen(progress) - part) * width
    }

    private fun screen(progress: Float) = progress.coerceIn(0f, 1f)
}
