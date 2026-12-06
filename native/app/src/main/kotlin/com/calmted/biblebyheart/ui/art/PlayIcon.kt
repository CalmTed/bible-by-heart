package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Fill
import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** A filled triangle pointing right, for the button that starts training. Its outline rounds the corners. */
object PlayIcon {
    const val SIZE = 24f

    fun of(color: Int): Artwork =
        Artwork(SIZE, SIZE, listOf(Shape(TRIANGLE, fill = Fill.Solid(color), stroke = color, strokeWidth = LINE)))

    private const val LINE = 1.6f

    private const val TRIANGLE = "M8 5L19 12L8 19Z"
}
