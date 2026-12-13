package com.calmted.biblebyheart.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import com.calmted.biblebyheart.ui.theme.Theme

/** The five levels of a passage as dots: the first [level] of them filled, the rest empty. */
class LevelDots(context: Context, private val theme: Theme, private val level: Int) : View(context) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val p = theme.palette
        val radius = width / 10f
        for (i in 0 until DOTS) {
            val cx = width / 2f + (i - DOTS / 2) * radius * SPACING
            fill.color = if (i < level) p.gradientBottom else p.emptyMark
            canvas.drawCircle(cx, height / 2f, radius * DOT, fill)
        }
    }

    private companion object {
        const val DOTS = 5
        const val SPACING = 2.1f
        const val DOT = 0.85f
    }
}
