package com.calmted.biblebyheart.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.AnimatedValue
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Motion
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The seven days of the Monday-to-Sunday week that holds the day shown, each with its weekday's
 * narrow name above its number. A trained day is filled in the accent, the day shown is ringed (the
 * ring slides to another day of the week), and a tap on a trained day calls [onTap] with it. A day not trained does nothing on a tap, as a
 * swipe passes it by: there is nothing to show for it.
 */
class WeekStrip(
    context: Context,
    private val theme: () -> Theme,
    clock: FrameClock,
    private val onTap: (LocalDate) -> Unit,
) : LinearLayout(context) {
    /** The Monday of the week laid out, and its trained days; null before the first. */
    private var week: Pair<LocalDate, Set<LocalDate>>? = null

    /** Where the ring is, in days from Monday. */
    private val ringAt = AnimatedValue(clock, 0f, threshold = 0.005f) { invalidate() }

    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = theme().dp(RING).toFloat()
        color = theme().palette.text
    }

    init {
        orientation = LinearLayout.HORIZONTAL
    }

    /** Lays out the week holding [shown], trained days in [trained]; in the week already there only the ring moves. */
    fun show(shown: LocalDate, trained: Set<LocalDate>) {
        val monday = mondayOf(shown)
        if (week != monday to trained) {
            if (week?.first != monday) ringAt.snapTo(shown.dayOfWeek.value - 1f)
            week = monday to trained
            val theme = theme()
            removeAllViews()
            for (offset in 0L..6L) {
                val day = monday.plusDays(offset)
                addView(cell(theme, day, trained = day in trained), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            }
        }
        ringTo(shown)
    }

    /** Slides the ring to [day] when it is in the week laid out. */
    fun ringTo(day: LocalDate) {
        if (week?.first != mondayOf(day)) return
        val at = day.dayOfWeek.value - 1
        for (index in 0 until childCount) getChildAt(index).isSelected = index == at
        if (ringAt.target != at.toFloat()) ringAt.animateTo(at.toFloat(), Motion.MOVE)
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        val cell = getChildAt(0) as? LinearLayout ?: return
        val circle = cell.getChildAt(1) ?: return
        val x = width / 7f * (ringAt.value + 0.5f)
        val y = cell.top + (circle.top + circle.bottom) / 2f
        canvas.drawCircle(x, y, (circle.width - ring.strokeWidth) / 2f, ring)
    }

    private fun cell(theme: Theme, day: LocalDate, trained: Boolean): View {
        val p = theme.palette
        val locale = resources.configuration.locales[0]
        val number = Label(context, theme, TextStyle.BODY_STRONG, if (trained) p.background else p.textSecond).apply {
            gravity = Gravity.CENTER
            text = day.dayOfMonth.toString()
            background = circle(theme, trained)
        }
        val name = Label(context, theme, TextStyle.CAPTION, p.textSecond).apply {
            gravity = Gravity.CENTER
            text = day.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, locale)
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            contentDescription = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
            if (trained) setOnClickListener { onTap(day) }
            addView(name)
            addView(number, LinearLayout.LayoutParams(theme.dp(CIRCLE), theme.dp(CIRCLE)).apply {
                topMargin = theme.dp(Metrics.SPACE_XS)
            })
        }
    }

    private fun circle(theme: Theme, trained: Boolean): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(if (trained) theme.palette.accent else Color.TRANSPARENT)
    }

    companion object {
        /** The Monday of the week that holds [day]. */
        fun mondayOf(day: LocalDate): LocalDate = day.minusDays(day.dayOfWeek.value - 1L)

        /** The diameter of a day's circle, in dp. */
        private const val CIRCLE = 36

        /** The width of the ring around the day shown, in dp. */
        private const val RING = 2
    }
}
