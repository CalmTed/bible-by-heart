package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** An open angle pointing back (left) or forward (right), for stepping to the previous or next item. */
object ChevronIcon {
    const val SIZE = 24f

    fun of(lineColor: Int, forward: Boolean): Artwork =
        Artwork(SIZE, SIZE, listOf(Shape(if (forward) FORWARD else BACK, stroke = lineColor, strokeWidth = LINE)))

    private const val LINE = 2.2f

    private const val BACK = "M15 5L8 12L15 19"
    private const val FORWARD = "M9 5L16 12L9 19"
}
