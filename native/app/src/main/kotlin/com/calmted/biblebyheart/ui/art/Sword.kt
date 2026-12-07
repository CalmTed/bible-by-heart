package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Fill
import com.calmted.biblebyheart.ui.art.Artwork.Shape

/**
 * The home's sword, the app's mark. On a day already trained it is drawn in color: a steel blade,
 * a wooden grip, a golden guard and pommel; on a day not trained yet only its outline is drawn,
 * in the line color given.
 */
object Sword {
    const val WIDTH = 213f
    const val HEIGHT = 134f

    private const val BLADE = "M117.809 29.8019C103.671 45.0413 92.3238 67.4363 85.3999 77.3248L100.523 87.9144C107.447 78.0259 124.733 59.7894 133.514 40.7988C139.367 28.1408 145.502 7.58367 145.502 7.58367C145.502 7.58367 127.827 19.9779 117.809 29.8019Z"
    private const val GRIP = "M93.8323 96.2322L79.8721 86.4572C76.3224 95.2408 63.5804 109.724 63.5804 109.724L77.5406 119.499C77.5406 119.499 86.7925 102.572 93.8323 96.2322Z"
    private const val POMMEL = "M78.9174 120.463L62.2037 108.76C60.394 107.493 57.8999 107.933 56.6327 109.742L55.5193 111.333C54.2522 113.142 54.6919 115.636 56.5016 116.903L73.2153 128.607C75.0249 129.874 77.5191 129.434 78.7862 127.624L79.8997 126.034C81.1668 124.224 80.727 121.73 78.9174 120.463Z"
    private const val GUARD = "M105.972 91.7294L79.9513 73.5097C78.1417 72.2426 75.6475 72.6823 74.3804 74.492L72.8597 76.6639C71.5925 78.4735 72.0323 80.9677 73.842 82.2348L99.8625 100.455C101.672 101.722 104.166 101.282 105.433 99.4722L106.954 97.3003C108.221 95.4907 107.781 92.9965 105.972 91.7294Z"

    private val GOLD = Fill.Linear(
        53.4741f, 84.0615f, 101.969f, 116.969f,
        listOf(0xFF9D9125.toInt(), 0xFFD0BD0F.toInt(), 0xFFFFF279.toInt()),
        listOf(0f, 0.46949f, 1f),
    )

    fun of(trainedToday: Boolean, lineColor: Int): Artwork =
        if (trainedToday) colored else outline(lineColor)

    private val colored = Artwork(
        WIDTH, HEIGHT,
        listOf(
            Shape(
                BLADE,
                fill = Fill.Linear(
                    98.5049f, 36.1441f, 134.299f, 60.9688f,
                    listOf(0xFF4B4B4B.toInt(), 0xFF8E8E8E.toInt(), 0xFFBEBBBB.toInt(), 0xFFEFEFEF.toInt()),
                    listOf(0.00500457f, 0.508468f, 0.518023f, 1f),
                ),
            ),
            Shape(
                GRIP,
                fill = Fill.Linear(
                    63.2885f, 92.7213f, 90.4224f, 111.773f,
                    listOf(0xFF9D7D4D.toInt(), 0xFF947648.toInt(), 0xFF48371E.toInt()),
                    listOf(0f, 0.541346f, 1f),
                ),
            ),
            Shape(POMMEL, fill = GOLD),
            Shape(GUARD, fill = GOLD),
        ),
    )

    private fun outline(lineColor: Int) = Artwork(
        WIDTH, HEIGHT,
        listOf(BLADE, GRIP, POMMEL, GUARD).map { Shape(it, stroke = lineColor, strokeWidth = 2f) },
    )
}
