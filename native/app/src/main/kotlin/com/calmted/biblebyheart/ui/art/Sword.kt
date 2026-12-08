package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Fill
import com.calmted.biblebyheart.ui.art.Artwork.Shape
import com.calmted.biblebyheart.ui.art.TapEffect.Ease
import com.calmted.biblebyheart.ui.art.TapEffect.Key
import com.calmted.biblebyheart.ui.art.TapEffect.Layer
import com.calmted.biblebyheart.ui.art.TapEffect.Track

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

    /** What plays when the artwork is tapped. */
    fun tapEffect(trainedToday: Boolean, lineColor: Int): TapEffect =
        TapEffect(
            WIDTH, HEIGHT, durationMs = 1300,
            base = of(trainedToday, lineColor),
            layers = listOfNotNull(
                Layer(
                    art(
                        if (trainedToday) listOf(
                            Shape("M100 80L97.5 81.3L95.2 83.2L93.3 85.5L92 88L90.7 85.5L88.8 83.2L86.5 81.3L84 80L86.5 78.7L88.8 76.8L90.7 74.5L92 72L93.3 74.5L95.2 76.8L97.5 78.7Z", fill = Fill.Solid(0xCCFFE34D.toInt())),
                            Shape("M96.4 80L93.8 81.8L92 84.4L90.2 81.8L87.6 80L90.2 78.2L92 75.6L93.8 78.2Z", fill = Fill.Solid(0xFFFFFFFF.toInt())),
                        ) else listOf(
                            Shape("M100 80L97.5 78.7L95.2 76.8L93.3 74.5L92 72L90.7 74.5L88.8 76.8L86.5 78.7L84 80L86.5 81.3L88.8 83.2L90.7 85.5L92 88L93.3 85.5L95.2 83.2L97.5 81.3Z", stroke = lineColor, strokeWidth = 1.5f),
                        ),
                    ),
                    pivotX = 92f, pivotY = 80f,
                    alpha = Track(Key(0f, 0f), Key(0.06f, 1f, Ease.OUT), Key(0.36f, 1f), Key(0.42f, 0f, Ease.IN)),
                    x = Track(Key(0f, 0f), Key(0.04f, 0f), Key(0.4f, 46.46f)),
                    y = Track(Key(0f, 0f), Key(0.04f, 0f), Key(0.4f, -59.8f)),
                ),
                Layer(
                    art(
                        if (trainedToday) listOf(
                            Shape("M155.5 15L153.6 15.8L151.4 17.1L147.8 20.3L144.6 23.9L143.3 26.1L142.5 28L141.7 26.1L140.4 23.9L137.2 20.3L133.6 17.1L131.4 15.8L129.5 15L131.4 14.2L133.6 12.9L137.2 9.7L140.4 6.1L141.7 3.9L142.5 2L143.3 3.9L144.6 6.1L147.8 9.7L151.4 12.9L153.6 14.2Z", fill = Fill.Solid(0xCCFFE34D.toInt())),
                            Shape("M149.7 15L147.4 16.2L145.4 17.9L143.7 19.9L142.5 22.1L141.3 19.9L139.6 17.9L137.6 16.2L135.3 15L137.6 13.8L139.6 12.1L141.3 10.1L142.5 7.8L143.7 10.1L145.4 12.1L147.4 13.8Z", fill = Fill.Solid(0xFFFFFFFF.toInt())),
                        ) else listOf(
                            Shape("M155.5 15L153.6 14.2L151.4 12.9L147.8 9.7L144.6 6.1L143.3 3.9L142.5 2L141.7 3.9L140.4 6.1L137.2 9.7L133.6 12.9L131.4 14.2L129.5 15L131.4 15.8L133.6 17.1L137.2 20.3L140.4 23.9L141.7 26.1L142.5 28L143.3 26.1L144.6 23.9L147.8 20.3L151.4 17.1L153.6 15.8Z", stroke = lineColor, strokeWidth = 1.5f),
                        ),
                    ),
                    pivotX = 142.5f, pivotY = 15f,
                    alpha = Track(Key(0f, 0f), Key(0.36f, 0f), Key(0.42f, 1f, Ease.OUT), Key(0.8f, 0f, Ease.IN)),
                    rotation = Track(Key(0f, 0f), Key(0.36f, 0f), Key(0.82f, 90f, Ease.OUT)),
                    scaleX = Track(Key(0f, 0f), Key(0.36f, 0f), Key(0.5f, 1.25f, Ease.OUT_BACK), Key(0.82f, 0.2f, Ease.IN)),
                    scaleY = Track(Key(0f, 0f), Key(0.36f, 0f), Key(0.5f, 1.25f, Ease.OUT_BACK), Key(0.82f, 0.2f, Ease.IN)),
                ),
                Layer(
                    art(
                        if (trainedToday) listOf(
                            Shape("M146.5 15L144.8 17.3L142.5 19L140.2 17.3L138.5 15L140.2 12.7L142.5 11L144.8 12.7Z", fill = Fill.Solid(0xFFFFFFFF.toInt())),
                        ) else listOf(
                            Shape("M146.5 15L144.8 12.7L142.5 11L140.2 12.7L138.5 15L140.2 17.3L142.5 19L144.8 17.3Z", stroke = lineColor, strokeWidth = 1.2f),
                        ),
                    ),
                    pivotX = 142.5f, pivotY = 15f,
                    alpha = Track(Key(0f, 0f), Key(0.4f, 0f), Key(0.44f, 1f, Ease.OUT), Key(0.82f, 0f, Ease.IN)),
                    x = Track(Key(0f, 0f), Key(0.4f, 0f), Key(0.82f, -3.8203f, Ease.OUT)),
                    y = Track(Key(0f, 0f), Key(0.4f, 0f), Key(0.82f, -21.6658f, Ease.OUT)),
                    scaleX = Track(Key(0f, 1f), Key(0.4f, 1f), Key(0.82f, 0.3f, Ease.IN)),
                    scaleY = Track(Key(0f, 1f), Key(0.4f, 1f), Key(0.82f, 0.3f, Ease.IN)),
                ),
                Layer(
                    art(
                        if (trainedToday) listOf(
                            Shape("M147.5 15L145.4 17.9L142.5 20L139.6 17.9L137.5 15L139.6 12.1L142.5 10L145.4 12.1Z", fill = Fill.Solid(0xFFFFF279.toInt())),
                        ) else listOf(
                            Shape("M147.5 15L145.4 12.1L142.5 10L139.6 12.1L137.5 15L139.6 17.9L142.5 20L145.4 17.9Z", stroke = lineColor, strokeWidth = 1.2f),
                        ),
                    ),
                    pivotX = 142.5f, pivotY = 15f,
                    alpha = Track(Key(0f, 0f), Key(0.42f, 0f), Key(0.46f, 1f, Ease.OUT), Key(0.84f, 0f, Ease.IN)),
                    x = Track(Key(0f, 0f), Key(0.42f, 0f), Key(0.84f, 14f, Ease.OUT)),
                    y = Track(Key(0f, 0f), Key(0.42f, 0f), Key(0.84f, -24.2487f, Ease.OUT)),
                    scaleX = Track(Key(0f, 1f), Key(0.42f, 1f), Key(0.84f, 0.3f, Ease.IN)),
                    scaleY = Track(Key(0f, 1f), Key(0.42f, 1f), Key(0.84f, 0.3f, Ease.IN)),
                ),
                Layer(
                    art(
                        if (trainedToday) listOf(
                            Shape("M146.5 15L144.8 17.3L142.5 19L140.2 17.3L138.5 15L140.2 12.7L142.5 11L144.8 12.7Z", fill = Fill.Solid(0xFFFFFFFF.toInt())),
                        ) else listOf(
                            Shape("M146.5 15L144.8 12.7L142.5 11L140.2 12.7L138.5 15L140.2 17.3L142.5 19L144.8 17.3Z", stroke = lineColor, strokeWidth = 1.2f),
                        ),
                    ),
                    pivotX = 142.5f, pivotY = 15f,
                    alpha = Track(Key(0f, 0f), Key(0.44f, 0f), Key(0.48f, 1f, Ease.OUT), Key(0.86f, 0f, Ease.IN)),
                    x = Track(Key(0f, 0f), Key(0.44f, 0f), Key(0.86f, 22.5526f, Ease.OUT)),
                    y = Track(Key(0f, 0f), Key(0.44f, 0f), Key(0.86f, -8.2085f, Ease.OUT)),
                    scaleX = Track(Key(0f, 1f), Key(0.44f, 1f), Key(0.86f, 0.3f, Ease.IN)),
                    scaleY = Track(Key(0f, 1f), Key(0.44f, 1f), Key(0.86f, 0.3f, Ease.IN)),
                ),
                Layer(
                    art(
                        if (trainedToday) listOf(
                            Shape("M146 15L144.5 17L142.5 18.5L140.5 17L139 15L140.5 13L142.5 11.5L144.5 13Z", fill = Fill.Solid(0xFFFFF279.toInt())),
                        ) else listOf(
                            Shape("M146 15L144.5 13L142.5 11.5L140.5 13L139 15L140.5 17L142.5 18.5L144.5 17Z", stroke = lineColor, strokeWidth = 1.2f),
                        ),
                    ),
                    pivotX = 142.5f, pivotY = 15f,
                    alpha = Track(Key(0f, 0f), Key(0.46f, 0f), Key(0.5f, 1f, Ease.OUT), Key(0.88f, 0f, Ease.IN)),
                    x = Track(Key(0f, 0f), Key(0.46f, 0f), Key(0.88f, 16.9145f, Ease.OUT)),
                    y = Track(Key(0f, 0f), Key(0.46f, 0f), Key(0.88f, 6.1564f, Ease.OUT)),
                    scaleX = Track(Key(0f, 1f), Key(0.46f, 1f), Key(0.88f, 0.3f, Ease.IN)),
                    scaleY = Track(Key(0f, 1f), Key(0.46f, 1f), Key(0.88f, 0.3f, Ease.IN)),
                ),
                Layer(
                    art(
                        if (trainedToday) listOf(
                            Shape("M146 15L144.5 17L142.5 18.5L140.5 17L139 15L140.5 13L142.5 11.5L144.5 13Z", fill = Fill.Solid(0xFFFFFFFF.toInt())),
                        ) else listOf(
                            Shape("M146 15L144.5 13L142.5 11.5L140.5 13L139 15L140.5 17L142.5 18.5L144.5 17Z", stroke = lineColor, strokeWidth = 1.2f),
                        ),
                    ),
                    pivotX = 142.5f, pivotY = 15f,
                    alpha = Track(Key(0f, 0f), Key(0.48f, 0f), Key(0.52f, 1f, Ease.OUT), Key(0.9f, 0f, Ease.IN)),
                    x = Track(Key(0f, 0f), Key(0.48f, 0f), Key(0.9f, -12.2567f, Ease.OUT)),
                    y = Track(Key(0f, 0f), Key(0.48f, 0f), Key(0.9f, -10.2846f, Ease.OUT)),
                    scaleX = Track(Key(0f, 1f), Key(0.48f, 1f), Key(0.9f, 0.3f, Ease.IN)),
                    scaleY = Track(Key(0f, 1f), Key(0.48f, 1f), Key(0.9f, 0.3f, Ease.IN)),
                ),
                Layer(
                    art(
                        if (trainedToday) listOf(
                            Shape("M145.5 15L144.2 16.7L142.5 18L140.8 16.7L139.5 15L140.8 13.3L142.5 12L144.2 13.3Z", fill = Fill.Solid(0xFFFFF279.toInt())),
                        ) else listOf(
                            Shape("M145.5 15L144.2 13.3L142.5 12L140.8 13.3L139.5 15L140.8 16.7L142.5 18L144.2 16.7Z", stroke = lineColor, strokeWidth = 1.2f),
                        ),
                    ),
                    pivotX = 142.5f, pivotY = 15f,
                    alpha = Track(Key(0f, 0f), Key(0.5f, 0f), Key(0.54f, 1f, Ease.OUT), Key(0.92f, 0f, Ease.IN)),
                    x = Track(Key(0f, 0f), Key(0.5f, 0f), Key(0.92f, 26.0455f, Ease.OUT)),
                    y = Track(Key(0f, 0f), Key(0.5f, 0f), Key(0.92f, -21.8548f, Ease.OUT)),
                    scaleX = Track(Key(0f, 1f), Key(0.5f, 1f), Key(0.92f, 0.3f, Ease.IN)),
                    scaleY = Track(Key(0f, 1f), Key(0.5f, 1f), Key(0.92f, 0.3f, Ease.IN)),
                ),
            ),
        )

    private fun art(shapes: List<Shape>) = Artwork(WIDTH, HEIGHT, shapes)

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
