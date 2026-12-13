package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.view.MotionEvent
import android.widget.FrameLayout
import com.calmted.biblebyheart.ui.motion.SideTurn

/**
 * A screen's frame where a sideways drag anywhere turns between items through [turn], while its
 * children still scroll up and down and take taps until the drag starts.
 */
class TurnFrame(context: Context) : FrameLayout(context) {
    var turn: SideTurn? = null

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        val turn = turn ?: return false
        turn.onTouchEvent(event, this)
        return turn.isDragging
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = turn?.onTouchEvent(event, this) ?: false
}
