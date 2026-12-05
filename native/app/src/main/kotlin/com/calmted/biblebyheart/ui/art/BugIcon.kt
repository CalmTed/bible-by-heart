package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** The report button's bug: a round body with a seam, a head, six legs and two feelers, outlined in one color. */
object BugIcon {
    const val SIZE = 24f

    fun of(lineColor: Int): Artwork = Artwork(
        SIZE, SIZE,
        listOf(
            Shape(BODY, stroke = lineColor, strokeWidth = LINE),
            Shape(DETAILS, stroke = lineColor, strokeWidth = LINE),
        ),
    )

    private const val LINE = 1.8f

    /** An ellipse around (12, 14), five wide each way and six high, in four curves. */
    private const val BODY =
        "M12 8C14.76 8 17 10.69 17 14C17 17.31 14.76 20 12 20C9.24 20 7 17.31 7 14C7 10.69 9.24 8 12 8Z"

    private const val DETAILS =
        "M9.2 8.6C9.2 6.6 10.4 5.2 12 5.2C13.6 5.2 14.8 6.6 14.8 8.6" +
            "M12 10V20" +
            "M10.4 5.6L8.6 3.4M13.6 5.6L15.4 3.4" +
            "M7.2 11.6L4 10M7 14H3.6M7.2 16.6L4 18.4" +
            "M16.8 11.6L20 10M17 14H20.4M16.8 16.6L20 18.4"
}
