package com.calmted.biblebyheart.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import com.calmted.biblebyheart.ui.theme.Theme

/** A thin track filled from the left to [fraction] of its width, in the top level's gradient. */
class GoalBar(context: Context, private val theme: Theme, fraction: Float) : View(context) {
    /** How far the bar is filled, 0 to 1. */
    var fraction: Float = fraction.coerceIn(0f, 1f)
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val p = theme.palette
        val radius = height / 2f
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        paint.shader = null
        paint.color = p.background
        canvas.drawRoundRect(rect, radius, radius, paint)
        if (fraction <= 0f) return
        rect.set(0f, 0f, maxOf(height.toFloat(), width * fraction), height.toFloat())
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), 0f, p.gradientTop, p.gradientBottom, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(rect, radius, radius, paint)
    }
}
