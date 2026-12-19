package com.calmted.biblebyheart.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.stats.DayTotal
import com.calmted.biblebyheart.ui.kit.Entrance
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.format.TextStyle as DayNameStyle
import java.util.Locale

/**
 * This week's bars, Monday to Sunday: each day a rounded bar as tall as its share of the week's
 * biggest day, its number at the top inside it and the day's short name under it, today's in
 * bold. A day with nothing is a low empty bar. The bars stand on the bottom of the view and grow
 * at most [BAR_MAX] dp high, so on a tall screen the room left is above them.
 *
 * A long press on a trained day's column runs [openDay] with that day, with the long-press tick
 * when haptics are on (see [show]); a day with nothing trained does not answer.
 *
 * Each time home opens the bars grow in: they rise from an empty day's height one after another (see [growIn]).
 */
class WeekBars(
    context: Context,
    private val theme: Theme,
    clock: FrameClock,
    private val openDay: (DayTotal) -> Unit,
) : View(context) {
    private var week: HomeWeek? = null

    /** How far the bars have grown in, from an empty day's height (0) to their own (1). */
    private val growth = AnimatedValue(clock, 1f, threshold = 0.001f) { invalidate() }

    /** Where the last touch went down, across the view; the long press opens that column's day. */
    private var downX = Float.NaN

    init {
        setOnLongClickListener { openPressed() }
    }

    private val locale: Locale = resources.configuration.locales[0]

    private val numberPaint = textPaint(TextStyle.CAPTION)
    private val todayNumberPaint = textPaint(TextStyle.CAPTION, bold = true)
    private val namePaint = textPaint(TextStyle.CAPTION, theme.palette.textSecond)
    private val todayNamePaint = textPaint(TextStyle.CAPTION, bold = true)

    /** The bars as laid out for the view's size, rebuilt only when the week or the size changes. */
    private var bars: List<Bar> = emptyList()

    private class Bar(
        val shape: GradientDrawable,
        val number: String,
        val name: String,
        val today: Boolean,
        val empty: Boolean,
        val left: Int,
        val right: Int,
        val bottom: Int,
        val height: Float,
        val lowest: Float,
    )

    /** Shows [week]; a long press ticks only when [haptics]. */
    fun show(week: HomeWeek, haptics: Boolean) {
        isHapticFeedbackEnabled = haptics
        if (week == this.week) return
        val first = this.week == null
        this.week = week
        if (first && growth.value < 1f) growth.animateTo(1f, Motion.GENTLE)
        contentDescription = week.days.joinToString(", ") { day ->
            resources.getString(
                R.string.home_week_day, day.date.dayOfWeek.getDisplayName(DayNameStyle.FULL_STANDALONE, locale), day.total,
            )
        }
        layoutBars()
        invalidate()
    }

    /** Lets the bars grow from an empty day's height one after another (see [Entrance.grown]), once there is a week to show. */
    fun growIn() {
        growth.snapTo(0f)
        if (week != null) growth.animateTo(1f, Motion.GENTLE)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) downX = event.x
        return super.onTouchEvent(event)
    }

    /** Opens the trained day under the last touch; false, and no tick, when there is none. */
    private fun openPressed(): Boolean {
        val days = week?.days ?: return false
        val i = column(downX, paddingLeft.toFloat(), (width - paddingLeft - paddingRight).toFloat(), days.size) ?: return false
        val day = days[i].takeIf { it.trained } ?: return false
        openDay(day)
        return true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutBars()
    }

    private fun layoutBars() {
        val week = week
        if (week == null || width == 0 || height == 0) {
            bars = emptyList()
            return
        }
        val column = (width - paddingLeft - paddingRight) / week.days.size.toFloat()
        val barWidth = minOf(column - theme.dp(Metrics.SPACE_S.toFloat()), theme.dp(BAR_WIDTH))
        val bottom = height - paddingBottom - nameRoom()
        val tallest = minOf(bottom - paddingTop, theme.dp(BAR_MAX))
        if (tallest <= 0f) {
            bars = emptyList()
            return
        }
        val lowest = minOf(tallest, lowestBar())
        val most = week.days.maxOf { it.total }
        val radius = minOf(barWidth / 2, theme.dp(BAR_CORNER))
        bars = week.days.mapIndexed { i, day ->
            val share = if (most > 0) day.total.toFloat() / most else 0f
            val barHeight = lowest + (tallest - lowest) * share
            val left = paddingLeft + column * i + (column - barWidth) / 2
            val empty = day.total == 0
            val shape = if (empty) {
                theme.rounded(theme.palette.emptyMark, 0f)
            } else {
                theme.gradient()
            }
            shape.cornerRadius = radius
            Bar(
                shape, number(day.total),
                day.date.dayOfWeek.getDisplayName(DayNameStyle.SHORT_STANDALONE, locale).uppercase(locale),
                day.date == week.today, empty,
                left.toInt(), (left + barWidth).toInt(), bottom.toInt(), barHeight, lowest,
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val nameBaseline = height - paddingBottom - namePaint.fontMetrics.descent
        val pad = theme.dp(NUMBER_PAD)
        bars.forEachIndexed { i, bar ->
            val shown = bar.lowest + (bar.height - bar.lowest) * Entrance.grown(growth.value, i, bars.size)
            bar.shape.setBounds(bar.left, (bar.bottom - shown).toInt(), bar.right, bar.bottom)
            bar.shape.draw(canvas)
            val box = bar.shape.bounds
            val numbers = if (bar.today) todayNumberPaint else numberPaint
            numbers.color = if (bar.empty) theme.palette.textSecond else theme.palette.text
            canvas.drawText(bar.number, box.exactCenterX(), box.top + pad - numbers.fontMetrics.ascent, numbers)
            canvas.drawText(bar.name, box.exactCenterX(), nameBaseline, if (bar.today) todayNamePaint else namePaint)
        }
    }

    private fun textPaint(style: TextStyle, color: Int = theme.palette.text, bold: Boolean = false) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = theme.typeface(if (bold) TextStyle.Font.SANS_BOLD else style.font)
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, theme.textSp(style), resources.displayMetrics)
            textAlign = Paint.Align.CENTER
            this.color = color
        }

    /** Under the bars: a day's name and the room above it. */
    private fun nameRoom(): Float = namePaint.textHeight() + theme.dp(Metrics.SPACE_XS.toFloat())

    /** An empty day's bar: its number and the room around it. */
    private fun lowestBar(): Float = numberPaint.textHeight() + 2 * theme.dp(NUMBER_PAD)

    /** The least height, in pixels, that shows every name and number with bars that still differ by [BAR_SPREAD] dp. */
    val leastHeight: Int
        get() = (paddingTop + paddingBottom + nameRoom() + lowestBar() + theme.dp(BAR_SPREAD)).toInt()

    private fun Paint.textHeight(): Float = fontMetrics.let { it.descent - it.ascent }

    companion object {
        /** The tallest a bar gets, in dp. */
        private const val BAR_MAX = 136f

        /** The widest a bar gets, in dp; on a narrow screen it is narrower. */
        private const val BAR_WIDTH = 32f

        private const val BAR_CORNER = 10f

        /** The least a full bar stands above an empty one, in dp, so a small screen still shows which days were bigger. */
        private const val BAR_SPREAD = 40f

        /** Room around the number inside its bar, in dp. */
        private const val NUMBER_PAD = 4f

        /**
         * The column of [count] equal ones across [width] from [left] that [x] falls in; null
         * outside them or when nothing is laid out.
         */
        fun column(x: Float, left: Float, width: Float, count: Int): Int? {
            if (count <= 0 || width <= 0f || x.isNaN() || x < left || x >= left + width) return null
            return ((x - left) / (width / count)).toInt().coerceAtMost(count - 1)
        }

        /** A day's number as its bar shows it: thousands rounded to a "k", so it fits the bar. */
        fun number(total: Int): String = if (total < 1000) total.toString() else "${Math.round(total / 1000f)}k"
    }
}
