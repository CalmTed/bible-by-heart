package com.calmted.biblebyheart.onboarding

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.suggestions.SuggestionText
import com.calmted.biblebyheart.ui.art.ArtworkView
import com.calmted.biblebyheart.ui.art.CheckIcon
import com.calmted.biblebyheart.ui.art.PlusIcon
import com.calmted.biblebyheart.ui.kit.IconButton
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.PressScale
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A suggested passage: its [address] and, under it, the part of its [text] it is remembered for
 * (`…so loved the world…`), or the start of its text when no part is written. A round add
 * button at the right edge chooses it and lets it go through [onChoose]; a tap anywhere else on
 * the card opens the whole text in place, the remembered part set in bold, and another tap
 * closes it. The text comes at once or later through [showText]. A chosen card gets the
 * gradient outline and a filled button with a check.
 */
class SuggestionCard(
    context: Context,
    private val theme: Theme,
    private val clock: FrameClock,
    private val address: String,
    text: SuggestionText?,
    private val onChoose: () -> Unit,
) : LinearLayout(context) {
    private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())

    private val add = AddButton()

    private val body = Label(context, theme, TextStyle.SCRIPTURE_CARD, theme.palette.textSecond).apply {
        ellipsize = TextUtils.TruncateAt.END
        visibility = GONE
    }

    private var remembered: RememberedPart? = null

    /** Whether the whole text is shown. */
    var isOpen = false
        private set

    /** The card's height on its way to the new one while it opens or closes; null at rest. */
    private var growth: AnimatedValue? = null

    init {
        orientation = HORIZONTAL
        val edge = theme.dp(Metrics.SPACE_L)
        setPadding(edge, edge, theme.dp(Metrics.SPACE_XS), edge)
        isClickable = true
        isFocusable = true
        setOnClickListener { toggleOpen() }
        val column = LinearLayout(context).apply {
            orientation = VERTICAL
            addView(Label(context, theme, TextStyle.ADDRESS).apply { this.text = address })
            addView(
                body,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                    topMargin = theme.dp(Metrics.SPACE_XS)
                },
            )
        }
        addView(column, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { gravity = Gravity.CENTER_VERTICAL })
        val target = theme.dp(IconButton.SIZE)
        addView(add, LayoutParams(target, target).apply { gravity = Gravity.CENTER_VERTICAL })
        if (text != null) setText(text)
        paint()
    }

    /** Puts [text] under the address, fading in on the gentle spring; a card that has text keeps it. */
    fun showText(text: SuggestionText) {
        if (remembered != null) return
        setText(text)
        body.alpha = 0f
        AnimatedValue(clock, 0f, threshold = 0.001f) { body.alpha = it.coerceIn(0f, 1f) }.animateTo(1f, Motion.GENTLE)
    }

    private fun setText(text: SuggestionText) {
        remembered = RememberedPart(text.text, text.part)
        body.visibility = VISIBLE
        fillBody()
    }

    private fun fillBody() {
        val remembered = remembered ?: return
        if (isOpen) {
            body.text = marked(remembered)
            body.maxLines = Int.MAX_VALUE
        } else {
            body.text = remembered.short
            body.maxLines = if (remembered.isFound) Int.MAX_VALUE else CLOSED_LINES
        }
    }

    /** The whole text, the remembered part in bold and in the main text color. */
    private fun marked(remembered: RememberedPart): CharSequence {
        val whole = SpannableString(remembered.whole)
        if (remembered.isFound) {
            whole.setSpan(StyleSpan(Typeface.BOLD), remembered.start, remembered.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            whole.setSpan(
                ForegroundColorSpan(theme.palette.text),
                remembered.start,
                remembered.end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
        return whole
    }

    /**
     * Opens or closes the whole text. The card grows or shrinks to its new height on the move
     * spring, from wherever it is, so a quick second tap turns it back mid-way.
     */
    private fun toggleOpen() {
        val remembered = remembered ?: return
        if (!remembered.opensFurther() && !isOpen) return
        val from = height
        isOpen = !isOpen
        fillBody()
        if (!isLaidOut) return
        measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
        )
        val to = measuredHeight.toFloat()
        val grow = growth ?: run {
            // Held at its height until the spring moves it, so no layout shows the end at once.
            layoutParams = layoutParams.apply { height = from }
            AnimatedValue(clock, from.toFloat(), threshold = 0.5f) { at ->
                val low = minOf(from.toFloat(), to)
                val high = maxOf(from.toFloat(), to)
                layoutParams = layoutParams.apply { height = at.coerceIn(low, high).toInt() }
            }.also { growth = it }
        }
        grow.animateTo(to, Motion.MOVE) {
            growth = null
            layoutParams = layoutParams.apply { height = LayoutParams.WRAP_CONTENT }
        }
    }

    /** Whether opening shows more than the closed card does. */
    private fun RememberedPart.opensFurther(): Boolean = short != whole || body.layout?.let { layout ->
        layout.lineCount > 0 && layout.getEllipsisCount(layout.lineCount - 1) > 0
    } == true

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

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (!isOpen && remembered?.opensFurther() != true) return
        info.addAction(
            AccessibilityNodeInfo.AccessibilityAction(
                AccessibilityNodeInfo.ACTION_CLICK,
                context.getString(if (isOpen) R.string.onboarding_card_close else R.string.onboarding_card_open),
            ),
        )
    }

    private fun paint() {
        background = if (isSelected) theme.gradientOutline(Metrics.CORNER) else theme.rounded(theme.palette.surface, Metrics.CORNER)
        add.paint(isSelected)
    }

    /**
     * The round button that chooses the passage: a gradient ring with a plus, or, once chosen, a
     * gradient disc with a check. It sits in a touch target of the platform's minimum.
     */
    private inner class AddButton : FrameLayout(context) {
        private val press = PressScale(this, clock, ViewConfiguration.get(context).scaledTouchSlop.toFloat())
        private val disc = FrameLayout(context)
        private val plus = ArtworkView(context, PlusIcon.of(theme.palette.accent), theme.dp(ICON))
        private val check = ArtworkView(context, CheckIcon.of(theme.palette.onAccent), theme.dp(ICON))

        init {
            val size = theme.dp(BUTTON)
            addView(disc, LayoutParams(size, size, Gravity.CENTER))
            for (icon in listOf(plus, check)) {
                disc.addView(icon, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onChoose() }
        }

        fun paint(chosen: Boolean) {
            plus.visibility = if (chosen) View.GONE else View.VISIBLE
            check.visibility = if (chosen) View.VISIBLE else View.GONE
            disc.background = if (chosen) {
                theme.gradient(Metrics.CORNER_PILL).apply { shape = GradientDrawable.OVAL }
            } else {
                val ring = theme.dp(Metrics.OUTLINE)
                val inside = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(theme.palette.surface)
                }
                LayerDrawable(arrayOf(theme.gradient().apply { shape = GradientDrawable.OVAL }, inside)).apply {
                    setLayerInset(1, ring, ring, ring, ring)
                }
            }
            contentDescription = context.getString(R.string.onboarding_choose, address)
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
    }

    private companion object {
        /** The add button's round's size, in dp. */
        const val BUTTON = 36

        /** Its icon's size, in dp. */
        const val ICON = 20

        /** How many lines of the text's start a closed card shows when no remembered part is written. */
        const val CLOSED_LINES = 2
    }
}
