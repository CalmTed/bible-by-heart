package com.calmted.biblebyheart.ui.motion

import com.calmted.biblebyheart.ui.theme.Motion
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/**
 * Turns between neighbouring items, such as days or months, with a sideways drag. The item in
 * sight follows the finger; past the last item on either side it moves a third as far and comes
 * back. On release it turns when the finger has carried it, or flicked it, more than halfway and
 * there is an item that way ([can]); otherwise it settles back. A turn slides the item out on the
 * move spring, then [turn] swaps in its neighbour, which settles into place on the same spring
 * keeping the speed. Forward is the next item, reached by moving the finger to the left.
 *
 * [place] hears where the item in sight is, in pixels from its place, on every change. With
 * [besideShown] the neighbour is drawn beside it ([place]'s offset plus or minus [width]) and slides
 * in as the finger drags; without it the neighbour comes in from the far side once the item is out.
 *
 * [width] is how far a turn moves, in pixels. Used on the main thread only.
 */
class SideTurn(
    clock: FrameClock,
    touchSlop: Float,
    private val width: () -> Float,
    private val besideShown: Boolean,
    private val can: (forward: Boolean) -> Boolean,
    private val place: (offset: Float) -> Unit,
    private val turn: (forward: Boolean) -> Unit,
) {
    /** The direction of a turn under way, until its item has slid out; null when none is. */
    private var turning: Boolean? = null

    /** What the turn under way does in place of [turn], given to [go]; a finger catching the turn drops it. */
    private var instead: (() -> Unit)? = null

    /**
     * The item settles by itself, with no resistance: a swapped-in item, whose own neighbours may
     * not be known yet, or one settling back from where a resisted drag left it. A new touch on
     * the item at rest ends it.
     */
    private var free = false

    private val offset = AnimatedValue(clock, 0f, threshold = 0.5f) { onChange(it) }

    private val drag = DragGesture(DragGesture.Axis.HORIZONTAL, touchSlop, offset) { settle(it) }

    /** Whether a finger is dragging the item now. */
    val isDragging: Boolean
        get() = drag.isDragging

    /** Feeds a touch event of [view], as [DragGesture.onTouchEvent] does. */
    fun onTouchEvent(event: MotionEvent, view: View): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) touched()
        return drag.onTouchEvent(event, view)
    }

    /** A finger touches at ([x], [y]) at [timeNanos]; [move] and [up] follow it. */
    fun down(x: Float, y: Float, timeNanos: Long) {
        touched()
        drag.down(x, y, timeNanos)
    }

    fun move(x: Float, y: Float, timeNanos: Long) = drag.move(x, y, timeNanos)

    fun up(timeNanos: Long) = drag.up(timeNanos)

    private fun touched() {
        if (!offset.isAnimating) free = false
    }

    /**
     * Turns to the next item ([forward]) or the one before, as a release past halfway would; nothing
     * when there is none. With [instead] the turn slides that way whatever [can] says and runs
     * [instead] in place of [turn], for example to go to a day picked further away.
     */
    fun go(forward: Boolean, instead: (() -> Unit)? = null) {
        if (instead == null && !can(forward)) return
        val w = width()
        if (w <= 0f) {
            if (instead != null) instead() else turn(forward)
            return
        }
        this.instead = instead
        slideOut(forward, offset.velocity)
    }

    /** Where the item in sight is, in pixels from its place. */
    val shown: Float
        get() = visible(offset.value)

    private fun settle(velocity: Float) {
        instead = null
        val w = width()
        val flung = offset.value + velocity * Motion.FLING_SECONDS
        val forward = flung < 0f
        if (w > 0f && abs(flung) > w / 2f && can(forward)) {
            slideOut(forward, velocity)
        } else {
            turning = null
            // Settles from where the item is seen, so a resisted drag does not jump back out.
            val seen = visible(offset.value)
            free = true
            if (seen != offset.value) offset.snapTo(seen)
            offset.animateTo(0f, Motion.MOVE, velocity)
        }
    }

    private fun slideOut(forward: Boolean, velocity: Float) {
        turning = forward
        offset.animateTo(if (forward) -width() else width(), Motion.MOVE, velocity)
    }

    private fun onChange(value: Float) {
        val forward = turning
        val w = width()
        if (forward != null && (if (forward) value <= -w + EDGE else value >= w - EDGE)) {
            turning = null
            free = true
            val instead = instead
            this.instead = null
            if (instead != null) instead() else turn(forward)
            // The neighbour takes over where it is seen: beside the item, or on the far side.
            val shift = if (besideShown) w else 2 * w
            val speed = offset.velocity
            offset.snapTo(if (forward) value + shift else value - shift)
            offset.animateTo(0f, Motion.MOVE, speed)
            return
        }
        place(visible(value))
    }

    /** Past the last item on either side the item moves a third as far as the finger. */
    private fun visible(raw: Float): Float = when {
        free || turning != null -> raw
        raw < 0f && !can(true) -> raw / Motion.DRAG_RESISTANCE
        raw > 0f && !can(false) -> raw / Motion.DRAG_RESISTANCE
        else -> raw
    }

    private companion object {
        /** How close to fully out, in pixels, an item counts as out. */
        const val EDGE = 0.5f
    }
}
