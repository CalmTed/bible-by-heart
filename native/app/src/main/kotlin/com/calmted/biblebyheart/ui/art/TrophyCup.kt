package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Fill
import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** The milestone cup: a filled bowl on a stem and a base, two round handles, all in one color. */
object TrophyCup {
    const val SIZE = 24f

    fun of(color: Int): Artwork = Artwork(
        SIZE, SIZE,
        listOf(
            Shape(BODY, fill = Fill.Solid(color)),
            Shape(HANDLES, stroke = color, strokeWidth = HANDLE_LINE),
        ),
    )

    private const val HANDLE_LINE = 1.8f

    /** The bowl, the stem under it and the base, one filled outline each. */
    private const val BODY =
        "M6 3H18V9C18 12.3 15.3 15 12 15C8.7 15 6 12.3 6 9Z" +
            "M10.6 14H13.4V18H10.6Z" +
            "M7.5 18H16.5C17.1 18 17.5 18.4 17.5 19V21H6.5V19C6.5 18.4 6.9 18 7.5 18Z"

    /** The handles, open loops from the bowl's rim out and back to its side. */
    private const val HANDLES =
        "M6 5H4.5C3.4 5 2.6 5.8 2.8 6.9C3.1 8.6 4.4 10 6.6 10.6" +
            "M18 5H19.5C20.6 5 21.4 5.8 21.2 6.9C20.9 8.6 19.6 10 17.4 10.6"
}
