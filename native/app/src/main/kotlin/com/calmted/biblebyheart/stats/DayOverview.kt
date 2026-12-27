package com.calmted.biblebyheart.stats

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.ui.kit.Label
import com.calmted.biblebyheart.ui.theme.Metrics
import com.calmted.biblebyheart.ui.theme.TextStyle
import com.calmted.biblebyheart.ui.theme.Theme

/**
 * The one card at the top of a day: the day's score, time spent and verses in a row, then the
 * milestones reached on it and each passage that rose, with its new level.
 */
internal object DayOverview {
    /** Lays the card of [summary] into [into]. */
    fun lay(into: LinearLayout, theme: Theme, summary: DaySummary) {
        val context = into.context
        val p = theme.palette
        val pad = theme.dp(Metrics.SPACE_M)
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            background = theme.rounded(p.surface, Metrics.CORNER)
        }
        val numbers = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            context.getString(R.string.stats_score) to summary.score.toString(),
            context.getString(R.string.stats_time_spent) to context.resources.duration(summary.timeMs),
            context.getString(R.string.stats_verses) to summary.verses.toString(),
        ).forEach { (caption, value) ->
            numbers.addView(number(context, theme, value, caption), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        card.addView(numbers)
        summary.milestones.forEach { milestone ->
            card.addView(line(context, theme, p.accent, MilestoneText.name(context.resources, milestone)), spaced(theme, Metrics.SPACE_M))
        }
        summary.risen.forEach { test ->
            card.addView(
                line(context, theme, p.accent, context.getString(R.string.calendar_new_level, test.newLevel, test.address)), spaced(theme, Metrics.SPACE_M),
            )
        }
        into.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
    }

    /** A number large over its [caption]. */
    private fun number(context: Context, theme: Theme, value: String, caption: String): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(Label(context, theme, TextStyle.HEADING).apply {
                typeface = theme.typeface(TextStyle.Font.SANS_BOLD)
                gravity = Gravity.CENTER
                maxLines = 1
                text = value
            })
            addView(Label(context, theme, TextStyle.CAPTION, theme.palette.textSecond).apply {
                gravity = Gravity.CENTER
                text = caption
            })
        }

    private fun line(context: Context, theme: Theme, color: Int, text: String): View =
        Label(context, theme, TextStyle.BODY_STRONG, color).apply {
            gravity = Gravity.CENTER
            this.text = text
        }

    private fun spaced(theme: Theme, top: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = theme.dp(top) }
}
