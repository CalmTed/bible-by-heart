package com.calmted.biblebyheart.ui.kit

import android.animation.ValueAnimator
import android.view.View
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.nav.Screen
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * How the parts of a screen arrive each time it is opened: each fades in and rises into its
 * place on the move spring, one after another, so the order of things is seen. Nothing waits for
 * it: what is arriving can be tapped already. With the system's animations off nothing arrives,
 * everything stands in its place.
 */
object Entrance {
    /** Whether anything arrives: false while the system's animations are off. */
    val moves: Boolean
        get() = ValueAnimator.areAnimatorsEnabled()

    /**
     * Lets [screen], opened or come back to, play its opening. The one place that decides it: the
     * navigator asks for every screen it puts on the display (see [Screen.opened]).
     */
    fun open(screen: Screen) {
        if (moves) screen.opened()
    }

    /**
     * Lets [view], the [order]th of the views arriving together, rise in from a little further down
     * than the one before it, so they arrive one after another although they start together.
     */
    fun riseIn(view: View, order: Int, clock: FrameClock, theme: Theme) =
        rise(view, clock, theme.dp(Metrics.SPACE_XXL).toFloat() * (order + 1))

    /**
     * Lets [views] rise in one after another, the first after [delayMs] and each next one
     * [Motion.STEP_MS] later, each from [Motion.RISE] below its place. They are hidden until their turn.
     */
    fun inTurn(views: List<View>, clock: FrameClock, theme: Theme, delayMs: Long = 0L) {
        if (!moves) return
        val from = theme.dp(Motion.RISE)
        views.forEachIndexed { i, view ->
            view.alpha = 0f
            view.postDelayed({ rise(view, clock, from) }, delayMs + i * Motion.STEP_MS)
        }
    }

    /**
     * The share bar [index] of [count] growing one after another has grown when the whole growth is
     * [shown] of the way: each grows over 1 / [Motion.GROW_SPAN] of it, the starts spread so the last
     * one ends with the whole.
     */
    fun grown(shown: Float, index: Int, count: Int): Float {
        val span = 1f / Motion.GROW_SPAN
        val step = if (count > 1) (1f - span) / (count - 1) else 0f
        return ((shown - index * step) / span).coerceIn(0f, 1f)
    }

    private fun rise(view: View, clock: FrameClock, from: Float) {
        if (!moves) {
            view.alpha = 1f
            return
        }
        view.alpha = 0f
        view.translationY = from
        AnimatedValue(clock, 0f, threshold = 0.001f) { arrived ->
            view.translationY = (1f - arrived) * from
            view.alpha = arrived.coerceIn(0f, 1f)
        }.animateTo(1f, Motion.MOVE)
    }
}
