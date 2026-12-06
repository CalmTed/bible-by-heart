package com.calmted.biblebyheart.stats

/** [days] trained in a row up to today or yesterday; [today] when today is one of them. */
data class Streak(val days: Int, val today: Boolean)
