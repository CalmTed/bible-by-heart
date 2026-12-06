package com.calmted.biblebyheart.training

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * How far a session has come, one dot per test in the middle of the row: the done ones filled
 * with the gradient, the current one a wide outlined pill, the rest empty. It marks no wrong
 * answers and shows no numbers.
 */
class TrainingProgress(context: Context, private val theme: Theme) : View(context) {
    private val doneDot = theme.gradient(DOT / 2f)
    private val currentDot = theme.gradientOutline(CURRENT_HEIGHT / 2f)
    private val emptyDot = theme.rounded(theme.palette.emptyMark, DOT / 2f)

    private var done = 0
    private var total = 0

    /** Shows [done] tests of [total] done, the next one current. */
    fun show(done: Int, total: Int) {
        if (done == this.done && total == this.total) return
        this.done = done
        this.total = total
        contentDescription = resources.getString(R.string.training_progress, minOf(done + 1, total), total)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (total == 0) return
        val dot = theme.dp(DOT)
        val gap = theme.dp(GAP)
        val current = if (done < total) 1 else 0
        val width = (total - current) * dot + current * theme.dp(CURRENT_WIDTH) + (total - 1) * gap
        var left = (this.width - width) / 2
        val middle = height / 2
        for (i in 0 until total) {
            val isCurrent = i == done
            val w = if (isCurrent) theme.dp(CURRENT_WIDTH) else dot
            val h = if (isCurrent) theme.dp(CURRENT_HEIGHT) else dot
            val drawable: Drawable = when {
                i < done -> doneDot
                isCurrent -> currentDot
                else -> emptyDot
            }
            drawable.setBounds(left, middle - h / 2, left + w, middle - h / 2 + h)
            drawable.draw(canvas)
            left += w + gap
        }
    }

    private companion object {
        /** A dot's side, in dp. */
        const val DOT = 8

        /** The current test's pill, in dp. */
        const val CURRENT_WIDTH = 22
        const val CURRENT_HEIGHT = 10

        /** Between two dots, in dp. */
        const val GAP = 6
    }
}
