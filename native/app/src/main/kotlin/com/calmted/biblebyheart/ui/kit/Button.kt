package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.TextView
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Palette
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A button with a label. [Kind.PRIMARY] is the likely next action, filled with the accent
 * gradient; [Kind.SECONDARY] has the gradient outline; [Kind.DANGER] is filled red, for actions
 * that remove something. A disabled button of any kind is a flat, quiet plate.
 */
class Button(
    context: Context,
    private val theme: Theme,
    clock: FrameClock,
    private val kind: Kind = Kind.PRIMARY,
) : TextView(context) {

    enum class Kind { PRIMARY, SECONDARY, DANGER }

    /** The colors a button is drawn in: a fill from top to bottom, or an outline, and its label. */
    data class Colors(val top: Int, val bottom: Int, val outlined: Boolean, val text: Int) {
        companion object {
            fun of(kind: Kind, enabled: Boolean, palette: Palette): Colors = when {
                !enabled -> Colors(palette.emptyMark, palette.emptyMark, false, palette.textSecond)
                kind == Kind.PRIMARY ->
                    Colors(palette.gradientTop, palette.gradientBottom, false, palette.text)
                kind == Kind.SECONDARY ->
                    Colors(palette.gradientTop, palette.gradientBottom, true, palette.text)
                else -> Colors(palette.dangerTop, palette.dangerBottom, false, palette.text)
            }
        }
    }

    private val press = PressScale(
        this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat(),
    )

    init {
        gravity = Gravity.CENTER
        minHeight = theme.dp(Metrics.BUTTON_HEIGHT)
        val side = theme.dp(Metrics.SPACE_XXL)
        setPadding(side, 0, side, 0)
        isClickable = true
        isFocusable = true
        paint()
    }

    override fun setEnabled(enabled: Boolean) {
        if (enabled == isEnabled) return
        super.setEnabled(enabled)
        if (!enabled) press.release()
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
        val colors = Colors.of(kind, isEnabled, theme.palette)
        theme.style(this, TextStyle.BUTTON, colors.text)
        background = if (colors.outlined) theme.gradientOutline(Metrics.CORNER)
        else theme.gradient(Metrics.CORNER, colors.top, colors.bottom)
    }
}
