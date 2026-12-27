package com.calmted.biblebyheart.passages

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.TextView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The five levels as round steps in a row, from the start: the chosen one filled with the accent
 * gradient, the one ready to take ringed with it, the others on [plate], the card color unless the
 * steps stand on a card, and those not reached yet faded and not to be tapped. A tap on an earned step runs [onPick] with its level.
 * The steps shrink together on a screen too narrow for them.
 */
class LevelSteps(
    context: Context,
    private val theme: Theme,
    clock: FrameClock,
    private val plate: Int = theme.palette.surface,
    private val onPick: (PassageLevel) -> Unit,
) : ViewGroup(context) {
    private val steps = PassageLevel.entries.map { level ->
        Step(context, clock).apply {
            text = level.number.toString()
            theme.style(this, TextStyle.BODY_STRONG)
            setOnClickListener { onPick(level) }
        }.also(::addView)
    }

    /** Paints the steps: [chosen] filled, [ready] ringed, the levels past [reached] faded. */
    fun show(chosen: PassageLevel, reached: PassageLevel, ready: PassageLevel?) {
        steps.forEachIndexed { index, step ->
            val level = PassageLevel.entries[index]
            val earned = level <= reached
            step.isEnabled = earned
            step.isSelected = level == chosen
            step.background = when {
                level == chosen -> theme.gradient(Metrics.CORNER_PILL)
                level == ready -> theme.gradientOutline(Metrics.CORNER_PILL)
                else -> theme.rounded(plate, Metrics.CORNER_PILL)
            }
            step.setTextColor(
                when {
                    level == chosen -> theme.palette.onAccent
                    earned -> theme.palette.text
                    else -> theme.palette.textSecond
                },
            )
            step.alpha = if (earned) 1f else Metrics.DISABLED_ALPHA
            step.contentDescription = context.getString(
                when {
                    level == chosen -> R.string.passage_editor_level_chosen
                    earned -> R.string.passage_editor_level_step
                    else -> R.string.passage_editor_level_not_reached
                },
                level.number,
            )
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val gap = theme.dp(GAP)
        val count = steps.size
        val room = MeasureSpec.getSize(widthMeasureSpec)
        val side = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            theme.dp(SIDE)
        } else {
            minOf(theme.dp(SIDE), (room - gap * (count - 1)) / count)
        }
        val exactly = MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY)
        steps.forEach { it.measure(exactly, exactly) }
        setMeasuredDimension(resolveSize(side * count + gap * (count - 1), widthMeasureSpec), resolveSize(side, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val gap = theme.dp(GAP)
        var x = 0
        steps.forEach { step ->
            step.layout(x, 0, x + step.measuredWidth, step.measuredHeight)
            x += step.measuredWidth + gap
        }
    }

    /** One round step that sinks under the finger. */
    private class Step(context: Context, clock: FrameClock) : TextView(context) {
        private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

        init {
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (isEnabled) press.onTouchEvent(event)
            return super.onTouchEvent(event)
        }

        /** The platform clicks through here from its own touch handling, called above. */
        override fun performClick(): Boolean = super.performClick()

        override fun getAccessibilityClassName(): CharSequence = android.widget.Button::class.java.name
    }

    private companion object {
        /** A step's side, in dp: the platform's minimum touch target. */
        const val SIDE = 48

        /** Between two steps, in dp. */
        const val GAP = Metrics.SPACE_M
    }
}
