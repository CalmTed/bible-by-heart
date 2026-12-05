package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** Line icons on a 24-unit square, drawn in one [color]. */
object Icons {
    private const val SIZE = 24f
    private const val LINE = 1.8f

    private fun icon(color: Int, vararg paths: String) =
        Artwork(SIZE, SIZE, paths.map { Shape(it, stroke = color, strokeWidth = LINE) })

    /** An open book: the text of a passage. */
    fun book(color: Int) = icon(
        color,
        "M12 6.5C10 5 7 4.5 3 5V19C7 18.5 10 19 12 20.5C14 19 17 18.5 21 19V5C17 4.5 14 5 12 6.5Z",
        "M12 6.5V20.5",
    )

    /** A bookmark: where a passage is written. */
    fun bookmark(color: Int) = icon(color, "M7 3.5H17V20.5L12 16.5L7 20.5Z")

    /** A calendar with a tick: a little every day. */
    fun calendar(color: Int) = icon(
        color,
        "M4 6H20V20H4Z",
        "M4 10H20",
        "M8 3.5V7.5",
        "M16 3.5V7.5",
        "M9 15L11 17L15 13",
    )

    /** A crossed-out circle: something the app does not do. */
    fun not(color: Int) = icon(
        color,
        "M12 4C16.42 4 20 7.58 20 12C20 16.42 16.42 20 12 20C7.58 20 4 16.42 4 12C4 7.58 7.58 4 12 4Z",
        "M6.5 6.5L17.5 17.5",
    )

    /** A phone: everything stays on it. */
    fun phone(color: Int) = icon(color, "M7.5 3H16.5V21H7.5Z", "M11 18H13")
}
