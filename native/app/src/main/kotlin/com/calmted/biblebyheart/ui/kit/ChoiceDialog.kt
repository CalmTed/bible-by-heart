package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A short list of choices over a dimmed screen: a titled card in the middle with one row per
 * option, the [chosen] one marked. A tap on a row closes the dialog and runs [onChoose] with the
 * row's index; a tap beside the card only closes it.
 *
 * [showIn] adds it over a full-screen [FrameLayout]; it fades and grows in on the move spring and
 * takes itself away when it has faded out.
 */
class ChoiceDialog(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    title: Int,
    options: List<String>,
    chosen: Int,
    private val onChoose: (Int) -> Unit,
) : FrameLayout(context) {
    private val card = LinearLayout(context)
    private var closing = false

    private val shown = AnimatedValue(clock, 0f, threshold = 0.002f) { t ->
        // The spring may pass its target a little; alpha stays within its range.
        alpha = t.coerceIn(0f, 1f)
        val scale = HIDDEN_SCALE + (1f - HIDDEN_SCALE) * t
        card.scaleX = scale
        card.scaleY = scale
    }

    init {
        alpha = 0f
        setBackgroundColor(theme.palette.backdrop)
        isClickable = true
        setOnClickListener { close() }

        val edge = theme.dp(Metrics.SCREEN_EDGE)
        card.apply {
            orientation = LinearLayout.VERTICAL
            background = theme.rounded(theme.palette.surface, Metrics.CORNER)
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            setPadding(0, edge, 0, theme.dp(Metrics.SPACE_S))
            // A tap on the card between its rows does not close the dialog.
            isClickable = true
        }
        val heading = Label(context, theme, TextStyle.HEADING).apply { setText(title) }
        card.addView(heading, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { setMargins(edge, 0, edge, theme.dp(Metrics.SPACE_S)) })
        options.forEachIndexed { index, option ->
            val row = ListRow(context, theme).apply {
                this.title = option
                isSelected = index == chosen
                if (index == chosen) setTrailing(Label(context, theme, TextStyle.BODY_STRONG, theme.palette.accent).apply { text = CHECK })
                setOnClickListener { choose(index) }
            }
            card.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
            setMargins(edge, edge, edge, edge)
        })
    }

    /** Shows the dialog over [host], which fills the screen. */
    fun showIn(host: FrameLayout) {
        host.addView(this, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        shown.animateTo(1f, Motion.MOVE)
    }

    /** Fades the dialog out and takes it away; a dialog already closing ignores taps. */
    fun close() {
        if (closing) return
        closing = true
        shown.animateTo(0f, Motion.MOVE) { (parent as? ViewGroup)?.removeView(this) }
    }

    private fun choose(index: Int) {
        if (closing) return
        close()
        onChoose(index)
    }

    private companion object {
        /** How large the card starts before it grows to its size. */
        const val HIDDEN_SCALE = 0.92f

        const val CHECK = "✓"
    }
}
