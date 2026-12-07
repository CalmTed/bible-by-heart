package com.calmted.biblebyheart.training

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.Theme
import kotlin.math.abs
import kotlin.math.pow

/**
 * How far a session has come, in the middle of the row. Up to [MOST_DOTS] tests it is one dot per
 * test: the done ones filled with the gradient, the current one a wide outlined pill, the rest
 * empty. While a done test is looked back at, it alone is wide, a filled pill, and the current
 * one shrinks to an outlined dot. A tap on a dot runs [onDot] with its
 * index. Past [MOST_DOTS] tests it is a thin bar that fills a little faster at the start and
 * slower later. It marks no wrong answers and shows no numbers.
 */
class TrainingProgress(
    context: Context,
    private val theme: Theme,
    clock: FrameClock,
    private val onDot: (Int) -> Unit,
) : View(context) {
    private val doneDot = theme.gradient(DOT / 2f)
    private val lookedDot = theme.gradient(CURRENT_HEIGHT / 2f)
    private val currentDot = theme.gradientOutline(CURRENT_HEIGHT / 2f)
    private val waitingDot = theme.gradientOutline(DOT / 2f)
    private val emptyDot = theme.rounded(theme.palette.emptyMark, DOT / 2f)
    private val barTrack = theme.rounded(theme.palette.emptyMark, BAR / 2f)
    private val barFill = theme.gradient(BAR / 2f)

    private var done = 0
    private var total = 0
    private var looking: Int? = null

    /** How much of the bar is filled, from 0 to 1. */
    private val fill = AnimatedValue(clock, 0f, threshold = 0.001f) { invalidate() }

    /** Where the dots stand along the row for the last drawing, to find the one tapped. */
    private var dotLefts = IntArray(0)
    private var dotWidths = IntArray(0)

    /** Shows [done] tests of [total] done, the next one current, and the done test [looking] back at, if any. */
    fun show(done: Int, total: Int, looking: Int? = null) {
        if (done == this.done && total == this.total && looking == this.looking) return
        val first = this.total == 0
        this.done = done
        this.total = total
        this.looking = looking
        contentDescription = resources.getString(R.string.training_progress, minOf((looking ?: done) + 1, total), total)
        val target = barFill(done, total)
        if (first || !isAttachedToWindow) fill.snapTo(target) else fill.animateTo(target, Motion.MOVE)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (total == 0) return
        if (total > MOST_DOTS) drawBar(canvas) else drawDots(canvas)
    }

    private fun drawBar(canvas: Canvas) {
        val h = theme.dp(BAR)
        val top = (height - h) / 2
        barTrack.setBounds(0, top, width, top + h)
        barTrack.draw(canvas)
        val filled = (fill.value.coerceIn(0f, 1f) * width).toInt()
        if (filled <= 0) return
        // Never narrower than its own height, so the rounded ends keep their shape.
        barFill.setBounds(0, top, maxOf(filled, h), top + h)
        barFill.draw(canvas)
    }

    private fun drawDots(canvas: Canvas) {
        val dot = theme.dp(DOT)
        val wide = theme.dp(CURRENT_WIDTH)
        val gap = theme.dp(GAP)
        val widths = IntArray(total) { if (it == wideDot(done, looking)) wide else dot }
        var left = (width - (widths.sum() + (total - 1) * gap)) / 2
        val lefts = IntArray(total)
        val middle = height / 2
        for (i in 0 until total) {
            lefts[i] = left
            val w = widths[i]
            val h = if (w == wide) theme.dp(CURRENT_HEIGHT) else dot
            val drawable: Drawable = when {
                i == looking -> lookedDot
                i < done -> doneDot
                i == done -> if (looking == null) currentDot else waitingDot
                else -> emptyDot
            }
            drawable.setBounds(left, middle - h / 2, left + w, middle - h / 2 + h)
            drawable.draw(canvas)
            left += w + gap
        }
        dotLefts = lefts
        dotWidths = widths
    }

    /** The dot the last lift landed on, handed to [performClick]. */
    private var tapped: Int? = null

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (total == 0 || total > MOST_DOTS) return false
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            tapped = dotAt(event.x, dotLefts, dotWidths, theme.dp(REACH).toFloat())
            performClick()
        }
        return true
    }

    /** Runs [onDot] for the dot tapped; a click without a tap, as from a screen reader, comes back to the test being asked. */
    override fun performClick(): Boolean {
        super.performClick()
        val dot = tapped ?: done.takeIf { looking != null }
        tapped = null
        dot?.let(onDot)
        return true
    }

    companion object {
        /** The most tests shown as dots; past it the row is a bar. */
        const val MOST_DOTS = 13

        /** A dot's side, in dp. */
        private const val DOT = 8

        /** The current test's pill, and the one looked back at, in dp. */
        private const val CURRENT_WIDTH = 22
        private const val CURRENT_HEIGHT = 10

        /** Between two dots, in dp. */
        private const val GAP = 6

        /** The bar's thickness, in dp. */
        private const val BAR = 4

        /** How far from a dot's middle a tap still lands on it, in dp. */
        private const val REACH = 16

        /** How steeply the bar slows toward its end: above 1 it fills faster at the start. */
        private const val BAR_CURVE = 1.6

        /** How much of the bar is filled with [done] of [total] tests done: faster at the start, slower later. */
        fun barFill(done: Int, total: Int): Float {
            if (total <= 0) return 0f
            val share = done.coerceIn(0, total).toDouble() / total
            return (1.0 - (1.0 - share).pow(BAR_CURVE)).toFloat()
        }

        /** The one wide dot: the done test [looking] back at, else the current one, the [done] count. */
        fun wideDot(done: Int, looking: Int?): Int = looking ?: done

        /** The dot nearest to [x] among those starting at [lefts] with [widths], if its middle is within [reach]. */
        fun dotAt(x: Float, lefts: IntArray, widths: IntArray, reach: Float): Int? {
            val nearest = lefts.indices.minByOrNull { abs(lefts[it] + widths[it] / 2f - x) } ?: return null
            return nearest.takeIf { abs(lefts[it] + widths[it] / 2f - x) <= reach }
        }
    }
}
