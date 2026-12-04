package com.calmted.biblebyheart.ui.motion

import android.os.Build
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.sign

/**
 * Lets a finger drag an [AnimatedValue] along one [axis], then hands the finger's speed to
 * [onRelease], which settles the value with [AnimatedValue.animateTo] and that speed as its
 * start velocity.
 *
 * A drag starts once the finger has moved more than [touchSlop] along the axis, and more along
 * it than across it; the slop is taken off, so the value starts from where it rests instead of
 * jumping. A gesture that moves further across the axis first is left to someone else (another
 * drag on the other axis, a scrolling parent) and ignored until the next touch. Two gestures on
 * the two axes of one touch never both start by moving.
 *
 * Touching the value while it animates catches it: the animation stops where it is and the drag
 * starts at once, with no slop. Lifting without moving then releases it at zero speed. A caught
 * drag does not stop a gesture on the other axis from starting later; an owner with gestures on
 * both axes feeds the second one only when [isDragging] of the first is false after the touch
 * goes down.
 *
 * [onRelease] also runs when the system cancels a started drag, with zero speed, so the value
 * always comes to rest. Used on the main thread only.
 */
class DragGesture(
    private val axis: Axis,
    private val touchSlop: Float,
    private val value: AnimatedValue,
    private val onRelease: (velocity: Float) -> Unit,
) {
    enum class Axis { HORIZONTAL, VERTICAL }

    private enum class State { IDLE, PENDING, DRAGGING, IGNORED }

    private var state = State.IDLE
    private var lastX = 0f
    private var lastY = 0f
    /** How far the finger has moved along and across the axis since it touched. */
    private var along = 0f
    private var across = 0f
    private val velocity = VelocityEstimator()
    private var pointerId = MotionEvent.INVALID_POINTER_ID
    private var handledDownTime = -1L

    val isDragging: Boolean
        get() = state == State.DRAGGING

    /**
     * A finger touches at ([x], [y]) at [timeNanos]. A drag still in progress is released at
     * zero speed first, so its value never stays where the lost touch left it.
     */
    fun down(x: Float, y: Float, timeNanos: Long) {
        cancel()
        lastX = x
        lastY = y
        along = 0f
        across = 0f
        velocity.clear()
        velocity.add(timeNanos, along)
        if (value.isAnimating) {
            value.stop()
            state = State.DRAGGING
        } else {
            state = State.PENDING
        }
    }

    /** The finger moves to ([x], [y]) at [timeNanos]. */
    fun move(x: Float, y: Float, timeNanos: Long) {
        if (state == State.IDLE || state == State.IGNORED) return
        val dx = x - lastX
        val dy = y - lastY
        lastX = x
        lastY = y
        val dAlong = if (axis == Axis.HORIZONTAL) dx else dy
        along += dAlong
        across += if (axis == Axis.HORIZONTAL) dy else dx
        velocity.add(timeNanos, along)
        if (state == State.DRAGGING) {
            value.snapTo(value.value + dAlong)
        } else if (abs(along) > touchSlop && abs(along) > abs(across)) {
            state = State.DRAGGING
            value.snapTo(value.value + along - sign(along) * touchSlop)
        } else if (abs(across) > touchSlop && abs(across) > abs(along)) {
            state = State.IGNORED
        }
    }

    /**
     * Another finger takes over at ([x], [y]), for example when the first one lifts while a
     * second stays down. The value does not jump to the new finger.
     */
    fun repoint(x: Float, y: Float) {
        lastX = x
        lastY = y
    }

    /** The finger lifts at [timeNanos]. */
    fun up(timeNanos: Long) {
        val wasDragging = state == State.DRAGGING
        state = State.IDLE
        if (wasDragging) onRelease(velocity.velocity(timeNanos))
    }

    /** The system takes the touch away. */
    fun cancel() {
        val wasDragging = state == State.DRAGGING
        state = State.IDLE
        if (wasDragging) onRelease(0f)
    }

    /**
     * Feeds a touch event of [view] into the gesture; returns whether the gesture still wants
     * this touch, as [View.onTouchEvent] does. Once a drag starts, [view]'s parents are asked
     * not to take the touch away.
     *
     * Positions are taken on the screen, so moving [view] with the value does not move the
     * finger's position under the gesture. In a parent that drags across its children, call it
     * from both onInterceptTouchEvent (returning [isDragging]) and onTouchEvent.
     */
    fun onTouchEvent(event: MotionEvent, view: View): Boolean {
        when (event.actionMasked) {
            // A parent that intercepts a touch on its first event gets that event twice: once to
            // intercept, once in its own onTouchEvent. The second copy is skipped.
            MotionEvent.ACTION_DOWN -> if (event.downTime != handledDownTime) {
                handledDownTime = event.downTime
                pointerId = event.getPointerId(0)
                down(event.rawX, event.rawY, event.eventTime * NANOS_PER_MILLI)
                if (isDragging) view.parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(pointerId)
                if (index >= 0) {
                    val wasDragging = isDragging
                    moveWithHistory(event, index)
                    if (!wasDragging && isDragging) {
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val leaving = event.actionIndex
                if (event.getPointerId(leaving) == pointerId) {
                    val next = if (leaving == 0) 1 else 0
                    pointerId = event.getPointerId(next)
                    repoint(screenX(event, next), screenY(event, next))
                }
            }
            MotionEvent.ACTION_UP -> {
                pointerId = MotionEvent.INVALID_POINTER_ID
                up(event.eventTime * NANOS_PER_MILLI)
            }
            MotionEvent.ACTION_CANCEL -> {
                pointerId = MotionEvent.INVALID_POINTER_ID
                cancel()
            }
        }
        return state == State.PENDING || state == State.DRAGGING
    }

    /**
     * Feeds the samples a move event batches between frames, then its current one. Only the
     * current sample has screen positions; the earlier ones are shifted by the same distance
     * between screen and view, which holds because the view moves only between events.
     */
    private fun moveWithHistory(event: MotionEvent, index: Int) {
        val x = screenX(event, index)
        val y = screenY(event, index)
        val shiftX = x - event.getX(index)
        val shiftY = y - event.getY(index)
        for (h in 0 until event.historySize) {
            move(
                event.getHistoricalX(index, h) + shiftX,
                event.getHistoricalY(index, h) + shiftY,
                event.getHistoricalEventTime(h) * NANOS_PER_MILLI,
            )
        }
        move(x, y, event.eventTime * NANOS_PER_MILLI)
    }

    private fun screenX(event: MotionEvent, index: Int): Float =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            event.getRawX(index)
        } else {
            event.getX(index) + event.rawX - event.x
        }

    private fun screenY(event: MotionEvent, index: Int): Float =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            event.getRawY(index)
        } else {
            event.getY(index) + event.rawY - event.y
        }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
