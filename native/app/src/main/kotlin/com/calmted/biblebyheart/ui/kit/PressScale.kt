package com.calmted.biblebyheart.ui.kit

import android.view.MotionEvent
import android.view.View
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Motion

/**
 * Sinks [view] a little while a finger holds it and springs it back on release. The owner
 * passes every touch event to [onTouchEvent].
 *
 * The press shows the moment the finger lands, not after the platform's tap delay, so the
 * control answers at once. A finger that slides off by more than [slop] pixels lets go, and
 * sliding back does not press again, the same as the platform's own pressed state.
 */
class PressScale(private val view: View, clock: FrameClock, private val slop: Float) {

    private val scale = AnimatedValue(clock, 1f, threshold = 0.001f) {
        view.scaleX = it
        view.scaleY = it
    }

    private var held = false

    fun onTouchEvent(event: MotionEvent) {
        val next = heldAfter(
            event.actionMasked, event.x, event.y, view.width, view.height, slop, held,
        )
        hold(next)
    }

    /** Springs back, for a control that stops taking touches while held. */
    fun release() = hold(false)

    private fun hold(next: Boolean) {
        if (next == held) return
        held = next
        scale.animateTo(if (held) Motion.PRESS_SCALE else 1f, Motion.QUICK)
    }

    companion object {
        /**
         * Whether the control is held after a touch event of [action] at ([x], [y]) on a control
         * of [width] by [height] pixels, when it was [held] before.
         */
        fun heldAfter(
            action: Int,
            x: Float,
            y: Float,
            width: Int,
            height: Int,
            slop: Float,
            held: Boolean,
        ): Boolean = when (action) {
            MotionEvent.ACTION_DOWN -> true
            MotionEvent.ACTION_MOVE ->
                held && x >= -slop && y >= -slop && x < width + slop && y < height + slop
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> false
            else -> held
        }
    }
}
