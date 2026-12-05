package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** Three lines, each shorter than the one above, for a button that orders a list. */
object SortIcon {
    const val SIZE = 24f

    fun of(lineColor: Int): Artwork = Artwork(SIZE, SIZE, listOf(Shape(LINES, stroke = lineColor, strokeWidth = LINE)))

    private const val LINE = 2.2f

    private const val LINES = "M4 7H20M4 12H15M4 17H10"
}
