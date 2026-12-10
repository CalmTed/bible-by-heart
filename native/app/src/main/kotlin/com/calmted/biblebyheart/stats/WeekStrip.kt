package com.calmted.biblebyheart.stats

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The seven days of the Monday-to-Sunday week that holds the day shown, each with its weekday's
 * narrow name above its number. A trained day is filled in the accent, the day shown is ringed,
 * and a tap on a trained day calls [onTap] with it. A day not trained does nothing on a tap, as a
 * swipe passes it by: there is nothing to show for it.
 */
class WeekStrip(
    context: Context,
    private val theme: () -> Theme,
    private val onTap: (LocalDate) -> Unit,
) : LinearLayout(context) {
    init {
        orientation = LinearLayout.HORIZONTAL
    }

    /** Lays out the week holding [shown], trained days in [trained]. */
    fun show(shown: LocalDate, trained: Set<LocalDate>) {
        val theme = theme()
        removeAllViews()
        val monday = shown.minusDays(shown.dayOfWeek.value - 1L)
        for (offset in 0L..6L) {
            val day = monday.plusDays(offset)
            addView(
                cell(theme, day, trained = day in trained, shown = day == shown),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
        }
    }

    private fun cell(theme: Theme, day: LocalDate, trained: Boolean, shown: Boolean): View {
        val p = theme.palette
        val locale = resources.configuration.locales[0]
        val number = Label(context, theme, TextStyle.BODY_STRONG, if (trained) p.background else p.textSecond).apply {
            gravity = Gravity.CENTER
            text = day.dayOfMonth.toString()
            background = circle(theme, trained = trained, shown = shown)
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

    private fun circle(theme: Theme, trained: Boolean, shown: Boolean): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(if (trained) theme.palette.accent else Color.TRANSPARENT)
        if (shown) setStroke(theme.dp(RING), theme.palette.text)
    }

    private companion object {
        /** The diameter of a day's circle, in dp. */
        const val CIRCLE = 36

        /** The width of the ring around the day shown, in dp. */
        const val RING = 2
    }
}
