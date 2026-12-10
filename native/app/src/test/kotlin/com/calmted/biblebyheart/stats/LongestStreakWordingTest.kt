package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.StringFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The longest run of days in a row reads as a number of days, in English and Ukrainian, and never as a "best". */
class LongestStreakWordingTest {
    @Test
    fun theLongestStreakCaptionNamesDaysInEveryForm() {
        val english = forms(0)
        val ukrainian = forms(1)
        assertEquals(listOf("day in the longest streak", "days in the longest streak"), english)
        assertEquals(4, ukrainian.size)
        ukrainian.forEach { assertTrue(it, Regex("""^(день|дні|днів|дня) (у|в) найдовшій серії$""").containsMatchIn(it)) }
    }

    @Test
    fun noStringCallsTheStreakTheBest() {
        val best = StringFiles.all().filter { (_, text) -> Regex("""best streak|best run""", RegexOption.IGNORE_CASE).containsMatchIn(text) }
        assertEquals(emptyList<Pair<String, String>>(), best)
    }

    private fun forms(file: Int) = StringFiles.texts(StringFiles.FILES[file].readText())
        .filter { it.first == "longest_streak_caption" }
        .map { it.second }
}
