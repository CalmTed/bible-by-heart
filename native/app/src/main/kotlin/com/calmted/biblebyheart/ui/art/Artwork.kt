package com.calmted.biblebyheart.ui.art

/**
 * A picture made of paths on a canvas of [width] by [height] units, drawn in order, the way the
 * artwork was drawn in its SVG. Plain data, so pictures are checked in unit tests.
 */
data class Artwork(val width: Float, val height: Float, val shapes: List<Shape>) {
    /**
     * One path: filled, outlined, or both. Outlines have round ends and corners. With [evenOdd] a
     * path inside another one cuts a hole in its fill, as SVG's fill-rule="evenodd".
     */
    data class Shape(
        val d: String,
        val fill: Fill? = null,
        val stroke: Int? = null,
        val strokeWidth: Float = 0f,
        val evenOdd: Boolean = false,
    )

    sealed interface Fill {
        data class Solid(val color: Int) : Fill

        /** A gradient along the line from (x1, y1) to (x2, y2), in canvas units, with a color at each offset. */
        data class Linear(
            val x1: Float, val y1: Float, val x2: Float, val y2: Float,
            val colors: List<Int>, val offsets: List<Float>,
        ) : Fill
    }
}
