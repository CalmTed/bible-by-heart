package com.calmted.biblebyheart.feedback

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.BugIcon
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The small bug at the top of a screen that opens the report form: quiet, in the second text
 * color, with a touch target of the platform's minimum around it. [open] runs on a tap.
 */
class ReportButton(context: Context, theme: Theme, clock: FrameClock, open: () -> Unit) : FrameLayout(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

    init {
        addView(
            ArtworkView(context, BugIcon.of(theme.palette.textSecond), theme.dp(ICON)),
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )
        contentDescription = context.getString(R.string.report_open)
        isClickable = true
        isFocusable = true
        setOnClickListener { open() }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        press.onTouchEvent(event)
        return super.onTouchEvent(event)
    }

    /** The platform clicks through here from its own touch handling, called above. */
    override fun performClick(): Boolean = super.performClick()

    override fun getAccessibilityClassName(): CharSequence = android.widget.Button::class.java.name

    companion object {
        /** The touch target's side, in dp. */
        const val SIZE = 48
        private const val ICON = 24

        /**
         * A screen's [title] with the button for [open] at the end of its row, the bug's own edge
         * in line with the content's edge while its touch target reaches past it.
         */
        fun titleRow(context: Context, theme: Theme, clock: FrameClock, title: View, open: () -> Unit): LinearLayout =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                addView(
                    ReportButton(context, theme, clock, open),
                    LinearLayout.LayoutParams(theme.dp(SIZE), theme.dp(SIZE)).apply {
                        marginStart = theme.dp(Metrics.SPACE_S)
                        marginEnd = -theme.dp((SIZE - ICON) / 2)
                    },
                )
            }
    }
}
