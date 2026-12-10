package com.calmted.biblebyheart.stats

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.Theme
import java.time.LocalDate
import java.time.YearMonth

/**
 * One month of the calendar: its days, then a card of what was trained in it (time spent, verses,
 * sessions, days trained), left out for a month with no day trained. A tap on a trained day runs
 * [open]. The page moves as one under a turn.
 */
internal class MonthPage(context: Context, private val theme: Theme, open: (LocalDate) -> Unit) : LinearLayout(context) {
    val days = MonthDays(context, theme, open)
    private val card = LinearLayout(context).apply {
        orientation = VERTICAL
        background = theme.rounded(theme.palette.surface, Metrics.CORNER)
        val pad = theme.dp(Metrics.SPACE_S)
        setPadding(pad, pad, pad, pad)
        visibility = View.GONE
    }
    private var shown: Pair<YearMonth, CalendarDays>? = null

    init {
        orientation = VERTICAL
        addView(days, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = theme.dp(Metrics.SPACE_L)
        })
    }

    /** Shows [month], named [name] for screen readers, from [calendar]. */
    fun show(month: YearMonth, name: String, calendar: CalendarDays) {
        days.show(month, name, calendar.time)
        if (shown?.first == month && shown?.second === calendar) return
        shown = month to calendar
        val totals = calendar.totals(month)
        card.removeAllViews()
        card.visibility = if (totals.daysTrained > 0) View.VISIBLE else View.GONE
        if (totals.daysTrained == 0) return
        StatTiles.lay(card, theme, tiles(totals))
    }

    private fun tiles(totals: MonthTotals): List<StatTiles.Tile> = listOfNotNull(
        StatTiles.Tile(resources.duration(totals.timeMs), R.string.stats_time_spent),
        totals.verses?.let { StatTiles.Tile(it.toString(), R.string.stats_verses) },
        StatTiles.Tile(totals.sessions.toString(), R.string.stats_sessions),
        StatTiles.Tile(totals.daysTrained.toString(), R.string.calendar_days_trained),
    )
}
