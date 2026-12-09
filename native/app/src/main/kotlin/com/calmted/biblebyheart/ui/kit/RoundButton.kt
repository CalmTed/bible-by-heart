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
 * A round button filled with the accent gradient, with [icon] drawn [ICON] dp high in its middle,
 * [SIZE] dp across; named [description] for screen readers. [onPress] runs on a tap.
 */
class RoundButton(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    icon: Artwork,
    description: Int,
    onPress: () -> Unit,
) : FrameLayout(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

    init {
        background = theme.gradient(radiusDp = SIZE / 2f)
        minimumWidth = theme.dp(SIZE)
        minimumHeight = theme.dp(SIZE)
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

    override fun getAccessibilityClassName(): CharSequence = android.widget.Button::class.java.name

    companion object {
        /** The button's width and height, in dp. */
        const val SIZE = 64

        /** The picture's height, in dp. */
        const val ICON = 28
    }
}
