package com.calmted.biblebyheart.training

import android.content.Context
import android.graphics.Paint
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import com.calmted.biblebyheart.ui.art.CheckIcon
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * One answer to choose in a test, [text] set in [style] and placed by [textGravity]: outlined to tap; filled with the
 * gradient and a check once picked right. After a wrong pick there is no red: the right one keeps
 * its outline with a check, the picked one is quiet and crossed out, the others are quiet.
 */
class AnswerOption(
    context: Context,
    private val theme: Theme,
    clock: FrameClock,
    text: String,
    style: TextStyle,
    textGravity: Int = Gravity.CENTER,
) : FrameLayout(context) {
    enum class Mark { PLAIN, PICKED_RIGHT, SHOWN_RIGHT, PICKED_WRONG, QUIET }

    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())
    private val label = Label(context, theme, style).apply {
        this.text = text
        gravity = textGravity
    }
    private val check = ArtworkView(context, CheckIcon.of(theme.palette.text), theme.dp(CHECK))

    /** The check on the filled answer. */
    private val filledCheck = ArtworkView(context, CheckIcon.of(theme.palette.onAccent), theme.dp(CHECK))

    var text: CharSequence
        get() = label.text
        set(value) {
            label.text = value
        }

    var mark: Mark = Mark.PLAIN
        private set

    init {
        minimumHeight = theme.dp(Metrics.BUTTON_HEIGHT)
        // Centered text keeps the same room on both sides; text from the start needs room only for the check.
        val side = theme.dp(Metrics.SPACE_XXXL)
        val start = if ((textGravity and Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK) == Gravity.START) theme.dp(Metrics.SPACE_L) else side
        label.setPadding(start, theme.dp(Metrics.SPACE_M), side, theme.dp(Metrics.SPACE_M))
        addView(label, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        for (view in listOf(check, filledCheck)) {
            addView(view, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL or Gravity.END).apply {
                marginEnd = theme.dp(Metrics.SPACE_L)
            })
        }
        isClickable = true
        isFocusable = true
        show(Mark.PLAIN)
    }

    fun show(mark: Mark) {
        this.mark = mark
        val palette = theme.palette
        background = when (mark) {
            Mark.PLAIN, Mark.SHOWN_RIGHT -> theme.gradientOutline(Metrics.CORNER)
            Mark.PICKED_RIGHT -> theme.gradient(Metrics.CORNER)
            Mark.PICKED_WRONG, Mark.QUIET -> theme.rounded(palette.surface, Metrics.CORNER)
        }
        val quiet = mark == Mark.PICKED_WRONG || mark == Mark.QUIET
        label.setTextColor(
            when {
                quiet -> palette.textSecond
                mark == Mark.PICKED_RIGHT -> palette.onAccent
                else -> palette.text
            },
        )
        label.paintFlags = if (mark == Mark.PICKED_WRONG) label.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        else label.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        check.visibility = if (mark == Mark.SHOWN_RIGHT) View.VISIBLE else View.GONE
        filledCheck.visibility = if (mark == Mark.PICKED_RIGHT) View.VISIBLE else View.GONE
        isSelected = mark == Mark.PICKED_RIGHT || mark == Mark.SHOWN_RIGHT
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isEnabled) press.onTouchEvent(event)
        return super.onTouchEvent(event)
    }

    /** The platform clicks through here from its own touch handling, called above. */
    override fun performClick(): Boolean = super.performClick()

    override fun getAccessibilityClassName(): CharSequence = android.widget.Button::class.java.name

    private companion object {
        /** The check's height, in dp. */
        const val CHECK = 20
    }
}
