package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.TextView
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A short line of accent text that does something when tapped, such as "All 31 ›" beside a
 * heading. Its padding widens the place a finger can land; it sinks a little under the finger
 * like the other controls.
 */
class TextLink(context: Context, theme: Theme, clock: FrameClock) : TextView(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

    init {
        val room = theme.dp(ROOM)
        setPadding(room, room, 0, room)
        isClickable = true
        isFocusable = true
        theme.style(this, TextStyle.CAPTION_STRONG, theme.palette.accent)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isEnabled) press.onTouchEvent(event) else press.release()
        return super.onTouchEvent(event)
    }

    /** The platform clicks through here from its own touch handling, called above. */
    override fun performClick(): Boolean = super.performClick()

    override fun getAccessibilityClassName(): CharSequence = android.widget.Button::class.java.name

    companion object {
        /** The room in dp around the text, on every side but the end, where a finger can land too. */
        const val ROOM = Metrics.SPACE_M
    }
}
