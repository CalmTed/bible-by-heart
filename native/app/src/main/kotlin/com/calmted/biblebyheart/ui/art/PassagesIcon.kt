package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** A list: three lines, each with a dot before it, for the way to the saved passages. */
object PassagesIcon {
    const val SIZE = 24f

    fun of(lineColor: Int): Artwork = Artwork(
        SIZE, SIZE,
        listOf(
            Shape(LINES, stroke = lineColor, strokeWidth = LINE),
            Shape(DOTS, stroke = lineColor, strokeWidth = DOT),
        ),
    )

    private const val LINE = 2f

    /** A dot is a line too short to see, drawn with a round end as wide as the dot. */
    private const val DOT = 2.8f

    private const val LINES = "M9 6H20M9 12H20M9 18H20"

    private const val DOTS = "M4.5 6H4.51M4.5 12H4.51M4.5 18H4.51"
}
