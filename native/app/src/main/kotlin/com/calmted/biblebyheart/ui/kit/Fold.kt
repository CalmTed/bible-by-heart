package com.calmted.biblebyheart.ui.kit

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.Arrival
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Motion
import kotlin.math.roundToInt

/**
 * A part of a page that opens and closes in its place: it grows from nothing to the height of
 * [content] with [gap] pixels over it, or shrinks away, on the move spring, and what is below
 * follows. Closed, it takes no room and is hidden. Turned back on the way, it bends back.
 *
 * It moves only on a page the person already sees, and with the system's animations on; a page
 * being built shows it open or closed at once, and one coming back moves it once it is at rest.
 */
@SuppressLint("ViewConstructor")
class Fold(context: Context, clock: FrameClock, val content: View, gap: Int = 0, open: Boolean = true) : FrameLayout(context) {
    /** The share of its height it takes. */
    private val share = AnimatedValue(clock, if (open) 1f else 0f, threshold = 0.002f) {
        alpha = it.coerceIn(0f, 1f)
        requestLayout()
    }

    private val arrival = Arrival(clock.nowNanos)

    /** Whether it is open or opening. */
    var isOpen = open
        private set

    init {
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
        alpha = share.value
        visibility = if (open) VISIBLE else GONE
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        arrival.arrived()
    }

    /**
     * Opens or closes it, at once when [still], else after [wait] milliseconds; [onEnd] runs once it
     * is wholly [open]ed or closed.
     */
    fun show(open: Boolean, still: Boolean = false, wait: Long = arrival.waitMs, onEnd: () -> Unit = {}) {
        // Coming back, the page is not laid out yet, though it was seen before.
        val seen = (parent as? View)?.let { it.isAttachedToWindow && (it.isLaidOut || wait > 0L) } == true
        val moves = !still && seen && Entrance.moves
        if (open == isOpen && (moves || !share.isAnimating)) return
        isOpen = open
        // What is closing is out of reach already, for a finger and for TalkBack.
        importantForAccessibility = if (open) IMPORTANT_FOR_ACCESSIBILITY_AUTO else IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        if (open) visibility = VISIBLE
        val target = if (open) 1f else 0f
        val end = {
            if (!open) visibility = GONE
            onEnd()
        }
        if (moves) {
            val go = { if (isOpen == open) share.animateTo(target, Motion.MOVE, onEnd = end) }
            if (wait == 0L) go() else postDelayed(go, wait)
        } else {
            share.snapTo(target)
            end()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (share.value != 1f) setMeasuredDimension(measuredWidth, (measuredHeight * share.value).roundToInt().coerceAtLeast(0))
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = !isOpen

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = !isOpen
}
