package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.TextView
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * One choice of a few laid out side by side, picked with a single tap: the chosen one is filled
 * with the accent gradient, the others sit on the card color.
 */
class Chip(context: Context, private val theme: Theme, clock: FrameClock) : TextView(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

    init {
        gravity = Gravity.CENTER
        minHeight = theme.dp(HEIGHT)
        val side = theme.dp(Metrics.SPACE_L)
        setPadding(side, 0, side, 0)
        isClickable = true
        isFocusable = true
        theme.style(this, TextStyle.BODY_STRONG)
        paint()
    }

    override fun setSelected(selected: Boolean) {
        if (selected == isSelected) return
        super.setSelected(selected)
        paint()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isEnabled) press.onTouchEvent(event)
        return super.onTouchEvent(event)
    }

    /** The platform clicks through here from its own touch handling, called above. */
    override fun performClick(): Boolean = super.performClick()

    override fun getAccessibilityClassName(): CharSequence = android.widget.Button::class.java.name

    private fun paint() {
        background = if (isSelected) theme.gradient(Metrics.CORNER) else theme.rounded(theme.palette.surface, Metrics.CORNER)
    }

    private companion object {
        const val HEIGHT = 40
    }
}
