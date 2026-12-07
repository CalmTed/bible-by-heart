package com.calmted.biblebyheart.training

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.style.ReplacementSpan
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/** A word drawn in an amber ring, with room for the ring at its sides. */
class RingSpan(private val theme: Theme) : ReplacementSpan() {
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

    companion object {
        /** Room between a ringed word and its ring at either side, in dp. */
        private const val RING_SIDE = 5f
    }
}
