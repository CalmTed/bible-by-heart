package com.calmted.biblebyheart.stats

import android.content.res.Resources
import com.calmted.biblebyheart.R

/** What a milestone is called where it is celebrated. */
object MilestoneText {
    private const val MONTHS_IN_YEAR = 12

    /** [milestone] in words of [resources]: a streak of twelve months and its multiples in years. */
    fun of(resources: Resources, milestone: Milestone): String = when (milestone) {
        Milestone.FirstTraining -> resources.getString(R.string.home_milestone_first_training)
        is Milestone.StreakMonths -> if (milestone.months % MONTHS_IN_YEAR == 0) {
            val years = milestone.months / MONTHS_IN_YEAR
            resources.getQuantityString(R.plurals.home_milestone_years, years, years)
        } else {
            resources.getQuantityString(R.plurals.home_milestone_months, milestone.months, milestone.months)
        }
        is Milestone.VersesLearned -> resources.getQuantityString(R.plurals.home_milestone_verses, milestone.verses, milestone.verses)
        is Milestone.LongestTraining -> resources.getString(
            if (milestone.span == Milestone.Span.YEAR) R.string.home_milestone_longest_year else R.string.home_milestone_longest_month,
        )
        is Milestone.MostLevelUps -> resources.getString(
            if (milestone.span == Milestone.Span.YEAR) R.string.home_milestone_level_ups_year else R.string.home_milestone_level_ups_month,
        )
    }
}
