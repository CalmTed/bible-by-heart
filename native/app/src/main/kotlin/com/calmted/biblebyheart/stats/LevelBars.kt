package com.calmted.biblebyheart.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.ui.kit.Entrance
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import com.calmted.biblebyheart.ui.theme.blend

/**
 * Where the passages stand: a row per level, the top level first, each with a bar as long as its
 * share of the verses of the fullest level and "8 · 34 verses" at the end. The top level's bar is
 * in the full gradient, the lower ones paler the lower they are. A level with no passage has only
 * its empty track.
 *
 * The bars are drawn empty until [grow] or [settle].
 */
class LevelBars(context: Context, private val theme: Theme, clock: FrameClock) : View(context) {
    private val p = theme.palette
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = textPaint(TextStyle.Font.SANS_MEDIUM, p.textSecond)
    private val topLabelPaint = textPaint(TextStyle.Font.SANS_BOLD, p.text)
    private val countPaint = textPaint(TextStyle.Font.SANS, p.textSecond)
    private val topCountPaint = textPaint(TextStyle.Font.SANS_MEDIUM, p.text)
    private val track = RectF()
    private val bar = RectF()

    private var rows: List<Row> = emptyList()
    private var gradient: Shader? = null
    private var gradientLeft = 0f
    private var gradientRight = 0f

    private class Row(val level: PassageLevel, val label: String, val count: String, val verses: Int)

    /** How far the bars have grown, 0 to 1; each bar starts a little after the one above it. */
    private var shown = 1f
    private val growth = AnimatedValue(clock, 1f, GROWTH_THRESHOLD) {
        shown = it
        invalidate()
    }

    /** Runs with the level of the row a tap lands on; a tap outside the rows does nothing. */
    var onLevelTap: ((PassageLevel) -> Unit)? = null

    /** The level the press under way started on, for the click that ends it. */
    private var pressed: PassageLevel? = null

    init {
        isClickable = true
        setOnClickListener { pressed?.let { onLevelTap?.invoke(it) } }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) pressed = levelAt(event.y)
        return super.onTouchEvent(event)
    }

    /** The level of the row at [y], null above the rows and below them. */
    private fun levelAt(y: Float): PassageLevel? {
        if (y < 0f) return null
        return rows.getOrNull((y / theme.dp(ROW.toFloat())).toInt())?.level
    }

    /** Shows [byLevel]. */
    fun show(byLevel: Map<PassageLevel, PassageCount>) {
        rows = PassageLevel.entries.reversed().map { level ->
            val count = byLevel[level] ?: PassageCount(0, 0)
            Row(
                level,
                resources.getString(R.string.stats_level, level.number),
                resources.getString(R.string.stats_level_count, count.passages, resources.getQuantityString(R.plurals.home_week_verses, count.verses, count.verses)),
                count.verses,
            )
        }
        contentDescription = rows.joinToString(", ") { "${it.label}: ${it.count}" }
        invalidate()
    }

    /** Lets the bars grow out from the left one after another. */
    fun grow() = growth.animateTo(1f, Motion.GENTLE)

    /** Shows the bars with no length until [grow] or [settle]. */
    fun clear() = growth.snapTo(0f)

    /** Shows the bars at full length at once. */
    fun settle() = growth.snapTo(1f)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), theme.dp(ROW * PassageLevel.entries.size))

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        if (growth.isAnimating) settle()
    }

    override fun onDraw(canvas: Canvas) {
        if (rows.isEmpty()) return
        val row = theme.dp(ROW.toFloat())
        val gap = theme.dp(GAP)
        val labelWidth = rows.maxOf { topLabelPaint.measureText(it.label) } + gap
        val countWidth = rows.maxOf { topCountPaint.measureText(it.count) } + gap
        val barMax = width - labelWidth - countWidth
        if (barMax <= 0f) return
        val most = rows.maxOf { it.verses }
        val half = theme.dp(BAR_HALF)
        val textLift = theme.dp(TEXT_LIFT)
        rows.forEachIndexed { i, entry ->
            val top = entry.level == PassageLevel.FIVE
            val cy = row * i + row / 2
            canvas.drawText(entry.label, 0f, cy + textLift, if (top) topLabelPaint else labelPaint)
            val count = if (top) topCountPaint else countPaint
            count.textAlign = Paint.Align.RIGHT
            canvas.drawText(entry.count, width.toFloat(), cy + textLift, count)

            track.set(labelWidth, cy - half, labelWidth + barMax, cy + half)
            fill.shader = null
            fill.color = p.background
            canvas.drawRoundRect(track, half, half, fill)
            if (entry.verses == 0 || most == 0) return@forEachIndexed
            val own = Entrance.grown(shown, i, rows.size)
            val length = maxOf(half * 2, barMax * entry.verses / most) * own
            if (length <= 0f) return@forEachIndexed
            bar.set(labelWidth, track.top, labelWidth + length, track.bottom)
            if (top) {
                fill.shader = topShader(labelWidth, labelWidth + maxOf(half * 2, barMax * entry.verses / most))
            } else {
                fill.color = blend(p.emptyMark, p.gradientTop, PALEST + PALER_STEP * entry.level.number)
            }
            canvas.drawRoundRect(bar, half, half, fill)
        }
        fill.shader = null
    }

    /** The top level's gradient across its whole bar, so the bar shows more of it as it grows. */
    private fun topShader(left: Float, right: Float): Shader {
        val made = gradient
        if (made != null && gradientLeft == left && gradientRight == right) return made
        gradientLeft = left
        gradientRight = right
        return LinearGradient(left, 0f, right, 0f, p.gradientTop, p.gradientBottom, Shader.TileMode.CLAMP).also { gradient = it }
    }

    private fun textPaint(font: TextStyle.Font, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = theme.typeface(font)
        textSize = theme.dp(TEXT_SIZE)
        this.color = color
    }

    private companion object {
        /** A level's row height, in dp. */
        const val ROW = 40
        const val BAR_HALF = 9f
        const val GAP = 10f
        const val TEXT_SIZE = 13f
        const val TEXT_LIFT = 5f
        const val GROWTH_THRESHOLD = 0.002f

        /** How far a level's bar is from the empty-mark gray to the gradient's top: level 1 is the palest. */
        const val PALEST = 0.25f
        const val PALER_STEP = 0.15f
    }
}
