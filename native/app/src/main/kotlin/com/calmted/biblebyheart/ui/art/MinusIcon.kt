package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** A minus for a remove button: one line in one color. */
object MinusIcon {
    const val SIZE = 24f

    fun of(lineColor: Int): Artwork = Artwork(SIZE, SIZE, listOf(Shape(LINE_PATH, stroke = lineColor, strokeWidth = LINE)))

    private const val LINE = 2.2f

    private const val LINE_PATH = "M4.5 12H19.5"
}
