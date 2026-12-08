package com.calmted.biblebyheart.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.ceil

/**
 * The days of one month, seven to a row from Monday, each a pill with its number. A trained day is
 * filled with the accent gradient, as strong as its [TrainedTime.shade], its number in the text
 * color; a day not trained stays empty, its number quiet. A tap on a trained day runs [open]; a
 * sideways swipe runs [swipe], forward when the finger moves left.
 */
class MonthDays(
    context: Context,
    private val theme: Theme,
    private val open: (LocalDate) -> Unit,
    private val swipe: (forward: Boolean) -> Unit,
) : View(context) {
    private var month: YearMonth? = null
    private var time: TrainedTime? = null

    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = theme.typeface(TextStyle.BODY.font)
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, theme.textSp(TextStyle.BODY), resources.displayMetrics)
        textAlign = Paint.Align.CENTER
    }

    /** One pill per day of the month, laid out for the view's width; rebuilt when the month, the times or the size change. */
    private var days: List<Day> = emptyList()

    /** The trained day a tap ended on, opened by [performClick]. */
    private var tapped: LocalDate? = null

    private class Day(val date: LocalDate, val shape: GradientDrawable?, val trained: Boolean)

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            val day = days.firstOrNull { it.trained && it.shape?.bounds?.contains(e.x.toInt(), e.y.toInt()) == true }
                ?: return false
            tapped = day.date
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            val start = e1 ?: return false
            val dx = e2.x - start.x
            if (abs(velocityX) <= abs(velocityY) || abs(dx) < theme.dp(SWIPE_LEAST)) return false
            swipe(dx < 0)
            return true
        }
    })

    /** Shows the days of [month], named [name] for screen readers, shaded by [time]. */
    fun show(month: YearMonth, name: String, time: TrainedTime) {
        if (month == this.month && time === this.time) return
        val rowsChanged = rows(month) != this.month?.let(::rows)
        this.month = month
        this.time = time
        val trained = month.trainedDays(time)
        contentDescription = if (trained.isEmpty()) {
            resources.getString(R.string.calendar_nothing_trained, name)
        } else {
            resources.getString(R.string.calendar_trained_on, name, trained.joinToString(", ") { it.dayOfMonth.toString() })
        }
        if (rowsChanged) requestLayout()
        layoutDays()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val rows = month?.let(::rows) ?: MOST_ROWS
        val height = paddingTop + paddingBottom + rows * theme.dp(DAY_HEIGHT) + (rows - 1) * theme.dp(Metrics.SPACE_XS)
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutDays()
    }

    private fun layoutDays() {
        val month = month
        val time = time
        if (month == null || time == null || width == 0) {
            days = emptyList()
            return
        }
        val gap = theme.dp(Metrics.SPACE_XS)
        val column = (width - paddingLeft - paddingRight) / WEEK.toFloat()
        val dayHeight = theme.dp(DAY_HEIGHT)
        val offset = offset(month)
        days = (1..month.lengthOfMonth()).map { number ->
            val date = month.atDay(number)
            val cell = offset + number - 1
            val left = paddingLeft + column * (cell % WEEK) + gap / 2f
            val top = paddingTop + (cell / WEEK) * (dayHeight + gap)
            val trained = time.trained(date)
            val shape = if (trained) {
                theme.gradient(Metrics.CORNER_PILL).apply {
                    alpha = (time.shade(date) * OPAQUE).toInt()
                    setBounds(left.toInt(), top, (left + column - gap).toInt(), top + dayHeight)
                }
            } else {
                null
            }
            Day(date, shape, trained)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val month = month ?: return
        val gap = theme.dp(Metrics.SPACE_XS)
        val column = (width - paddingLeft - paddingRight) / WEEK.toFloat()
        val dayHeight = theme.dp(DAY_HEIGHT)
        val offset = offset(month)
        val metrics = numberPaint.fontMetrics
        days.forEach { day ->
            day.shape?.draw(canvas)
            val cell = offset + day.date.dayOfMonth - 1
            val centerX = paddingLeft + column * (cell % WEEK + 0.5f)
            val centerY = paddingTop + (cell / WEEK) * (dayHeight + gap) + dayHeight / 2f
            numberPaint.color = if (day.trained) theme.palette.text else theme.palette.textSecond
            canvas.drawText(day.date.dayOfMonth.toString(), centerX, centerY - (metrics.ascent + metrics.descent) / 2, numberPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        tapped = null
        val handled = gestures.onTouchEvent(event)
        if (tapped != null) performClick()
        return handled || super.onTouchEvent(event)
    }

    /** Opens the trained day just tapped; a click without a tap on one, such as from a screen reader, opens nothing. */
    override fun performClick(): Boolean {
        super.performClick()
        val day = tapped ?: return false
        tapped = null
        playSoundEffect(SoundEffectConstants.CLICK)
        open(day)
        return true
    }

    private companion object {
        const val WEEK = 7
        const val MOST_ROWS = 6
        const val OPAQUE = 255

        /** A day's pill height, in dp. */
        const val DAY_HEIGHT = 48

        /** The least sideways distance that counts as a swipe, in dp. */
        const val SWIPE_LEAST = 48

        /** How many days of the first row come before the month's first day, Monday first. */
        fun offset(month: YearMonth): Int = month.atDay(1).dayOfWeek.value - 1

        fun rows(month: YearMonth): Int = ceil((offset(month) + month.lengthOfMonth()) / WEEK.toDouble()).toInt()

        fun YearMonth.trainedDays(time: TrainedTime): List<LocalDate> =
            (1..lengthOfMonth()).map(::atDay).filter(time::trained)
    }
}
