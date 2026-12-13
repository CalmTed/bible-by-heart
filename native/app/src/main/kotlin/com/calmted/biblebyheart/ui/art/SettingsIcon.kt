package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Shape

/** Two sliders, each a line with a round knob on it, for the button that opens settings. */
object SettingsIcon {
    const val SIZE = 24f

    fun of(lineColor: Int): Artwork = Artwork(SIZE, SIZE, listOf(Shape(SLIDERS, stroke = lineColor, strokeWidth = LINE)))

    private const val LINE = 2f

    /** The knobs are circles of 2.6 around (15, 7) and (9, 17), in four curves each; the lines stop at them. */
    private const val SLIDERS =
        "M3 7H12.4M17.6 7H21" +
            "M15 4.4C16.436 4.4 17.6 5.564 17.6 7C17.6 8.436 16.436 9.6 15 9.6C13.564 9.6 12.4 8.436 12.4 7C12.4 5.564 13.564 4.4 15 4.4Z" +
            "M3 17H6.4M11.6 17H21" +
            "M9 14.4C10.436 14.4 11.6 15.564 11.6 17C11.6 18.436 10.436 19.6 9 19.6C7.564 19.6 6.4 18.436 6.4 17C6.4 15.564 7.564 14.4 9 14.4Z"
}
