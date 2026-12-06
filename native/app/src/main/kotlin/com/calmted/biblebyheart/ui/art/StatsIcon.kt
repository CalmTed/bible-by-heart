package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** Three bars of different heights, for the way to the stats. */
object StatsIcon {
    const val SIZE = 24f

    fun of(lineColor: Int): Artwork = Artwork(SIZE, SIZE, listOf(Shape(BARS, stroke = lineColor, strokeWidth = LINE)))

    private const val LINE = 2.2f

    private const val BARS = "M5 20V13M12 20V5M19 20V10"
}
