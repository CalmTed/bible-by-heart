package com.calmted.biblebyheart.training

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ReplacementSpan
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The text of a level 3 test as its card shows it: the words put back read as the rest, a gap
 * still empty is a line as wide as its word, the next one to fill a thick amber line. A missing
 * word is never in the text while its gap is empty, only its width, so it cannot be read out or
 * copied before it is put back.
 */
object GapText {
    /** The [text] to show, and where in it the next gap to fill stands, if one is left. */
    data class Shown(val text: CharSequence, val next: Int?)

    /**
     * [gaps] with the first [filled] of their order put back. The gap at [ringed] shows its word in
     * an amber ring, as the right answer to a wrong pick; the one at [landing] is held empty, with
     * no line, while its word is on its way in.
     */
    fun of(gaps: Gaps, filled: Int, theme: Theme, ringed: Int? = null, landing: Int? = null): Shown {
        val text = SpannableStringBuilder()
        var next: Int? = null
        gaps.words.forEachIndexed { index, word ->
            if (index > 0) text.append(' ')
            val gap = gaps.order.indexOf(index)
            val start = text.length
            when {
                gap == -1 || (gap < filled && gap != landing) -> text.append(word)
                gap == ringed -> text.append(word).span(RingSpan(theme), start)
                else -> {
                    if (gap == filled) next = start
                    val look = when (gap) {
                        landing -> GapSpan.Look.HELD
                        filled -> GapSpan.Look.NEXT
                        else -> GapSpan.Look.EMPTY
                    }
                    text.append(PLACEHOLDER).span(GapSpan(word, look, theme), start)
                }
            }
        }
        return Shown(text, next)
    }

    private fun SpannableStringBuilder.span(span: Any, start: Int) = apply {
        setSpan(span, start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    /** Stands in a gap's place: one character, drawn by its span. */
    private const val PLACEHOLDER = "￼"

    /** A gap as wide as its [word], which it never draws. */
    private class GapSpan(private val word: String, private val look: Look, private val theme: Theme) : ReplacementSpan() {
        enum class Look { EMPTY, NEXT, HELD }

        override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
            fm?.let(paint::getFontMetricsInt)
            return maxOf(paint.measureText(word).toInt(), theme.dp(MIN_WIDTH))
        }

        override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
            if (look == Look.HELD) return
            val next = look == Look.NEXT
            val thickness = theme.dp(if (next) NEXT_LINE else LINE)
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (next) theme.palette.accent else theme.palette.textSecond
                strokeWidth = thickness
                strokeCap = Paint.Cap.ROUND
            }
            val width = getSize(paint, text, start, end, null)
            val lineY = y + paint.descent() * BASELINE_SHARE
            canvas.drawLine(x + thickness / 2, lineY, x + width - thickness / 2, lineY, line)
        }
    }

    /** A word drawn in an amber ring, with room for the ring at its sides. */
    private class RingSpan(private val theme: Theme) : ReplacementSpan() {
        override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
            fm?.let(paint::getFontMetricsInt)
            return (paint.measureText(text, start, end) + 2 * theme.dp(RING_SIDE)).toInt()
        }

        override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
            if (text == null) return
            val side = theme.dp(RING_SIDE)
            val stroke = theme.dp(Metrics.OUTLINE.toFloat())
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                color = theme.palette.accent
            }
            val width = paint.measureText(text, start, end) + 2 * side
            // The ring stays inside the letters' own height, so the last line of the text never clips it.
            val bounds = RectF(x + stroke / 2, y + paint.ascent() + stroke / 2, x + width - stroke / 2, y + paint.descent() - stroke / 2)
            val corner = bounds.height() / 2
            canvas.drawRoundRect(bounds, corner, corner, ring)
            canvas.drawText(text, start, end, x + side, y.toFloat(), paint)
        }
    }

    /** The thinnest a gap gets, in dp, so a short word's gap is still there to see. */
    private const val MIN_WIDTH = 14

    /** A gap's line, and the next gap's thicker one, in dp. */
    private const val LINE = 1.5f
    private const val NEXT_LINE = 3f

    /** How far between the baseline and the lowest letters a gap's line stands. */
    private const val BASELINE_SHARE = 0.6f

    /** Room between a ringed word and its ring at either side, in dp. */
    private const val RING_SIDE = 5f
}
