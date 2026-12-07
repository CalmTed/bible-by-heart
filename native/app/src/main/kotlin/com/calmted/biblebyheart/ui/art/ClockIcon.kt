package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** A clock face with its two hands, for the way to the calendar of days trained. */
object ClockIcon {
    const val SIZE = 24f

    fun of(lineColor: Int): Artwork = Artwork(SIZE, SIZE, listOf(Shape(CLOCK, stroke = lineColor, strokeWidth = LINE)))

    private const val LINE = 2.2f

    private const val CLOCK = "M12 3C16.97 3 21 7.03 21 12C21 16.97 16.97 21 12 21C7.03 21 3 16.97 3 12C3 7.03 7.03 3 12 3Z" +
        "M12 7V12L15 14"
}
