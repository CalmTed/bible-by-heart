package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** A cross for leaving something: two crossing lines in one color. */
object CloseIcon {
    const val SIZE = 24f

    fun of(lineColor: Int): Artwork = Artwork(SIZE, SIZE, listOf(Shape(LINES, stroke = lineColor, strokeWidth = LINE)))

    private const val LINE = 2.2f

    private const val LINES = "M6 6L18 18M18 6L6 18"
}
