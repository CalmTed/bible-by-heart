package com.calmted.biblebyheart.address

import android.content.Context
import android.view.ViewGroup

/**
 * The address picker's round cells, as large as they can be while all of them fit in the grid's
 * width and height, so a book's every verse is in sight without scrolling. A cell is never larger
 * than [maxCell] pixels; the rows are spread across the width and stacked from the top.
 */
class PickerGrid(context: Context, private val maxCell: Int) : ViewGroup(context) {
    private var side = maxCell
    private var columns = 1

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            Int.MAX_VALUE
        } else {
            MeasureSpec.getSize(heightMeasureSpec)
        }
        side = cellSide(childCount, width, height, maxCell)
        columns = (width / side.coerceAtLeast(1)).coerceAtLeast(1)
        val spec = MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY)
        for (i in 0 until childCount) getChildAt(i).measure(spec, spec)
        val rows = (childCount + columns - 1) / columns
        setMeasuredDimension(width, if (height == Int.MAX_VALUE) rows * side else height)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val gap = (width - columns * side) / columns
        for (i in 0 until childCount) {
            val x = (i % columns) * (side + gap) + gap / 2
            val y = (i / columns) * side
            getChildAt(i).layout(x, y, x + side, y + side)
        }
    }

    companion object {
        /**
         * The side of the largest square cells of which [count] fit in [width] by [height], at
         * most [maxCell]: every column count is tried, so a tall area takes few columns and a wide
         * one many.
         */
        fun cellSide(count: Int, width: Int, height: Int, maxCell: Int): Int {
            if (count == 0) return maxCell
            return (1..count).maxOf { columns ->
                val rows = (count + columns - 1) / columns
                minOf(width / columns, height / rows, maxCell)
            }.coerceAtLeast(1)
        }
    }
}
