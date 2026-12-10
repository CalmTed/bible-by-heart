package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.art.Artwork.Fill
import com.calmted.biblebyheart.ui.art.Artwork.Shape

/**
 * The dove for home from Easter to Ascension: white, flying to the right with both wings raised
 * high and an olive branch in its beak, in a soft glow. On a day already trained it is drawn in
 * color; on a day not trained yet only its outline is drawn, in the line color given.
 */
object Dove {
    const val WIDTH = 280f
    const val HEIGHT = 200f

    fun of(trainedToday: Boolean, lineColor: Int): Artwork =
        if (trainedToday) colored else outline(lineColor)

    private val colored = Artwork(
        WIDTH, HEIGHT,
        listOf(
            Shape("M244 96C244 142.4 206.4 180 160 180C113.6 180 76 142.4 76 96C76 49.6 113.6 12 160 12C206.4 12 244 49.6 244 96Z", fill = Fill.Solid(0x24FFD66E.toInt())),
            Shape("M222 96C222 130.2 194.2 158 160 158C125.8 158 98 130.2 98 96C98 61.8 125.8 34 160 34C194.2 34 222 61.8 222 96Z", fill = Fill.Solid(0x33FFD66E.toInt())),
            Shape("M200 96C200 118.1 182.1 136 160 136C137.9 136 120 118.1 120 96C120 73.9 137.9 56 160 56C182.1 56 200 73.9 200 96Z", fill = Fill.Solid(0x42FFD66E.toInt())),
            Shape("M126.5 125.7C119.6 120.8 115.2 114.3 113.5 106C108.2 99.7 105.8 92.4 106.4 84.2C102.9 77 102.4 69.5 105.1 61.9C103.4 54.1 104.7 46.9 109.2 40.2C109.5 32.4 112.6 26 118.5 20.8C120.9 13.5 125.7 8.2 132.8 5C130.7 44.6 131.7 84.1 141.1 119.4", fill = Fill.Solid(0xFFE6DDCF.toInt()), stroke = 0xFFC2B39C.toInt(), strokeWidth = 1.3f),
            Shape("M127 119.8C105 89.8 109.1 33.2 125.8 14.7M131.3 118.3C114 88.5 116.4 36 127.9 15.4M135.6 116.7C123.1 87.2 123.6 38.9 130.1 16.2", stroke = 0xFFC9BBA6.toInt(), strokeWidth = 1.1f),
            Shape("M157.2 114.2C144.2 111.6 132.8 118.4 123.4 126.7C99.5 147.5 67.2 161 44.4 168.3L20.4 156.9L36 170.4L14.2 170.4L34 177.7L17.3 186L42.3 182.9L31.9 192.2L61 183.9C88 181.8 124.4 175.6 145.2 153.8C155.6 143.4 164 134 169.2 129.8L179 125.7L170.2 120.5C169.2 115.3 164 112.2 157.2 114.2Z", fill = Fill.Solid(0xFFFFFFFF.toInt()), stroke = 0xFFC2B39C.toInt(), strokeWidth = 1.3f),
            Shape("M62 176.6L36 173.5M64.1 171.4L40.2 167.3M61 180.8L40.2 180.8", stroke = 0xFFD6C9B5.toInt(), strokeWidth = 1.1f),
            Shape("M103.6 147.5C94.8 148.4 86.7 146.3 79.4 141.1C71.6 140.2 65.4 136.5 60.7 130.2C53.9 127.6 49.4 122.8 47.1 115.9C41.5 111.7 38.6 106.1 38.4 99.1C34 93.8 32.6 87.8 34.2 81.1C31.1 74.9 31.2 68.8 34.3 62.7C32.6 56.2 33.9 50.3 38.3 45.1C38 38.5 40.6 33.3 45.9 29.4C47.2 23.1 50.8 18.8 56.8 16.5C82.8 43.5 92.2 101.8 124.4 138.2", fill = Fill.Solid(0xFFFBF8F2.toInt()), stroke = 0xFFC2B39C.toInt(), strokeWidth = 1.3f),
            Shape("M99.2 143.7C40 130 33.9 46.4 50.3 27.4M104.6 141.2C53.5 123.4 45.7 45.2 53.8 26.9M109.9 138.7C66.9 116.8 57.4 44.1 57.3 26.5M115.2 136.3C80.4 110.2 69.2 42.9 60.7 26", stroke = 0xFFD6C9B5.toInt(), strokeWidth = 1.1f),
            Shape("M173.3 124.6C183.7 118.4 195.2 105.9 205.6 89.3", stroke = 0xFF6B7A35.toInt(), strokeWidth = 1.6f),
            Shape("M182.3 118C187.4 122.6 194.1 121.9 194.3 121.3C194.5 120.7 189.1 116.6 182.3 118Z", fill = Fill.Solid(0xFF93A84E.toInt())),
            Shape("M186.8 113.6C188.6 107.2 184.8 101.9 184.2 102.1C183.6 102.2 182.5 108.5 186.8 113.6Z", fill = Fill.Solid(0xFF7F9440.toInt())),
            Shape("M192.1 107.9C197.2 111.7 203.1 110 203.2 109.3C203.3 108.7 198 105.5 192.1 107.9Z", fill = Fill.Solid(0xFF93A84E.toInt())),
            Shape("M196.6 102.2C197.8 96.2 193.6 92 193 92.3C192.4 92.5 191.9 98.3 196.6 102.2Z", fill = Fill.Solid(0xFF7F9440.toInt())),
            Shape("M201.1 96C206 99.3 211.1 96.9 211.1 96.3C211.1 95.7 206.2 93 201.1 96Z", fill = Fill.Solid(0xFF93A84E.toInt())),
            Shape("M205.2 89.8C210.4 87.5 210.7 82.2 210.2 81.8C209.7 81.5 205.1 84.2 205.2 89.8Z", fill = Fill.Solid(0xFF7F9440.toInt())),
            Shape("M164.7 118.4C164.7 119.4 163.9 120.2 162.9 120.2C161.9 120.2 161.1 119.4 161.1 118.4C161.1 117.4 161.9 116.6 162.9 116.6C163.9 116.6 164.7 117.4 164.7 118.4Z", fill = Fill.Solid(0xFF3A322A.toInt())),
        ),
    )

