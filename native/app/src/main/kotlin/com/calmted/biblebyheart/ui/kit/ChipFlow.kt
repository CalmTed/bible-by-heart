package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.ViewGroup

/**
 * Lays its children out in rows, from the start edge, starting a new row where the next one does
 * not fit, with [gap] pixels between them both ways; a child wider than a row has one of its own.
 * Every choice stays in sight, so any of them is one tap away.
 */
class ChipFlow(context: Context, private val gap: Int) : ViewGroup(context) {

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
        setMeasuredDimension(measured, resolveSize(height + paddingTop + paddingBottom, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        flow(width - paddingLeft - paddingRight) { i, start, top ->
            val child = getChildAt(i)
            val left = if (rtl) width - paddingRight - start - child.measuredWidth else paddingLeft + start
            child.layout(left, paddingTop + top, left + child.measuredWidth, paddingTop + top + child.measuredHeight)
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
