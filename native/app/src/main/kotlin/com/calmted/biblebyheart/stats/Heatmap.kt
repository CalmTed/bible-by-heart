package com.calmted.biblebyheart.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import com.calmted.biblebyheart.ui.theme.blend
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle as DateNameStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * The recent days trained as a grid: a column per week, today's week at the right edge, Monday on
 * top; a day trained in amber, deeper for more verses, a day not trained in the empty-mark gray.
 * As many weeks as fit the width are shown. The short names of Monday, Wednesday and Friday stand
 * at the left, a month's short name above the week it starts in.
 *
 * Nothing is drawn until [play] or [settle].
 */
class Heatmap(context: Context, private val theme: Theme, private val clock: FrameClock) : View(context) {
    private val p = theme.palette
    private val locale: Locale = resources.configuration.locales[0]
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = theme.typeface(TextStyle.Font.SANS)
        textSize = theme.dp(LABEL_SIZE)
        color = p.textSecond
    }
    private val cellRect = RectF()

    private var byDate: Map<LocalDate, Int> = emptyMap()

    /** The most verses of any day shown, for the view's width; -1 until measured. */
    private var most = -1
    private var today: LocalDate = LocalDate.MIN

    /** Time since [play] began, as a share of [Motion.POP_IN_MS]; every cell is shown in full at 1. */
    private var played = 1f
    private var playing: FrameClock.Listener? = null

    init {
        contentDescription = resources.getString(R.string.stats_heatmap)
    }

    /** Shows [days], the oldest first and today last. */
    fun show(days: List<DayTotal>) {
        byDate = days.associate { it.date to it.total }
        most = -1
        today = days.lastOrNull()?.date ?: LocalDate.MIN
        invalidate()
    }

    /**
     * Lets the cells pop in, each growing from small a little past its size and settling, in a
     * sweep from the oldest week to today. [onEnd] runs when the last cell has settled.
     */
    fun play(onEnd: () -> Unit) {
        clear()
        val start = clock.nowNanos()
        val listener = object : FrameClock.Listener {
            override fun onFrame(frameTimeNanos: Long) {
                played = ((frameTimeNanos - start) / NANOS_PER_MS / Motion.POP_IN_MS).coerceIn(0f, 1f)
                invalidate()
                if (played >= 1f) {
                    stop()
                    onEnd()
                }
            }
        }
        playing = listener
        clock.add(listener)
    }

    /** Shows no cell until [play] or [settle]. */
    fun clear() {
        stop()
        played = 0f
        invalidate()
    }

    /** Shows every cell at once, stopping a [play] under way. */
    fun settle() {
        stop()
        played = 1f
        invalidate()
    }

    private fun stop() {
        playing?.let(clock::remove)
        playing = null
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        most = -1
    }

    /** How many weeks fit the view, at most the weeks loaded. */
    private fun weeksShown(): Int {
        val step = (height - theme.dp(MONTHS_HEIGHT)) / DAYS
        if (step <= 0f) return 0
        return minOf(((width - theme.dp(LABEL_WIDTH)) / step).toInt(), StatsSummary.HEATMAP_WEEKS)
    }

    /** The most verses of any day in the [weeks] shown. */
    private fun mostShown(weeks: Int): Int {
        val first = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(weeks - 1L)
        var most = 0
        for ((date, verses) in byDate) if (!date.isBefore(first) && verses > most) most = verses
        return most
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        if (playing != null) settle()
    }

    override fun onDraw(canvas: Canvas) {
        if (played <= 0f || today == LocalDate.MIN) return
        val monthsHeight = theme.dp(MONTHS_HEIGHT)
        val step = (height - monthsHeight) / DAYS
        val cell = step * CELL_SHARE
        val weeks = weeksShown()
        if (weeks <= 0) return
        if (most < 0) most = mostShown(weeks)
        val left = width - weeks * step + (step - cell)
        val baseline = cell * LABEL_BASELINE

        labelPaint.textAlign = Paint.Align.RIGHT
        for (row in listOf(0, 2, 4)) {
            val name = DayOfWeek.of(row + 1).getDisplayName(DateNameStyle.SHORT_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }
            canvas.drawText(name, left - theme.dp(LABEL_GAP), monthsHeight + row * step + baseline, labelPaint)
        }

        val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        labelPaint.textAlign = Paint.Align.LEFT
        for (week in 0 until weeks) {
            val x = left + week * step
            val monday = thisMonday.minusWeeks((weeks - 1 - week).toLong())
            if (monday.dayOfMonth <= DAYS) {
                val name = monday.month.getDisplayName(DateNameStyle.SHORT_STANDALONE, locale)
                // The last week's month name ends at the edge rather than past it.
                canvas.drawText(name, minOf(x, width - labelPaint.measureText(name)), monthsHeight - theme.dp(MONTH_GAP), labelPaint)
            }
            for (row in 0 until DAYS.toInt()) {
                val date = monday.plusDays(row.toLong())
                if (date.isAfter(today)) break
                val pop = popOf(week, row, weeks)
                if (pop <= 0f) continue
                fill.color = colorOf(tone(byDate[date] ?: 0, most))
                // A back-out curve: the cell grows a little past its size, then settles.
                val k = pop - 1f
                val half = cell * (1f + k * k * ((Motion.POP_OVERSHOOT + 1f) * k + Motion.POP_OVERSHOOT)) / 2
                val cx = x + cell / 2
                val cy = monthsHeight + row * step + cell / 2
                fill.alpha = (OPAQUE * minOf(1f, pop * Motion.POP_FADE_IN)).toInt()
                cellRect.set(cx - half, cy - half, cx + half, cy + half)
                canvas.drawRoundRect(cellRect, half * CELL_ROUND, half * CELL_ROUND, fill)
            }
        }
    }

    /** How far the cell of [week] and [row] is in its pop: 0 hidden, 1 settled. */
    private fun popOf(week: Int, row: Int, weeks: Int): Float {
        val start = Motion.POP_IN_SPREAD * (week + row * Motion.POP_ROW_LAG) / (weeks + DAYS * Motion.POP_ROW_LAG)
        return ((played - start) / (1f - Motion.POP_IN_SPREAD)).coerceIn(0f, 1f)
    }

    private fun colorOf(tone: Int): Int = when (tone) {
        0 -> p.emptyMark
        1 -> blend(p.emptyMark, p.gradientTop, PALE)
        2 -> p.gradientTop
        3 -> p.gradientBottom
        else -> blend(p.gradientBottom, p.accent, DEEP)
    }

    companion object {
        /** How many tones a trained day can take, from the fewest verses to the most. */
        const val TONES = 4

        /**
         * The tone of a day with [verses], against the [most] of any day shown: 0 for a day not
         * trained, then 1 to [TONES] by the share of the most, so the person's own biggest days
         * are the deepest.
         */
        fun tone(verses: Int, most: Int): Int {
            if (verses <= 0 || most <= 0) return 0
            return (verses * TONES + most - 1) / most
        }

        private const val DAYS = 7f
        private const val CELL_SHARE = 0.8f
        private const val CELL_ROUND = 0.5f
        private const val LABEL_SIZE = 10f
        private const val LABEL_WIDTH = 26f
        private const val LABEL_GAP = 6f
        private const val LABEL_BASELINE = 0.8f
        private const val MONTHS_HEIGHT = 18f
        private const val MONTH_GAP = 5f

        private const val OPAQUE = 255
        private const val PALE = 0.55f
        private const val DEEP = 0.45f
        private const val NANOS_PER_MS = 1_000_000f
    }
}
