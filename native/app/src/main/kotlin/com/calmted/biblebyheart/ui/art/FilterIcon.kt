package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** A funnel, for a button that chooses what a list hides. */
object FilterIcon {
    const val SIZE = 24f

    fun of(lineColor: Int): Artwork = Artwork(SIZE, SIZE, listOf(Shape(FUNNEL, stroke = lineColor, strokeWidth = LINE)))

    private const val LINE = 2.2f

    private const val FUNNEL = "M4 5H20L14 12.5V19L10 17V12.5Z"
}
