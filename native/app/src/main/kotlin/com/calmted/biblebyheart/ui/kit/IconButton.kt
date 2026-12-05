package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A small picture that acts as a button, such as the bug at the top of a screen: [icon] drawn
 * [ICON] dp high in the middle of a touch target of the platform's minimum, named [description]
 * for screen readers. [onPress] runs on a tap.
 */
open class IconButton(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    icon: Artwork,
    description: Int,
    onPress: () -> Unit,
) : FrameLayout(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

    init {
        addView(
            ArtworkView(context, icon, theme.dp(ICON)),
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )
        contentDescription = context.getString(description)
        isClickable = true
        isFocusable = true
        setOnClickListener { onPress() }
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

        /** The picture's height, in dp. */
        const val ICON = 24
    }
}
