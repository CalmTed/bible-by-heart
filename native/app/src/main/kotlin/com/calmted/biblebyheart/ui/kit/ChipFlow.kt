package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.Point
import android.view.View
import android.view.ViewGroup
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Motion
import kotlin.math.roundToInt

/**
 * Lays its children out in rows, from the start edge, starting a new row where the next one does
 * not fit, with [gap] pixels between them both ways; a child wider than a row has one of its own.
 * Every choice stays in sight, so any of them is one tap away.
 *
 * With a [clock] a child that goes frees its place smoothly: the others glide to their new places and
 * the rows' height follows, on the move spring; one that goes on the way bends them on.
 */
class ChipFlow(context: Context, private val gap: Int, private val clock: FrameClock? = null) : ViewGroup(context) {
    /** How far a child is from its place while it glides there. */
    private class Glide(val x: AnimatedValue, val y: AnimatedValue)

    /** Where each child in sight has its place, and the width that was laid out in. */
    private val places = HashMap<View, Point>()
    private var placedWidth = -1
    private val glides = HashMap<View, Glide>()

    /** The height taken on its way to the rows' own; null until the first measure. */
    private var tall: AnimatedValue? = null

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val unbounded = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED
        val inner = if (unbounded) Int.MAX_VALUE / 2 else (width - paddingLeft - paddingRight).coerceAtLeast(0)
        val childWidth = if (unbounded) MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        else MeasureSpec.makeMeasureSpec(inner, MeasureSpec.AT_MOST)
        val childHeight = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility != GONE) child.measure(childWidth, childHeight)
        }
        var used = 0
        val height = flow(inner) { i, start, _ -> used = maxOf(used, start + getChildAt(i).measuredWidth) }
        val measured = if (unbounded) used + paddingLeft + paddingRight else width
        val full = height + paddingTop + paddingBottom
        setMeasuredDimension(measured, resolveSize(if (clock == null) full else heightOnTheWay(clock, full, measured), heightMeasureSpec))
    }

    /** Whether a change is seen, laid out in the same [width] as before. */
    private fun glidesAt(width: Int) = isLaidOut && width == placedWidth && Entrance.moves

    private fun heightOnTheWay(clock: FrameClock, full: Int, width: Int): Int {
        val shown = tall
        if (shown == null || !glidesAt(width)) {
            shown?.stop()
            tall = AnimatedValue(clock, full.toFloat(), threshold = 0.5f) { requestLayout() }
            return full
        }
        if (shown.target != full.toFloat()) shown.animateTo(full.toFloat(), Motion.MOVE)
        return shown.value.roundToInt().coerceAtLeast(0)
    }

    /** Starts [child], given another place, from where it stood: [dx] and [dy] pixels from there. */
    private fun glide(clock: FrameClock, child: View, dx: Int, dy: Int) {
        val glide = glides.getOrPut(child) {
            Glide(
                AnimatedValue(clock, 0f, threshold = 0.5f) { child.translationX = it },
                AnimatedValue(clock, 0f, threshold = 0.5f) { child.translationY = it },
            )
        }
        for ((value, moved) in listOf(glide.x to dx, glide.y to dy)) {
            val speed = value.velocity
            value.snapTo(value.value + moved)
            value.animateTo(0f, Motion.MOVE, speed)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val glides = glidesAt(width)
        placedWidth = width
        if (clock != null) places.keys.retainAll { it.parent === this && it.visibility != GONE }
        flow(width - paddingLeft - paddingRight) { i, start, top ->
            val child = getChildAt(i)
            val left = if (rtl) width - paddingRight - start - child.measuredWidth else paddingLeft + start
            child.layout(left, paddingTop + top, left + child.measuredWidth, paddingTop + top + child.measuredHeight)
            if (clock != null) {
                val place = Point(left, paddingTop + top)
                val was = places.put(child, place)
                if (glides && was != null && was != place) glide(clock, child, was.x - place.x, was.y - place.y)
            }
        }
    }

    /**
     * Walks the measured children in rows of [inner] pixels, handing [place] each one's index,
     * its distance from the start edge and from the top. Returns the height of all the rows.
     */
    private inline fun flow(inner: Int, place: (index: Int, start: Int, top: Int) -> Unit): Int {
        var start = 0
        var top = 0
        var rowHeight = 0
        var empty = true
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE) continue
            if (!empty && start + gap + child.measuredWidth > inner) {
                top += rowHeight + gap
                start = 0
                rowHeight = 0
                empty = true
            }
            if (!empty) start += gap
            place(i, start, top)
            start += child.measuredWidth
            rowHeight = maxOf(rowHeight, child.measuredHeight)
            empty = false
        }
        return top + rowHeight
    }
}
