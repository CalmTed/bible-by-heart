package com.calmted.biblebyheart.onboarding

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A suggested passage to choose with one tap: its [address] beside a round mark, and the start
 * of its text under it, when there is text to show: [text] at once, or later through [showText].
 * A chosen card gets the gradient outline and a filled mark with a check.
 */
class SuggestionCard(
    context: Context,
    private val theme: Theme,
    private val clock: FrameClock,
    address: String,
    text: String?,
) : LinearLayout(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

    private val mark = TextView(context).apply {
        gravity = Gravity.CENTER
        theme.style(this, TextStyle.CAPTION_STRONG, theme.palette.text)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Declared above the initializer, which may add the text and so set it. */
    private var hasText = false

    init {
        orientation = VERTICAL
        val edge = theme.dp(Metrics.SPACE_L)
        setPadding(edge, edge, edge, edge)
        isClickable = true
        isFocusable = true
        val top = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                Label(context, theme, TextStyle.BODY_STRONG, theme.palette.accent).apply { this.text = address },
                LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
            )
            val size = theme.dp(MARK)
            addView(mark, LayoutParams(size, size).apply { marginStart = theme.dp(Metrics.SPACE_S) })
        }
        addView(top)
        if (text != null) addText(text)
        paint()
    }

    /** Puts [text] under the address, fading in on the gentle spring; a card that has text keeps it. */
    fun showText(text: String) {
        if (hasText) return
        val label = addText(text)
        label.alpha = 0f
        AnimatedValue(clock, 0f, threshold = 0.001f) { label.alpha = it.coerceIn(0f, 1f) }.animateTo(1f, Motion.GENTLE)
    }

    private fun addText(text: String): Label {
        hasText = true
        val label = Label(context, theme, TextStyle.SCRIPTURE).apply {
            this.text = text
            maxLines = TEXT_LINES
            ellipsize = TextUtils.TruncateAt.END
        }
        addView(
            label,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = theme.dp(Metrics.SPACE_S)
            },
        )
        return label
    }

    override fun setSelected(selected: Boolean) {
        if (selected == isSelected) return
        super.setSelected(selected)
        paint()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        press.onTouchEvent(event)
        return super.onTouchEvent(event)
    }

    /** The platform clicks through here from its own touch handling, called above. */
    override fun performClick(): Boolean = super.performClick()

    override fun getAccessibilityClassName(): CharSequence = android.widget.CheckBox::class.java.name

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.isCheckable = true
        info.isChecked = isSelected
    }

    private fun paint() {
        val p = theme.palette
        background = if (isSelected) theme.gradientOutline(Metrics.CORNER) else theme.rounded(p.surface, Metrics.CORNER)
        mark.text = if (isSelected) CHECK else ""
        mark.background = if (isSelected) {
            theme.gradient(Metrics.CORNER_PILL)
        } else {
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setStroke(theme.dp(Metrics.OUTLINE), p.emptyMark)
            }
        }
    }

    private companion object {
        /** The round mark's size, in dp. */
        const val MARK = 24

        /** How many lines of the passage a card shows before it trails off. */
        const val TEXT_LINES = 4

        const val CHECK = "✓"
    }
}
