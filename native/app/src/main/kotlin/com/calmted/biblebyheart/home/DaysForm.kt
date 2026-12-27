package com.calmted.biblebyheart.home

import java.time.LocalDate

/**
 * The forms home shows the days trained in, the smallest first; each covers the [weeks] up to
 * this one. Which of them fits how much the person trains is decided by [of] alone.
 */
enum class DaysForm(val weeks: Int) {
    /** A bar a day, this week only. */
    WEEK(1),

    /** A heatmap with a row a week. */
    MONTH(5),

    /** A heatmap with a column a week, as on the stats screen. */
    MONTHS(16);

    /** How many days up to today are looked at to choose this form. */
    val period: Int get() = weeks * DAYS_A_WEEK

    companion object {
        private const val DAYS_A_WEEK = 7
        private const val PERCENT = 100

        /** A form comes once at least this share of its period's days, in percent, were trained. */
        private const val COMES_AT = 34

        /**
         * A form that came stays while at least this share, in percent, is trained. The room under
         * [COMES_AT] takes several days to cross, so the form never turns there and back from one
         * day to the next.
         */
        private const val STAYS_AT = 25

        /**
         * The form that fits a person who trained on [trained], as of [today]: the biggest that
         * comes or stays (see [COMES_AT], [STAYS_AT]), followed from the first day trained on, so
         * the same days always give the same form and nothing has to be stored.
         */
        fun of(trained: Set<LocalDate>, today: LocalDate): DaysForm {
            val first = trained.minOrNull() ?: return WEEK
            val counts = IntArray(entries.size)
            var form = WEEK
            var day = first
            while (!day.isAfter(today)) {
                for (f in entries) {
                    if (day in trained) counts[f.ordinal]++
                    if (day.minusDays(f.period.toLong()) in trained) counts[f.ordinal]--
                }
                form = entries.lastOrNull { next ->
                    val share = if (next <= form) STAYS_AT else COMES_AT
                    counts[next.ordinal] * PERCENT >= share * next.period
                } ?: WEEK
                day = day.plusDays(1)
            }
            return form
        }
    }
}
