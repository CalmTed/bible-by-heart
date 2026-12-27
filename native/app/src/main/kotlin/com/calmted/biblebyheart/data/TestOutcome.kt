package com.calmted.biblebyheart.data

import java.time.LocalDate

/** A finished test read for scheduling: when it was made, the [day] it counts for and whether it had any error. */
data class TestOutcome(val at: Long, val day: LocalDate, val slipped: Boolean)
