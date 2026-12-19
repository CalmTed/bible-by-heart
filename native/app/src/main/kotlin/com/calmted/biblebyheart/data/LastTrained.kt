package com.calmted.biblebyheart.data

import java.time.LocalDate

/** When a passage was last trained: the moment [at] of its newest test and the [day] that test counts for. */
data class LastTrained(val at: Long, val day: LocalDate)
