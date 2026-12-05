package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.DragGesture
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.Theme
import kotlin.math.abs
import kotlin.math.sign

/**
 * A row whose [content] a finger drags sideways to uncover an action behind it: dragged right,
 * the left action; dragged left, the right one. The content follows the finger one to one up to
 * the action's width and resists beyond it; on release it settles open or closed on the move
 * spring (see [settle]), and the action comes out of the dark as it is uncovered.
 *
 * A tap on the action runs it and closes the row. A tap on the content of an open row only
 * closes it. [content] keeps its own taps and long presses while the row is closed.
 */
class SwipeRow(
    context: Context,
    theme: Theme,
    clock: FrameClock,
    val content: View,
) : FrameLayout(context) {
    private val left = action(context, theme, clock, Gravity.LEFT)
    private val right = action(context, theme, clock, Gravity.RIGHT)

    /** Where the finger has taken the content, before the resistance past an action's width. */
    private val offset = AnimatedValue(clock, 0f, threshold = 0.5f) { show(it) }

    private val drag = DragGesture(
        DragGesture.Axis.HORIZONTAL, ViewConfiguration.get(context).scaledTouchSlop.toFloat(), offset,
    ) { velocity ->
        offset.animateTo(settle(visible(offset.value), velocity, left.width.toFloat(), right.width.toFloat()), Motion.MOVE, velocity)
    }

    /** The touch began on the content of an open row, so lifting it without a drag closes the row. */
    private var tapCloses = false

    init {
        // The content slides past the row's edges, up to the screen's.
        clipChildren = false
        addView(left, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, Gravity.LEFT))
        addView(right, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT, Gravity.RIGHT))
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        show(0f)
    }

    /** The action behind the left of the row, as a [kind] button named [label]. */
    fun setLeftAction(label: CharSequence, kind: Button.Kind, run: () -> Unit) = left.set(label, kind, run)

    /** The action behind the right of the row, as a [kind] button named [label]. */
    fun setRightAction(label: CharSequence, kind: Button.Kind, run: () -> Unit) = right.set(label, kind, run)

    /** Whether an action is uncovered or being uncovered. */
    val isOpen: Boolean
        get() = offset.target != 0f || offset.value != 0f

    /** Slides the content back over the actions. */
    fun close() = offset.animateTo(0f, Motion.MOVE)

    /** Puts the content back over the actions at once, for a row shown again for something else. */
    fun closeNow() = offset.snapTo(0f)

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            tapCloses = isOpen && onContent(event)
            drag.onTouchEvent(event, this)
            return tapCloses || drag.isDragging
        }
        drag.onTouchEvent(event, this)
        return drag.isDragging
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val dragging = drag.isDragging
        val wanted = drag.onTouchEvent(event, this)
        if (event.actionMasked == MotionEvent.ACTION_UP && tapCloses && !dragging) close()
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) tapCloses = false
        return wanted || tapCloses
    }

    private fun onContent(event: MotionEvent): Boolean {
        val x = event.x - content.left - content.translationX
        val y = event.y - content.top
        return x >= 0 && y >= 0 && x < content.width && y < content.height
    }

    /** How far the content is moved for the finger's [raw] offset: one to one up to an action's width, resisting past it. */
    private fun visible(raw: Float): Float {
        val width = (if (raw > 0) left.width else right.width).toFloat()
        val past = abs(raw) - width
        return if (past <= 0f) raw else sign(raw) * (width + past / OVERSHOOT_RESISTANCE)
    }

    private fun show(raw: Float) {
        val moved = visible(raw)
        content.translationX = moved
        left.reveal(if (left.width > 0) (moved / left.width).coerceIn(0f, 1f) else 0f)
        right.reveal(if (right.width > 0) (-moved / right.width).coerceIn(0f, 1f) else 0f)
    }

    /** One action: a button at one edge, with a gap between it and the content when open. */
    private class Action(
        context: Context,
        private val theme: Theme,
        private val clock: FrameClock,
        private val gravity: Int,
    ) : FrameLayout(context) {
        private var button: Button? = null
        private var run: () -> Unit = {}
        /** Set by the row: closes it before the action runs. */
        var close: () -> Unit = {}

        fun set(label: CharSequence, kind: Button.Kind, run: () -> Unit) {
            this.run = run
            val shown = button
            if (shown != null && shown.kind == kind) {
                shown.text = label
                return
            }
            shown?.let(::removeView)
            val button = Button(context, theme, clock, kind).apply {
                text = label
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                maxWidth = theme.dp(MAX_ACTION_WIDTH)
                setOnClickListener {
                    close()
                    this@Action.run()
                }
            }
            this.button = button
            addView(button, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, gravity or Gravity.CENTER_VERTICAL))
            val gap = theme.dp(Metrics.SPACE_M)
            if (gravity == Gravity.LEFT) setPadding(0, 0, gap, 0) else setPadding(gap, 0, 0, 0)
        }

        /** How far the action is uncovered, from 0 to 1. */
        fun reveal(shown: Float) {
            alpha = shown
            val scale = Motion.REVEAL_SCALE + (1f - Motion.REVEAL_SCALE) * shown
            scaleX = scale
            scaleY = scale
            // A hidden action takes no taps meant for the content.
            visibility = if (shown > 0f) VISIBLE else INVISIBLE
        }
    }

    private fun action(context: Context, theme: Theme, clock: FrameClock, gravity: Int) =
        Action(context, theme, clock, gravity).also { it.close = ::close }

    companion object {
        /** How much harder the content moves past an action's width than under the finger. */
        const val OVERSHOOT_RESISTANCE = 4f

        /** How far ahead, in seconds, the finger's speed carries the content when it decides open or closed. */
        const val PROJECTION_SECONDS = 0.15f

        /** The widest an action's button grows, in dp; a longer label is cut short. */
        const val MAX_ACTION_WIDTH = 180

        /**
         * Where a row whose content was let go [at] pixels moving [velocity] pixels per second
         * settles: open on the side it is moved to, when it would pass half that action's width,
         * [leftWidth] or [rightWidth], soon; otherwise closed.
         */
        fun settle(at: Float, velocity: Float, leftWidth: Float, rightWidth: Float): Float {
            val ahead = at + velocity * PROJECTION_SECONDS
            return when {
                at > 0f && ahead > leftWidth / 2 -> leftWidth
                at < 0f && ahead < -rightWidth / 2 -> -rightWidth
                else -> 0f
            }
        }
    }
}
