package com.calmted.biblebyheart.ui.kit

import android.content.Context
import android.graphics.Canvas
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.DragGesture
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.blend
import com.calmted.biblebyheart.ui.theme.Theme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A run of side-by-side [names] in a pill, one gradient plate lying under the run from [from] to
 * [to]. Either end of the plate follows a finger that drags it, the other end staying at least
 * one name away, and settles on the nearest name; the run it makes goes to [onDrag]. A tap on a
 * name goes to [onTap]. The owner decides the run and hands it back with [show].
 */
class RangeSwitch(
    context: Context,
    private val theme: Theme,
    clock: FrameClock,
    names: List<CharSequence>,
    private val onTap: (index: Int) -> Unit,
    private val onDrag: (from: Int, to: Int) -> Unit,
) : FrameLayout(context) {
    var from = 0
        private set
    var to = names.size - 1
        private set

    private val plate = theme.gradient(Metrics.CORNER_PILL)

    /** The plate's left and right edges, in pixels. */
    private val start = AnimatedValue(clock, 0f, EDGE_THRESHOLD) { invalidateEdges() }
    private val end = AnimatedValue(clock, 0f, EDGE_THRESHOLD) { invalidateEdges() }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val startDrag = DragGesture(DragGesture.Axis.HORIZONTAL, touchSlop, start) { settle(start, it) }
    private val endDrag = DragGesture(DragGesture.Axis.HORIZONTAL, touchSlop, end) { settle(end, it) }

    /** The gesture the current touch feeds, picked by the end nearer the finger; null between touches. */
    private var touched: DragGesture? = null

    /** The end a finger drags, or the last one dragged: the other end keeps clear of it. */
    private var moving: AnimatedValue = end
    private var downX = 0f
    private var downY = 0f

    /** The finger lifts where it touched: a tap, even on an edge it caught while it moved. */
    private var tapLift = false

    private val labels: List<Label> = names.mapIndexed { i, name ->
        Label(context, theme, TextStyle.BODY_STRONG, theme.palette.textSecond).apply {
            text = name
            gravity = Gravity.CENTER
            accessibilityDelegate = object : AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = android.widget.CheckBox::class.java.name
                    info.isCheckable = true
                    info.isChecked = i in from..to
                    info.isClickable = true
                    info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
                }

                override fun performAccessibilityAction(host: View, action: Int, args: android.os.Bundle?): Boolean {
                    if (action != AccessibilityNodeInfo.ACTION_CLICK) return super.performAccessibilityAction(host, action, args)
                    onTap(i)
                    return true
                }
            }
        }
    }

    init {
        setWillNotDraw(false)
        background = theme.rounded(theme.palette.surface, Metrics.CORNER_PILL)
        val height = theme.dp(HEIGHT)
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        labels.forEach { row.addView(it, LinearLayout.LayoutParams(0, height, 1f)) }
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, height))
    }

    private val cell: Float
        get() = width.toFloat() / labels.size.coerceAtLeast(1)

    /** Moves the plate to lie under [from] to [to], on a spring once the switch is laid out. */
    fun show(from: Int, to: Int) {
        require(from in 0..to && to < labels.size) { "run $from to $to of ${labels.size}" }
        this.from = from
        this.to = to
        labels.forEach { it.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SELECTED) }
        if (width == 0) return
        start.animateTo(from * cell, Motion.QUICK)
        end.animateTo((to + 1) * cell, Motion.QUICK)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        start.snapTo(from * cell)
        end.snapTo((to + 1) * cell)
        invalidateEdges()
    }

    /**
     * The plate's edges as drawn: inside the pill, one name wide at least, the end not being
     * dragged giving way to the one that is.
     */
    private fun edges(): Pair<Float, Float> {
        val w = width.toFloat()
        return if (moving === start) {
            val right = end.value.coerceIn(cell, w)
            start.value.coerceIn(0f, right - cell) to right
        } else {
            val left = start.value.coerceIn(0f, w - cell)
            left to end.value.coerceIn(left + cell, w)
        }
    }

    private fun invalidateEdges() {
        if (width == 0) return
        val (left, right) = edges()
        val p = theme.palette
        labels.forEachIndexed { i, label ->
            val covered = ((minOf(right, (i + 1) * cell) - maxOf(left, i * cell)) / cell).coerceIn(0f, 1f)
            label.setTextColor(blend(p.textSecond, p.onAccent, covered))
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0) return
        val (left, right) = edges()
        plate.setBounds(left.roundToInt(), 0, right.roundToInt(), height)
        plate.draw(canvas)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = event.x
            downY = event.y
            val (left, right) = edges()
            val nearStart = abs(event.x - left) < abs(event.x - right)
            moving = if (nearStart) start else end
            touched = if (nearStart) startDrag else endDrag
        }
        val gesture = touched ?: return false
        tapLift = event.actionMasked == MotionEvent.ACTION_UP &&
            abs(event.x - downX) < touchSlop && abs(event.y - downY) < touchSlop
        gesture.onTouchEvent(event, this)
        when (event.actionMasked) {
            MotionEvent.ACTION_UP -> {
                touched = null
                if (tapLift && event.x in 0f..width.toFloat()) {
                    onTap((event.x / cell).toInt().coerceIn(0, labels.size - 1))
                }
                tapLift = false
            }
            MotionEvent.ACTION_CANCEL -> touched = null
        }
        return true
    }

    /**
     * Settles the plate's ends on the names nearest to where [dragged] left them, and reports the
     * run. A tap that caught a moving edge puts it back on its way to the current run instead.
     */
    private fun settle(dragged: AnimatedValue, velocity: Float) {
        val (left, right) = edges()
        if (tapLift) {
            dragged.snapTo(if (dragged === start) left else right)
            show(from, to)
            return
        }
        val last = labels.size - 1
        val newFrom = (left / cell).roundToInt().coerceIn(0, last)
        val newTo = ((right / cell).roundToInt() - 1).coerceIn(newFrom, last)
        dragged.snapTo(if (dragged === start) left else right)
        from = newFrom
        to = newTo
        start.animateTo(newFrom * cell, Motion.QUICK, if (dragged === start) velocity else 0f)
        end.animateTo((newTo + 1) * cell, Motion.QUICK, if (dragged === end) velocity else 0f)
        onDrag(newFrom, newTo)
    }

    private companion object {
        const val HEIGHT = 44

        /** Half a pixel: the smallest move of an edge worth drawing. */
        const val EDGE_THRESHOLD = 0.5f
    }
}