    private fun outline(lineColor: Int) = Artwork(
        WIDTH, HEIGHT,
        listOf(
            Shape("M126.5 125.7C119.6 120.8 115.2 114.3 113.5 106C108.2 99.7 105.8 92.4 106.4 84.2C102.9 77 102.4 69.5 105.1 61.9C103.4 54.1 104.7 46.9 109.2 40.2C109.5 32.4 112.6 26 118.5 20.8C120.9 13.5 125.7 8.2 132.8 5C130.7 44.6 131.7 84.1 141.1 119.4", stroke = lineColor, strokeWidth = 2.2f),
            Shape("M127 119.8C105 89.8 109.1 33.2 125.8 14.7M131.3 118.3C114 88.5 116.4 36 127.9 15.4M135.6 116.7C123.1 87.2 123.6 38.9 130.1 16.2", stroke = lineColor, strokeWidth = 1.6f),
            Shape("M96 145.9C78.1 156.2 59.2 163.6 44.4 168.3L20.4 156.9L36 170.4L14.2 170.4L34 177.7L17.3 186L42.3 182.9L31.9 192.2L61 183.9C88 181.8 124.4 175.6 145.2 153.8C155.6 143.4 164 134 169.2 129.8L179 125.7L170.2 120.5C169.2 115.3 164 112.2 157.2 114.2C144.2 111.6 132.8 118.4 123.4 126.7", stroke = lineColor, strokeWidth = 2.2f),
            Shape("M62 176.6L36 173.5M64.1 171.4L40.2 167.3M61 180.8L40.2 180.8", stroke = lineColor, strokeWidth = 1.6f),
            Shape("M103.6 147.5C94.8 148.4 86.7 146.3 79.4 141.1C71.6 140.2 65.4 136.5 60.7 130.2C53.9 127.6 49.4 122.8 47.1 115.9C41.5 111.7 38.6 106.1 38.4 99.1C34 93.8 32.6 87.8 34.2 81.1C31.1 74.9 31.2 68.8 34.3 62.7C32.6 56.2 33.9 50.3 38.3 45.1C38 38.5 40.6 33.3 45.9 29.4C47.2 23.1 50.8 18.8 56.8 16.5C82.8 43.5 92.2 101.8 124.4 138.2", stroke = lineColor, strokeWidth = 2.2f),
            Shape("M99.2 143.7C40 130 33.9 46.4 50.3 27.4M104.6 141.2C53.5 123.4 45.7 45.2 53.8 26.9M109.9 138.7C66.9 116.8 57.4 44.1 57.3 26.5M115.2 136.3C80.4 110.2 69.2 42.9 60.7 26", stroke = lineColor, strokeWidth = 1.6f),
            Shape("M173.3 124.6C183.7 118.4 195.2 105.9 205.6 89.3", stroke = lineColor, strokeWidth = 1.8f),
            Shape("M182.3 118C187.4 122.6 194.1 121.9 194.3 121.3C194.5 120.7 189.1 116.6 182.3 118Z", stroke = lineColor, strokeWidth = 1.6f),
            Shape("M186.8 113.6C188.6 107.2 184.8 101.9 184.2 102.1C183.6 102.2 182.5 108.5 186.8 113.6Z", stroke = lineColor, strokeWidth = 1.6f),
            Shape("M192.1 107.9C197.2 111.7 203.1 110 203.2 109.3C203.3 108.7 198 105.5 192.1 107.9Z", stroke = lineColor, strokeWidth = 1.6f),
            Shape("M196.6 102.2C197.8 96.2 193.6 92 193 92.3C192.4 92.5 191.9 98.3 196.6 102.2Z", stroke = lineColor, strokeWidth = 1.6f),
            Shape("M201.1 96C206 99.3 211.1 96.9 211.1 96.3C211.1 95.7 206.2 93 201.1 96Z", stroke = lineColor, strokeWidth = 1.6f),
            Shape("M205.2 89.8C210.4 87.5 210.7 82.2 210.2 81.8C209.7 81.5 205.1 84.2 205.2 89.8Z", stroke = lineColor, strokeWidth = 1.6f),
            Shape("M164.7 118.4C164.7 119.4 163.9 120.2 162.9 120.2C161.9 120.2 161.1 119.4 161.1 118.4C161.1 117.4 161.9 116.6 162.9 116.6C163.9 116.6 164.7 117.4 164.7 118.4Z", fill = Fill.Solid(lineColor)),
        ),
    )
}
