package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel

/** Level 5: the person types the passage, asked as level 4 asks it. */
object Level50Generator {
    fun create(input: TestInput, passage: Passage): PlannedTest = Level40Generator.create(input, passage, TestLevel.L50)
}
