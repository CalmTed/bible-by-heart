package com.calmted.biblebyheart.account

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.FieldIcons
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The account in the middle of a page's top: a round place for a picture, holding the first letter
 * of its name, then the name and the [email] given, left out when empty. With [onPress] it is a
 * button that sinks under the finger.
 */
class AccountHero(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    account: AccountSummary,
    email: String,
    onPress: (() -> Unit)? = null,
) : LinearLayout(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        val side = theme.dp(PICTURE)
        val picture = FrameLayout(context).apply {
            background = theme.gradient().apply { shape = GradientDrawable.OVAL }
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        val initial = account.initial
        val inside: View = if (initial.isEmpty()) {
            ArtworkView(context, FieldIcons.person(theme.palette.onAccent), theme.dp(ICON))
        } else {
            Label(context, theme, TextStyle.DISPLAY, theme.palette.onAccent).apply {
                text = initial
                includeFontPadding = false
            }
        }
        picture.addView(inside, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER,
        ))
        addView(picture, LayoutParams(side, side))
        val name = account.shownName ?: context.getString(R.string.settings_account)
        addView(centered(context, theme, TextStyle.HEADING, name), spaced(theme, Metrics.SPACE_M))
        // An account known by its email alone already shows it as its name.
        val line = email.takeIf { it.isNotEmpty() && it != name }
        line?.let { addView(centered(context, theme, TextStyle.BODY, it, theme.palette.textSecond), spaced(theme, Metrics.SPACE_XS)) }
        if (onPress != null) {
            val edge = theme.dp(Metrics.SPACE_M)
            setPadding(edge, edge, edge, edge)
            isFocusable = true
            contentDescription = listOfNotNull(name, line).joinToString(", ")
            setOnClickListener { onPress() }
        }
    }

    private fun centered(context: Context, theme: Theme, style: TextStyle, text: String, color: Int = theme.palette.text) =
        Label(context, theme, style, color).apply {
            this.text = text
            gravity = Gravity.CENTER_HORIZONTAL
        }

    private fun spaced(theme: Theme, topDp: Int) =
        LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = theme.dp(topDp) }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isClickable) press.onTouchEvent(event)
        return super.onTouchEvent(event)
    }

    /** The platform clicks through here from its own touch handling, called above. */
    override fun performClick(): Boolean = super.performClick()

    override fun getAccessibilityClassName(): CharSequence =
        if (isClickable) android.widget.Button::class.java.name else super.getAccessibilityClassName()

    private companion object {
        const val PICTURE = 84
        const val ICON = 40
    }
}
