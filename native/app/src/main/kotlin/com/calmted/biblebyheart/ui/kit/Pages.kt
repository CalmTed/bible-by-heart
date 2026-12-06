package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.DragGesture
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Motion
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pages lying side by side, one in sight at a time. A sideways drag anywhere on them moves them
 * under the finger, resisting past the first and the last, and on release they settle on the
 * nearest page, or the next one when the finger flicks, on the move spring. Vertical drags are
 * left to the pages, so a page can scroll.
 *
 * [onMove] hears the position on every frame of a move, in pages: 1.5 is halfway between the
 * second and the third. A page out of sight is not drawn.
 */
class Pages(
    context: Context,
    clock: FrameClock,
    first: Int = 0,
) : FrameLayout(context) {
    private val pages = mutableListOf<View>()

    /** The page the pages rest on, or are settling on. */
    var current: Int = first
        private set

    /** Where the finger has taken the pages, in pixels, before the resistance past either end. */
    private val offset = AnimatedValue(clock, 0f, threshold = 0.5f) { place() }

    private val drag = DragGesture(
        DragGesture.Axis.HORIZONTAL, ViewConfiguration.get(context).scaledTouchSlop.toFloat(), offset,
    ) { velocity -> settle(velocity) }

    var onMove: (position: Float) -> Unit = {}

    /** Where the pages are, in pages. */
    val position: Float
        get() = if (width == 0) current.toFloat() else -visible(offset.value) / width

    fun addPage(page: View) {
        pages += page
        addView(page, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        place()
    }

    /** Moves to the page [index] on the move spring. */
    fun go(index: Int) {
        current = index.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
        offset.animateTo(-current * width.toFloat(), Motion.MOVE)
    }

    private fun settle(velocity: Float) {
        val page = width.toFloat()
        if (page == 0f) return
        val flung = -(offset.value + velocity * FLING_SECONDS) / page
        val from = -offset.value / page
        // A flick goes no further than the pages on either side of where the finger let go.
        current = flung.roundToInt().coerceIn(floor(from).toInt(), ceil(from).toInt()).coerceIn(0, pages.lastIndex)
        offset.animateTo(-current * page, Motion.MOVE, velocity)
    }

    /** Past the first or the last page the pages move a third as far as the finger. */
    private fun visible(raw: Float): Float {
        val end = -pages.lastIndex.coerceAtLeast(0) * width.toFloat()
        return when {
            raw > 0f -> raw / RESISTANCE
            raw < end -> end + (raw - end) / RESISTANCE
            else -> raw
        }
    }

    private fun place() {
        val page = width.toFloat()
        val at = visible(offset.value)
        pages.forEachIndexed { i, view ->
            view.translationX = i * page + at
            view.visibility = if (page == 0f || abs(i * page + at) < page) View.VISIBLE else View.INVISIBLE
        }
        onMove(position)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        offset.snapTo(-current * w.toFloat())
        place()
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean =
        drag.onTouchEvent(event, this).let { drag.isDragging }

    override fun onTouchEvent(event: MotionEvent): Boolean = drag.onTouchEvent(event, this)

    private companion object {
        /** How far ahead a release looks along the finger's speed, in seconds. */
        const val FLING_SECONDS = 0.25f

        const val RESISTANCE = 3f
    }
}
