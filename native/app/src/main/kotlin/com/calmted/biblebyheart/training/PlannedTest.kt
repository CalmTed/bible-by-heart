package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion

/** A test a generator made for one passage, ready to ask: its level and what it asks. */
data class PlannedTest(val passageId: String, val level: TestLevel, val question: TestQuestion)
