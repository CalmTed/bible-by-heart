package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The see-through backdrop behind a button fixed at the bottom of a screen whose content scrolls
 * under it: the screen's background, clear at its top and fading in gradually over [FADE] above
 * the button, then [SHADE] see-through down to the screen's edge, so the content passing under the
 * button reads as going under it. It takes no touches. It is put into the screen's frame under the
 * button with [frameParams], and [fit] keeps it as tall as the button and the room below it.
 */
class BottomBackdrop(context: Context, private val theme: Theme) : View(context) {
    private val paint = Paint()
    private var shaderHeight = -1

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Layout params for the screen's frame: the whole width, at the bottom, as tall as [fit] makes it. */
    fun frameParams(): FrameLayout.LayoutParams =
        FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, height(0), Gravity.BOTTOM)

    /** Covers a button of the standard height that sits [buttonBottom] px above the screen's bottom edge. */
    fun fit(buttonBottom: Int) {
        val params = layoutParams ?: return
        val wanted = height(buttonBottom)
        if (params.height == wanted) return
        params.height = wanted
        layoutParams = params
    }

    private fun height(buttonBottom: Int): Int = buttonBottom + theme.dp(Metrics.BUTTON_HEIGHT) + theme.dp(FADE)

    override fun onDraw(canvas: Canvas) {
        if (height != shaderHeight) {
            shaderHeight = height
            val background = theme.palette.background
            val shaded = Color.argb((SHADE * 255).toInt(), Color.red(background), Color.green(background), Color.blue(background))
            val clear = Color.argb(0, Color.red(background), Color.green(background), Color.blue(background))
            val fadeEnd = (theme.dp(FADE).toFloat() / height.coerceAtLeast(1)).coerceIn(0f, 1f)
            paint.shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(), intArrayOf(clear, shaded, shaded), floatArrayOf(0f, fadeEnd, 1f), Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }

    companion object {
        /** How far above the button the backdrop fades in, in dp. */
        const val FADE = Metrics.SPACE_XXXL

        /** How much of the content the backdrop hides under and around the button. */
        const val SHADE = 0.85f
    }
}
