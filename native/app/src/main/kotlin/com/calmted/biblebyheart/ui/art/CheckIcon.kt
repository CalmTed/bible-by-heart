package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** A check mark for something chosen: one bent line in one color. */
object CheckIcon {
    const val SIZE = 24f

    fun of(lineColor: Int): Artwork = Artwork(SIZE, SIZE, listOf(Shape(LINE_PATH, stroke = lineColor, strokeWidth = LINE)))

    private const val LINE = 2.4f

    private const val LINE_PATH = "M5.5 12.5L10 17L18.5 7.5"
}
