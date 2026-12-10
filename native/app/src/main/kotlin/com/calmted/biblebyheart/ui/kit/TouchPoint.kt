package com.calmted.biblebyheart.ui.kit

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View

/**
 * Where the finger last touched a view, so what its click starts can start there. A click with
 * no finger (a keyboard, TalkBack) starts in the view's middle.
 */
class TouchPoint {
    private var x = Float.NaN
    private var y = Float.NaN

    /**
     * Takes in one touch event's action and position, in the pixels of a view of [width] by
     * [height]. A finger lifted outside the view clicks nothing, so its touch is forgotten.
     */
    fun record(action: Int, x: Float, y: Float, width: Int, height: Int) {
        val inside = x in 0f..width.toFloat() && y in 0f..height.toFloat()
        when {
            action == MotionEvent.ACTION_CANCEL -> forget()
            action == MotionEvent.ACTION_UP && !inside -> forget()
            action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP -> {
                this.x = x
                this.y = y
            }
        }
    }

    /** The point to start from on a view of [width] by [height]; once taken, the touch is forgotten. */
    fun take(width: Int, height: Int): Pair<Float, Float> {
        val point = if (x.isNaN()) Pair(width / 2f, height / 2f) else Pair(x, y)
        forget()
        return point
    }

    private fun forget() {
        x = Float.NaN
        y = Float.NaN
    }

    companion object {
        /**
         * Follows the touches on [view]. The listener only watches and never consumes an event,
         * so the view still presses, clicks and announces itself as before.
         */
        @SuppressLint("ClickableViewAccessibility")
        fun of(view: View): TouchPoint {
            val point = TouchPoint()
            view.setOnTouchListener { _, event ->
                point.record(event.actionMasked, event.x, event.y, view.width, view.height)
                false
            }
            return point
        }
    }
}
