package com.calmted.biblebyheart.stats

import android.graphics.Canvas
import android.graphics.Paint
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle as DateNameStyle
import java.util.Locale

/**
 * The words around a heatmap with a column a week: the short names of Monday, Wednesday and
 * Friday at its left, a month's short name above the first week that starts in it.
 */
class HeatmapLabels(private val theme: Theme, private val locale: Locale) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = theme.typeface(TextStyle.Font.SANS)
        textSize = theme.dp(SIZE)
    }

    /**
     * Draws them around the [weeks] up to the week of [today], whose first day stands at [left] and
     * [top] with [step] from one to the next; no word passes [right].
     */
    fun draw(canvas: Canvas, today: LocalDate, weeks: Int, left: Float, top: Float, step: Float, right: Float, alpha: Int = OPAQUE) {
        paint.color = theme.palette.textSecond
        paint.alpha = alpha
        val gap = step * (1 - Heatmap.CELL_SHARE) / 2
        paint.textAlign = Paint.Align.RIGHT
        for (row in listOf(0, 2, 4)) {
            val name = DayOfWeek.of(row + 1).getDisplayName(DateNameStyle.SHORT_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }
            val baseline = top + row * step + gap + step * Heatmap.CELL_SHARE * BASELINE
            canvas.drawText(name, left + gap - theme.dp(GAP), baseline, paint)
        }
        paint.textAlign = Paint.Align.LEFT
        val first = WeekTotals.firstDay(today, weeks)
        for (week in 0 until weeks) {
            val monday = first.plusWeeks(week.toLong())
            if (monday.dayOfMonth > DAYS) continue
            val name = monday.month.getDisplayName(DateNameStyle.SHORT_STANDALONE, locale)
            // The last week's month name ends at the edge rather than past it.
            canvas.drawText(name, minOf(left + week * step + gap, right - paint.measureText(name)), top + gap - theme.dp(MONTH_GAP), paint)
        }
    }

    private companion object {
        const val DAYS = 7
        const val SIZE = 10f
        const val GAP = 6f
        const val MONTH_GAP = 5f
        const val BASELINE = 0.8f
        const val OPAQUE = 255
    }
}
