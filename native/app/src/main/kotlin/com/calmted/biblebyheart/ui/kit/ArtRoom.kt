package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The place of a screen's picture, above its content, as the eye's anchor: [WIDTH] by [HEIGHT]
 * dp, centered across the screen. Until the screen has its own picture it holds a placeholder,
 * a rounded surface of that size.
 */
class ArtRoom(context: Context, private val theme: Theme) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.palette.surface }
    private val shape = RectF()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSize(theme.dp(WIDTH), widthMeasureSpec),
            resolveSize(theme.dp(HEIGHT), heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        val left = (width - minOf(width, theme.dp(WIDTH))) / 2f
        shape.set(left, 0f, width - left, height.toFloat())
        val corner = theme.dp(Metrics.CORNER)
        canvas.drawRoundRect(shape, corner, corner, paint)
    }

    companion object {
        /** The picture's width and height, in dp: big enough to anchor the eye, small enough to leave the content in sight. */
        const val WIDTH = 195
        const val HEIGHT = 187
    }
}
