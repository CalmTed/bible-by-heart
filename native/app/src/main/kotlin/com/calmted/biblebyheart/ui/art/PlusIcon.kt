package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** A plus for an add button: two crossing lines in one color. */
object PlusIcon {
    const val SIZE = 24f

    fun of(lineColor: Int): Artwork = Artwork(SIZE, SIZE, listOf(Shape(LINES, stroke = lineColor, strokeWidth = LINE)))

    private const val LINE = 2.2f

    private const val LINES = "M12 4.5V19.5M4.5 12H19.5"
}
