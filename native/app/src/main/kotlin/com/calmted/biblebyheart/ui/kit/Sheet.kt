package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * A card that rises from the bottom of a dimmed screen, in thumb reach; the sheets fill [card].
 * A tap beside the card closes it.
 *
 * [showIn] adds it over a full-screen [FrameLayout]; it rises on the move spring and takes itself
 * away when it has sunk out of sight.
 */
abstract class Sheet(context: Context, theme: Theme, clock: FrameClock) : FrameLayout(context) {
    protected val card = LinearLayout(context)

    /** The sheet is sinking and about to take itself away; it takes no more choices. */
    var isClosing = false
        private set

    private val shown = AnimatedValue(clock, 0f, threshold = 0.002f) { applyShown() }

    init {
        alpha = 0f
        setBackgroundColor(theme.palette.backdrop)
        isClickable = true
        setOnClickListener { close() }

        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val corner = theme.dp(Metrics.CORNER)
        card.apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(theme.palette.surface)
                cornerRadii = floatArrayOf(corner, corner, corner, corner, 0f, 0f, 0f, 0f)
            }
            setPadding(edge, theme.dp(Metrics.SPACE_XXL), edge, theme.dp(Metrics.SPACE_XXL))
            // A tap on the card between its rows does not close the sheet.
            isClickable = true
        }
        addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
    }

    /** Shows the sheet over [host], which fills the screen, its card above the navigation bar. */
    fun showIn(host: FrameLayout) {
        val bar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            host.rootWindowInsets?.getInsets(WindowInsets.Type.navigationBars())?.bottom ?: 0
        } else {
            0
        }
        card.setPadding(card.paddingLeft, card.paddingTop, card.paddingRight, card.paddingBottom + bar)
        host.addView(this, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        shown.animateTo(1f, Motion.MOVE)
    }

    /** What back does while the sheet is open: closes it, unless the sheet has steps of its own to go back through. */
    open fun stepBack() = close()

    /** Sinks the sheet and takes it away; a sheet already closing ignores taps. */
    fun close() {
        if (isClosing) return
        isClosing = true
        shown.animateTo(0f, Motion.MOVE) { (parent as? ViewGroup)?.removeView(this) }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        applyShown()
    }

    private fun applyShown() {
        val t = shown.value
        // The spring may pass its target a little; alpha stays within its range.
        alpha = t.coerceIn(0f, 1f)
        card.translationY = card.height * (1f - t)
    }
}
