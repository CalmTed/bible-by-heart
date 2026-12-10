package com.calmted.biblebyheart.stats

import android.content.res.Resources
import com.calmted.biblebyheart.R

/**
 * The one wording for days trained in a row, on home, the finish screen, the stats and the day
 * screen: "5 days in a row". The longest run ever shows only on the stats screen.
 */
object DaysInARow {
    /** "[days] days in a row". */
    fun text(resources: Resources, days: Int): String = resources.getQuantityString(R.plurals.days_in_a_row, days, days)

    /** The words under the number [days] where the number stands apart: "days in a row". */
    fun caption(resources: Resources, days: Int): String = resources.getQuantityString(R.plurals.days_in_a_row_caption, days)

    /** The words under the number [days] of the longest run of days in a row: "days in the longest streak". */
    fun longestCaption(resources: Resources, days: Int): String =
        resources.getQuantityString(R.plurals.longest_streak_caption, days)
}
