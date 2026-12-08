package com.calmted.biblebyheart.reminders

import android.content.Context
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Button
import com.calmted.biblebyheart.ui.kit.Chip
import com.calmted.biblebyheart.ui.kit.ChipFlow
import com.calmted.biblebyheart.ui.kit.Dialog
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.motion.FrameClock
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalTime

/**
 * The time a reminder comes at, set by hand: the hour in 24-hour time, 00 to 23, and the minute in
 * steps of five, each one a tap on a chip. Done runs [onChoose] with the time and closes the dialog.
 */
class ReminderTimeDialog(
    context: Context,
    private val theme: Theme,
    clock: FrameClock,
    at: LocalTime,
    private val onChoose: (LocalTime) -> Unit,
) : Dialog(context, theme, clock, R.string.settings_reminder_time) {
    private var hour = at.hour
    private var minute = at.minute
    private val hourChips = mutableListOf<Chip>()
    private val minuteChips = mutableListOf<Chip>()

    init {
        val edge = theme.dp(Metrics.SCREEN_EDGE)
        val gap = theme.dp(Metrics.SPACE_S)
        (0..23).forEach { h ->
            hourChips += chip(context, clock, "%02d".format(h)) {
                hour = h
                paint()
            }
        }
        (0 until 60 step MINUTE_STEP).forEach { m ->
            minuteChips += chip(context, clock, "%02d".format(m)) {
                minute = m
                paint()
            }
        }
        paint()

        card.addView(section(context, R.string.settings_time_hour, edge, top = 0))
        card.addView(flow(context, gap, hourChips), margins(edge, Metrics.SPACE_S))
        card.addView(section(context, R.string.settings_time_minute, edge, top = Metrics.SPACE_M))
        card.addView(flow(context, gap, minuteChips), margins(edge, Metrics.SPACE_S))

        val done = Button(context, theme, clock).apply {
            setText(R.string.settings_time_done)
            setOnClickListener {
                if (isClosing) return@setOnClickListener
                close()
                onChoose(LocalTime.of(hour, minute))
            }
        }
        card.addView(done, margins(edge, Metrics.SPACE_L))
    }

    /** Shows the chosen hour and minute as the selected chips. */
    private fun paint() {
        hourChips.forEachIndexed { h, chip -> chip.isSelected = h == hour }
        minuteChips.forEachIndexed { i, chip -> chip.isSelected = i * MINUTE_STEP == minute }
    }

    private fun chip(context: Context, clock: FrameClock, text: String, onPick: () -> Unit): Chip =
        Chip(context, theme, clock, theme.palette.background).apply {
            this.text = text
            setOnClickListener {
                if (!isClosing) onPick()
            }
        }

    private fun section(context: Context, title: Int, edge: Int, top: Int): Label =
        Label(context, theme, TextStyle.OVERLINE, theme.palette.textSecond).apply {
            setText(title)
            setPadding(edge, if (top == 0) 0 else theme.dp(top), edge, 0)
        }

    private fun flow(context: Context, gap: Int, chips: List<Chip>): ChipFlow =
        ChipFlow(context, gap).apply { chips.forEach { addView(it) } }

    private fun margins(edge: Int, topDp: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply {
        setMargins(edge, theme.dp(topDp), edge, 0)
    }

    private companion object {
        /** The minutes offered; the reminder's own slot size. */
        const val MINUTE_STEP = 5
    }
}
