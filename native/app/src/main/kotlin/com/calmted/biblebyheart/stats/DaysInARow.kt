package com.calmted.biblebyheart.stats

import android.content.res.Resources
import com.calmted.biblebyheart.R

/** The one wording for days trained in a row, on home, the finish screen, the stats and the day screen: "5 days in a row". */
object DaysInARow {
    /** "[days] days in a row". */
    fun text(resources: Resources, days: Int): String = resources.getQuantityString(R.plurals.days_in_a_row, days, days)

    /** The words under the number [days] where the number stands apart: "days in a row". */
    fun caption(resources: Resources, days: Int): String = resources.getQuantityString(R.plurals.days_in_a_row_caption, days)
}
