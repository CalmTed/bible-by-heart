package com.calmted.biblebyheart.home

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.TrophyCup
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.kit.TouchPoint
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/** A milestone's label on home: the cup and a bold line, tapped to celebrate. */
class CelebrationLabel(context: Context, theme: Theme, clock: FrameClock) : LinearLayout(context) {
    private val label = Label(context, theme, TextStyle.MILESTONE)

    /** The line naming the milestone. */
    var text: CharSequence
        get() = label.text
        set(value) {
            label.text = value
        }

    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

    /** Where the finger last touched the label, where its celebration starts. */
    val touch = TouchPoint.of(this)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        addView(
            ArtworkView(context, TrophyCup.of(theme.palette.trophy), theme.dp(ICON_HEIGHT)),
            LayoutParams(LayoutParams.WRAP_CONTENT, theme.dp(ICON_HEIGHT)),
        )
        addView(label, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            marginStart = theme.dp(Metrics.SPACE_S)
        })
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        press.onTouchEvent(event)
        return super.onTouchEvent(event)
    }

    private companion object {
        const val ICON_HEIGHT = 28
    }
}
