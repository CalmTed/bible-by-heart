package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion

/**
 * Level 2, second kind: the person reads the address and finds the passage by typing its first
 * words; the passages that start so are offered as they type. The test itself carries nothing
 * more than its level.
 *
 * Its options come only from the library, counted inside the passage's own translation: when
 * that cannot offer [TestRules.OPTION_COUNT] passages, the test becomes level 2's first kind,
 * which needs no library.
 */
object Level21Generator {
    fun create(input: TestInput, passage: Passage): PlannedTest {
        val sameTranslation = input.passages.count { it.translationId == passage.translationId }
        if (sameTranslation < TestRules.OPTION_COUNT) return Level20Generator.create(input, passage)
        return PlannedTest(passageId = passage.id, level = TestLevel.L21, question = TestQuestion())
    }
}
