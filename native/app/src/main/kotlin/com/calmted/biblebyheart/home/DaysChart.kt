package com.calmted.biblebyheart.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.stats.DayTotal
import com.calmted.biblebyheart.stats.Heatmap
import com.calmted.biblebyheart.stats.HeatmapLabels
import com.calmted.biblebyheart.ui.kit.Entrance
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import com.calmted.biblebyheart.ui.theme.blend
import java.time.format.TextStyle as DayNameStyle
import java.util.Locale

/**
 * The days trained on home, in the form that fits how much the person trains (see [DaysForm] and
 * [DaysLayout]). A week's bar has its number at the top inside it and the day's short name under
 * it, today's in bold; a heatmap's day has the shade it has on the stats screen.
 *
 * A tap or a long press on a trained day runs [openDay] with that day, the long one with its tick
 * when haptics are on (see [show]); a day with nothing trained does not answer.
 *
 * Each time home opens the days grow in, one after another (see [growIn]). When the form changes,
 * every day moves from its old place and shape into its new one on the move spring, once, after
 * the days have grown in.
 */
class DaysChart(
    context: Context,
    private val theme: Theme,
    clock: FrameClock,
    private val openDay: (DayTotal) -> Unit,
) : View(context) {
    private val p = theme.palette
    private var layout: DaysLayout? = null
    private var shown: HomeDays? = null

    /** The days in another form that show once the present ones have grown in. */
    private var waiting: HomeDays? = null

    /** The days in the form before this one, while the form changes. */
    private var before: HomeDays? = null
    private var layoutBefore: DaysLayout? = null

    /** How far the days have grown in, from nothing or an empty day's height (0) to their own (1). */
    private val growth = AnimatedValue(clock, 1f, threshold = 0.001f) { invalidate() }

    /** How far the days are from the form before (0) to this one (1). */
    private val change = AnimatedValue(clock, 1f, threshold = 0.001f) { invalidate() }

    /** Where the last touch went down; a press opens the day there. */
    private var downX = Float.NaN
    private var downY = Float.NaN

    private val locale: Locale = resources.configuration.locales[0]
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labels = HeatmapLabels(theme, locale)
    private val numberPaint = textPaint()
    private val todayNumberPaint = textPaint(bold = true)
    private val namePaint = textPaint()
    private val todayNamePaint = textPaint(bold = true)

    init {
        setOnClickListener { openPressed() }
        setOnLongClickListener { openPressed() }
    }

    /** Shows [days]; a long press ticks only when [haptics]. */
    fun show(days: HomeDays, haptics: Boolean) {
        isHapticFeedbackEnabled = haptics
        val old = shown
        waiting = null
        when {
            days == old -> return
            old == null -> {
                put(days)
                if (growth.value < 1f) grow()
            }
            old.form == days.form || !Entrance.moves -> put(days)
            growth.isAnimating -> waiting = days
            else -> changeTo(days)
        }
    }

    /** Lets the days grow in one after another (see [DaysLayout.grown]), once there are any to show. */
    fun growIn() {
        if (change.isAnimating) return
        growth.snapTo(0f)
        if (shown != null) grow()
    }

    private fun grow() = growth.animateTo(1f, Motion.GENTLE) { waiting?.let(::changeTo) }

    /** Shows [days], whose form is another one, with every day moving to its new place. */
    private fun changeTo(days: HomeDays) {
        waiting = null
        before = shown
        put(days)
        change.snapTo(0f)
        change.animateTo(1f, Motion.MOVE) {
            before = null
            layoutBefore = null
        }
    }

    private fun put(days: HomeDays) {
        val anotherForm = days.form != shown?.form
        shown = days
        contentDescription = describe(days)
        layOut()
        // The room a form needs decides how big home's picture is.
        if (anotherForm) requestLayout()
        invalidate()
    }

    /** The week's trained days with what was trained; a heatmap, whose days are many, is only named. */
    private fun describe(days: HomeDays): String {
        val trained = if (days.form == DaysForm.WEEK) days.days.filter { it.trained } else emptyList()
        return trained.joinToString(", ") { day ->
            resources.getString(
                R.string.home_week_day, day.date.dayOfWeek.getDisplayName(DayNameStyle.FULL_STANDALONE, locale), day.total,
            )
        }.ifEmpty { resources.getString(R.string.home_days) }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = event.x
            downY = event.y
        }
        return super.onTouchEvent(event)
    }

    /**
     * Opens the trained day under the last touch; false, and no tick, when there is none. A press
     * without a touch, as TalkBack makes it, means no day.
     */
    private fun openPressed(): Boolean {
        val day = layout?.dayAt(downX, downY)
        downX = Float.NaN
        if (day == null) return false
        openDay(day)
        return true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layOut()
    }

    private fun layOut() {
        layout = shown?.let(::layoutOf)
        layoutBefore = before?.let(::layoutOf)
    }

    private fun layoutOf(days: HomeDays) =
        DaysLayout(days, width.toFloat(), height.toFloat(), namePaint.textHeight(), numberPaint.textHeight(), theme.dp(1f))

    /** The least height, in pixels, that shows the present form well. */
    val leastHeight: Int get() = layout?.leastHeight?.toInt() ?: 0

    /** A day as it is drawn: its place, corners, colors, and how much of it is seen. */
    private class Mark(val box: DayBox, val radius: Float, val top: Int, val bottom: Int, val alpha: Float = 1f)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val layout = layout ?: return
        val days = shown ?: return
        val old = before
        val oldLayout = layoutBefore
        if (old == null || oldLayout == null) {
            val marks = marks(days, layout, growth.value)
            for (mark in marks) draw(canvas, mark)
            drawWords(canvas, days, layout, marks, 1f)
            return
        }
        val t = change.value
        val seen = t.coerceIn(0f, 1f)
        val from = marks(old, oldLayout, 1f)
        val to = marks(days, layout, 1f)
        val fromByDate = from.associateBy { it.box.day.date }
        val toDates = to.mapTo(HashSet()) { it.box.day.date }
        for (mark in from) if (mark.box.day.date !in toDates) draw(canvas, sized(mark, 1 - t, 1 - seen))
        for (mark in to) {
            val start = fromByDate[mark.box.day.date]
            draw(canvas, if (start == null) sized(mark, t, seen) else between(start, mark, t, seen))
        }
        drawWords(canvas, old, oldLayout, from, 1 - seen)
        drawWords(canvas, days, layout, to, seen)
    }

    private fun marks(days: HomeDays, layout: DaysLayout, grown: Float): List<Mark> {
        val most = days.days.maxOfOrNull { it.total } ?: 0
        return layout.boxes.indices.map { i ->
            val box = layout.grown(i, grown)
            if (days.form == DaysForm.WEEK) {
                val empty = box.day.total == 0
                Mark(
                    box, minOf((box.right - box.left) / 2, theme.dp(BAR_CORNER)),
                    if (empty) p.emptyMark else p.gradientTop, if (empty) p.emptyMark else p.gradientBottom,
                )
            } else {
                val color = Heatmap.color(p, Heatmap.tone(box.day.total, most))
                Mark(box, minOf(box.right - box.left, box.bottom - box.top) / 2 * Heatmap.CELL_ROUND, color, color)
            }
        }
    }

    private fun sized(mark: Mark, scale: Float, alpha: Float): Mark {
        val size = maxOf(scale, 0f)
        return Mark(DaysLayout.scaled(mark.box, size), mark.radius * size, mark.top, mark.bottom, alpha)
    }

    private fun between(from: Mark, to: Mark, t: Float, seen: Float) = Mark(
        DaysLayout.between(from.box, to.box, t), from.radius + (to.radius - from.radius) * seen,
        blend(from.top, to.top, seen), blend(from.bottom, to.bottom, seen),
    )

    private fun draw(canvas: Canvas, mark: Mark) {
        val box = mark.box
        if (box.right <= box.left || box.bottom <= box.top) return
        fill.color = mark.top
        fill.shader = if (mark.top == mark.bottom) null else LinearGradient(0f, box.top, 0f, box.bottom, mark.top, mark.bottom, Shader.TileMode.CLAMP)
        fill.alpha = (OPAQUE * mark.alpha).toInt()
        canvas.drawRoundRect(box.left, box.top, box.right, box.bottom, mark.radius, mark.radius, fill)
    }

    /** The numbers in the bars and the names of the days or the months, [seen] of the way visible. */
    private fun drawWords(canvas: Canvas, days: HomeDays, layout: DaysLayout, marks: List<Mark>, seen: Float) {
        val alpha = (OPAQUE * seen).toInt()
        if (alpha <= 0 || marks.isEmpty()) return
        if (days.form == DaysForm.MONTHS) {
            labels.draw(canvas, days.today, days.form.weeks, layout.left, layout.top, layout.step, width.toFloat(), alpha)
            return
        }
        if (days.form == DaysForm.WEEK) {
            for (box in marks.map { it.box }) {
                val paint = if (box.day.date == days.today) todayNumberPaint else numberPaint
                paint.color = if (box.day.total == 0) p.textSecond else p.onAccent
                paint.alpha = alpha
                val baseline = box.top + theme.dp(DaysLayout.NUMBER_PAD) - paint.fontMetrics.ascent
                canvas.drawText(DaysLayout.number(box.day.total), (box.left + box.right) / 2, baseline, paint)
            }
        }
        val baseline = height - namePaint.fontMetrics.descent
        for ((i, day) in days.days.takeLast(DAYS).withIndex()) {
            val today = day.date == days.today
            val paint = if (today) todayNamePaint else namePaint
            paint.color = if (today) p.text else p.textSecond
            paint.alpha = alpha
            val name = day.date.dayOfWeek.getDisplayName(DayNameStyle.SHORT_STANDALONE, locale).uppercase(locale)
            canvas.drawText(name, layout.left + (i + 0.5f) * layout.step, baseline, paint)
        }
    }

    private fun textPaint(bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        val style = TextStyle.CAPTION
        typeface = theme.typeface(if (bold) TextStyle.Font.SANS_BOLD else style.font)
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, theme.textSp(style), resources.displayMetrics)
        textAlign = Paint.Align.CENTER
    }

    private fun Paint.textHeight(): Float = fontMetrics.let { it.descent - it.ascent }

    private companion object {
        const val DAYS = 7
        const val BAR_CORNER = 10f
        const val OPAQUE = 255
    }
}
