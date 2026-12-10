package com.calmted.biblebyheart.stats

import android.content.res.Resources
import com.calmted.biblebyheart.R

/** What a milestone is called: its plain [name], and its [celebration] where it is reached. */
object MilestoneText {
    private const val MONTHS_IN_YEAR = 12

    /** [milestone] celebrated in words of [resources]: "100 verses learned!". */
    fun celebration(resources: Resources, milestone: Milestone): String =
        if (milestone == Milestone.FirstTraining) {
            resources.getString(R.string.home_milestone_first_training)
        } else {
            resources.getString(R.string.milestone_reached, name(resources, milestone))
        }

    /** [milestone] in words of [resources]: "100 verses learned"; a run of twelve months and its multiples in years. */
    fun name(resources: Resources, milestone: Milestone): String = when (milestone) {
        Milestone.FirstTraining -> resources.getString(R.string.home_milestone_first_training)
        is Milestone.StreakDays -> resources.getQuantityString(R.plurals.milestone_days, milestone.days, milestone.days)
        is Milestone.StreakMonths -> if (milestone.months % MONTHS_IN_YEAR == 0) {
            val years = milestone.months / MONTHS_IN_YEAR
            resources.getQuantityString(R.plurals.milestone_years, years, years)
        } else {
            resources.getQuantityString(R.plurals.milestone_months, milestone.months, milestone.months)
        }
        is Milestone.VersesLearned -> resources.getQuantityString(R.plurals.milestone_verses, milestone.verses, milestone.verses)
        is Milestone.PassagesLearned -> resources.getQuantityString(R.plurals.milestone_passages, milestone.passages, milestone.passages)
        is Milestone.TrainingHours -> resources.getQuantityString(R.plurals.milestone_hours, milestone.hours, milestone.hours)
        is Milestone.Repetitions -> resources.getQuantityString(R.plurals.milestone_repetitions, milestone.tests, milestone.tests)
    }
}
