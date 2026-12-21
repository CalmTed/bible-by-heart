package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.stats.DayTotal
import com.calmted.biblebyheart.stats.Heatmap
import com.calmted.biblebyheart.ui.kit.Entrance
import com.calmted.biblebyheart.ui.theme.Metrics

/** Where [day] stands in the chart, in the chart's own pixels. */
data class DayBox(val day: DayTotal, val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * Where each of [shown]'s days stands in a chart [width] by [height] pixels, with names of days
 * [nameHeight] and numbers [numberHeight] high, at [density] pixels per dp. Everything stands on
 * the bottom, so on a tall screen the room left is above it.
 *
 * A week is a bar a day, as tall as its share of the biggest day, a day with nothing a low one.
 * A month is a heatmap with a row a week, this week the lowest, over the names of the days.
 * Several months are a heatmap with a column a week, as [Heatmap] draws it. A heatmap ends with
 * today; the bars name the whole week.
 */
class DaysLayout(
    private val shown: HomeDays,
    private val width: Float,
    private val height: Float,
    private val nameHeight: Float,
    private val numberHeight: Float,
    private val density: Float,
) {
    private val form = shown.form

    /** Under the days of a week or a month: their names and the room above them. */
    private val nameRoom = nameHeight + Metrics.SPACE_XS * density

    /** An empty day's bar: its number and the room around it. */
    private val lowest = numberHeight + 2 * NUMBER_PAD * density

    /** From one column to the next, a gap included. */
    val step: Float = when (form) {
        DaysForm.WEEK -> width / DAYS
        // Never narrower on a low screen, so the names under the columns stay apart.
        DaysForm.MONTH -> minOf(width / DAYS, MONTH_STEP * density)
        DaysForm.MONTHS -> minOf(
            (width - Heatmap.LABEL_WIDTH * density) / form.weeks, (height - Heatmap.MONTHS_HEIGHT * density) / DAYS, MONTHS_STEP * density,
        )
    }

    /** From one row of a heatmap to the next, a gap included. */
    private val rowStep: Float = if (form == DaysForm.MONTH) minOf(step, (height - nameRoom) / form.weeks) else step

    /** Where the first column begins; a heatmap stands in the middle with its labels. */
    val left: Float = when (form) {
        DaysForm.WEEK -> 0f
        DaysForm.MONTH -> (width - DAYS * step) / 2
        DaysForm.MONTHS -> (width + Heatmap.LABEL_WIDTH * density - form.weeks * step) / 2
    }

    /** Where the first row of a heatmap begins. */
    val top: Float = when (form) {
        DaysForm.WEEK -> 0f
        DaysForm.MONTH -> height - nameRoom - form.weeks * rowStep
        DaysForm.MONTHS -> height - DAYS * step
    }

    /** Every day drawn, the oldest first; none while there is no room. */
    val boxes: List<DayBox> = if (step <= 0f || rowStep <= 0f) emptyList() else if (form == DaysForm.WEEK) bars() else cells()

    private fun bars(): List<DayBox> {
        val barWidth = minOf(step - Metrics.SPACE_S * density, BAR_WIDTH * density)
        val bottom = height - nameRoom
        val tallest = minOf(bottom, BAR_MAX * density)
        if (tallest <= 0f) return emptyList()
        val low = minOf(tallest, lowest)
        val most = shown.days.maxOfOrNull { it.total } ?: 0
        return shown.days.mapIndexed { i, day ->
            val share = if (most > 0) day.total.toFloat() / most else 0f
            val x = step * i + (step - barWidth) / 2
            DayBox(day, x, bottom - low - (tallest - low) * share, x + barWidth, bottom)
        }
    }

    private fun cells(): List<DayBox> {
        val gapX = step * (1 - Heatmap.CELL_SHARE) / 2
        val gapY = rowStep * (1 - Heatmap.CELL_SHARE) / 2
        return shown.days.filter { !it.date.isAfter(shown.today) }.mapIndexed { i, day ->
            val week = i / DAYS
            val weekday = i % DAYS
            val x = left + step * (if (form == DaysForm.MONTH) weekday else week)
            val y = top + rowStep * (if (form == DaysForm.MONTH) week else weekday)
            DayBox(day, x + gapX, y + gapY, x + step - gapX, y + rowStep - gapY)
        }
    }

    /**
     * Box [index] while the days grow in one after another, the whole growth [shown] of the way
     * (see [Entrance.grown]): a bar rises from an empty day's height, a cell grows around its middle.
     */
    fun grown(index: Int, shown: Float): DayBox {
        val box = boxes[index]
        val share = Entrance.grown(shown, index, boxes.size)
        if (form != DaysForm.WEEK) return if (share < 1f) scaled(box, share) else box
        val low = minOf(lowest, box.bottom - box.top)
        return box.copy(top = box.bottom - low - (box.bottom - box.top - low) * share)
    }

    /** The trained day a touch at [x], [y] means; null for a day with nothing trained or no day. */
    fun dayAt(x: Float, y: Float): DayTotal? {
        if (x.isNaN() || y.isNaN() || boxes.isEmpty() || x < left || y < top) return null
        val column = ((x - left) / step).toInt()
        val row = ((y - top) / rowStep).toInt()
        val index = when (form) {
            DaysForm.WEEK -> column
            DaysForm.MONTH -> if (column < DAYS) row * DAYS + column else return null
            DaysForm.MONTHS -> if (row < DAYS) column * DAYS + row else return null
        }
        return boxes.getOrNull(index)?.day?.takeIf { it.trained }
    }

    /** The least height, in pixels, that still shows the form well. */
    val leastHeight: Float = when (form) {
        DaysForm.WEEK -> nameRoom + lowest + BAR_SPREAD * density
        DaysForm.MONTH -> nameRoom + form.weeks * MONTH_STEP_LEAST * density
        DaysForm.MONTHS -> (Heatmap.MONTHS_HEIGHT + DAYS * MONTHS_STEP_LEAST) * density
    }

    companion object {
        private const val DAYS = 7

        /** The tallest a bar gets, in dp. */
        private const val BAR_MAX = 136f

        /** The widest a bar gets, in dp; on a narrow screen it is narrower. */
        private const val BAR_WIDTH = 32f

        /** The least a full bar stands above an empty one, in dp, so a small screen still shows which days were bigger. */
        private const val BAR_SPREAD = 40f

        /** Room around the number inside its bar, in dp. */
        const val NUMBER_PAD = 4f

        /** The most from one day of a month to the next, and the least from one week to the next, in dp. */
        private const val MONTH_STEP = 34f
        private const val MONTH_STEP_LEAST = 20f

        /** The most and the least from one day of several months to the next, in dp. */
        private const val MONTHS_STEP = 28f
        private const val MONTHS_STEP_LEAST = 14f

        /** [box] at [scale] of its size around its middle. */
        fun scaled(box: DayBox, scale: Float): DayBox {
            val x = (box.left + box.right) / 2
            val y = (box.top + box.bottom) / 2
            val halfWidth = (box.right - box.left) / 2 * scale
            val halfHeight = (box.bottom - box.top) / 2 * scale
            return box.copy(left = x - halfWidth, top = y - halfHeight, right = x + halfWidth, bottom = y + halfHeight)
        }

        /** The place [t] of the way from [from] to [to], for the day of [to]. */
        fun between(from: DayBox, to: DayBox, t: Float): DayBox {
            fun mix(a: Float, b: Float) = a + (b - a) * t
            return DayBox(to.day, mix(from.left, to.left), mix(from.top, to.top), mix(from.right, to.right), mix(from.bottom, to.bottom))
        }

        /** A day's number as its bar shows it: thousands rounded to a "k", so it fits the bar. */
        fun number(total: Int): String = if (total < 1000) total.toString() else "${Math.round(total / 1000f)}k"
    }
}
