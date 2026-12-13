package com.calmted.biblebyheart.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.kit.ListRow
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The train modes to choose from, in a sheet that grows up out of the Train button [from]: its
 * outline widens and rises from the button's to its own on the move spring while the button's
 * gradient fades into the card color and the rows come into sight; closing runs it back.
 *
 * One row per mode with how many passages a session of it takes; the [active] one is marked, and
 * a mode that takes none cannot be chosen. A tap on a row closes the sheet and runs [onChoose]
 * with the mode's id; a tap beside the sheet only closes it.
 */
class TrainModeSheet(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    modes: List<HomeTrainMode>,
    active: String?,
    private val from: View,
    private val onChoose: (String) -> Unit,
) : FrameLayout(context) {
    private val sheet = Sheet(context, theme)
    private val rows = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    /** The sheet is running back into the button and about to take itself away; it takes no more choices. */
    var isClosing = false
        private set

    /** How far the sheet has grown, from the Train button (0) to its own size (1). */
    private val grown = AnimatedValue(clock, 0f, threshold = 0.002f) { applyGrowth() }

    init {
        setBackgroundColor(theme.palette.backdrop)
        alpha = 0f
        isClickable = true
        setOnClickListener { close() }

        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val heading = Label(context, theme, TextStyle.HEADING).apply { setText(R.string.home_train_modes) }
        rows.addView(heading, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            setMargins(edge, edge, edge, theme.dp(Metrics.SPACE_S))
        })
        modes.forEach { mode ->
            val row = ListRow(context, theme).apply {
                title = mode.name
                subtitle = resources.getQuantityString(R.plurals.home_train_mode_passages, mode.passages, mode.passages)
                if (mode.id == active) setTrailing(Label(context, theme, TextStyle.BODY_STRONG, theme.palette.accent).apply { text = CHECK })
                isSelected = mode.id == active
                setOnClickListener { choose(mode.id) }
                isEnabled = mode.passages > 0
            }
            rows.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        rows.setPadding(0, 0, 0, theme.dp(Metrics.SPACE_S))
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(rows)
        }
        sheet.addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(sheet)
    }

    /** Shows the sheet over [host], which fills the screen, standing [bottom] pixels above its foot and [side] in from its sides. */
    fun showIn(host: FrameLayout, side: Int, bottom: Int) {
        host.addView(this, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        sheet.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            leftMargin = side
            rightMargin = side
            bottomMargin = bottom
            // At most most of the screen, so a long list scrolls inside it and the dimmed room above still closes it.
            topMargin = host.height / TOP_SHARE
        }
        rows.alpha = 0f
        grown.animateTo(1f, Motion.MOVE)
    }

    /** Runs the sheet back into the Train button and takes it away; a sheet already closing ignores taps. */
    fun close() {
        if (isClosing) return
        isClosing = true
        grown.animateTo(0f, Motion.MOVE) { (parent as? ViewGroup)?.removeView(this) }
    }

    private fun choose(id: String) {
        if (isClosing) return
        close()
        onChoose(id)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        applyGrowth()
    }

    private fun applyGrowth() {
        // The spring may pass its target a little; the shares stay within their range.
        val t = grown.value.coerceIn(0f, 1f)
        alpha = t
        // The rows come in over the second half of the growth, once there is room for them.
        rows.alpha = ((t - 0.5f) * 2f).coerceIn(0f, 1f)
        sheet.grow(grown.value, buttonInSheet())
    }

    /** The Train button's bounds in the sheet's own coordinates, or null before both are laid out. */
    private fun buttonInSheet(): Rect? {
        if (from.width == 0 || sheet.width == 0) return null
        val button = IntArray(2).also(from::getLocationInWindow)
        val own = IntArray(2).also(sheet::getLocationInWindow)
        val left = button[0] - own[0]
        val top = button[1] - own[1]
        return Rect(left, top, left + from.width, top + from.height)
    }

    /** The card, clipped to an outline between the Train button's and its own, with the button's gradient over it. */
    private class Sheet(context: Context, private val theme: Theme) : FrameLayout(context) {
        private val gradient = theme.gradient(Metrics.CORNER_PILL)
        private val shape = Rect()
        private var radius = 0f
        private var cover = 0

        init {
            background = theme.rounded(theme.palette.surface, Metrics.CORNER)
            isClickable = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    if (shape.isEmpty) outline.setRoundRect(0, 0, view.width, view.height, theme.dp(Metrics.CORNER))
                    else outline.setRoundRect(shape, radius)
                }
            }
            clipToOutline = true
            setWillNotDraw(false)
        }

        /** Shapes the card [t] of the way from [button] to its own bounds; before [button] is known it is drawn whole. */
        fun grow(t: Float, button: Rect?) {
            if (button == null) {
                shape.setEmpty()
                cover = 0
            } else {
                fun mix(from: Int, to: Int) = (from + (to - from) * t).toInt()
                shape.set(mix(button.left, 0), mix(button.top, 0), mix(button.right, width), mix(button.bottom, height))
                radius = theme.dp(Metrics.CORNER) + (button.height() / 2f - theme.dp(Metrics.CORNER)) * (1f - t.coerceIn(0f, 1f))
                cover = ((1f - t * 2f).coerceIn(0f, 1f) * 255).toInt()
            }
            invalidateOutline()
            invalidate()
        }

        override fun dispatchDraw(canvas: Canvas) {
            super.dispatchDraw(canvas)
            if (cover == 0 || shape.isEmpty) return
            gradient.bounds = shape
            gradient.cornerRadius = radius
            gradient.alpha = cover
            gradient.draw(canvas)
        }
    }

    private companion object {
        const val CHECK = "✓"

        /** The room left above the sheet: a fifth of the screen at least. */
        const val TOP_SHARE = 5
    }
}
