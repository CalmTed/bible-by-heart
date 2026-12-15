package com.calmted.biblebyheart.reminders

import com.calmted.biblebyheart.StringFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import kotlin.random.Random

/**
 * A reminder shows a title with the body at the same place in the other list, and a text that
 * speaks of lunch or night comes only in its hours.
 */
class ReminderTextsTest {
    private val englishBodies = StringFiles.texts(StringFiles.FILES.first().readText())
        .filter { it.first == "reminder_bodies" }.map { it.second }
    private val englishTitles = StringFiles.texts(StringFiles.FILES.first().readText())
        .filter { it.first == "reminder_titles" }.map { it.second }
    private val count = englishTitles.size
    private val lunch = englishBodies.indexOfFirst { it.contains("lunch") }
    private val night = englishTitles.indexOfFirst { it.contains("at night") }

    @Test
    fun everyReminderTitleHasItsBodyInEachLanguage() {
        StringFiles.FILES.forEach { file ->
            val texts = StringFiles.texts(file.readText())
            val titles = texts.count { it.first == "reminder_titles" }
            assertTrue("$file has no reminder titles", titles > 0)
            assertEquals("$file", titles, texts.count { it.first == "reminder_bodies" })
        }
    }

    @Test
    fun theLunchAndNightTextsAreTheOnesWithHours() {
        assertTrue(lunch >= 0 && night >= 0)
        assertEquals(setOf(lunch, night), ReminderTexts.hoursByText.keys)
        val ukrainian = StringFiles.texts(StringFiles.FILES.last().readText())
        assertTrue(ukrainian.filter { it.first == "reminder_bodies" }[lunch].second.contains("Обідня"))
        assertTrue(ukrainian.filter { it.first == "reminder_titles" }[night].second.contains("вночі"))
    }

    @Test
    fun theLunchTextComesOnlyFromNoonToOne() {
        assertTrue(lunch in ReminderTexts.allowed(count, LocalTime.of(12, 0)))
        assertTrue(lunch in ReminderTexts.allowed(count, LocalTime.of(12, 59)))
        listOf(LocalTime.of(11, 59), LocalTime.of(13, 0), LocalTime.of(8, 0), LocalTime.of(23, 0)).forEach {
            assertFalse("lunch at $it", lunch in ReminderTexts.allowed(count, it))
        }
    }

    @Test
    fun theNightTextComesOnlyFromTenInTheEveningToThree() {
        listOf(LocalTime.of(22, 0), LocalTime.of(23, 59), LocalTime.of(0, 0), LocalTime.of(2, 59)).forEach {
            assertTrue("night at $it", night in ReminderTexts.allowed(count, it))
        }
        listOf(LocalTime.of(21, 59), LocalTime.of(3, 0), LocalTime.of(12, 30), LocalTime.of(8, 0)).forEach {
            assertFalse("night at $it", night in ReminderTexts.allowed(count, it))
        }
    }

    @Test
    fun aRandomPickAtTheWrongHourNeverGivesATimedText() {
        val random = Random(1)
        repeat(500) {
            val picked = ReminderTexts.pick(count, LocalTime.of(8, 0), random)
            assertTrue(picked != lunch && picked != night)
        }
    }

    @Test
    fun theOtherTextsComeAtAnyHour() {
        (0 until 24).forEach { hour ->
            val allowed = ReminderTexts.allowed(count, LocalTime.of(hour, 30))
            (0 until count).filter { it != lunch && it != night }.forEach { assertTrue(it in allowed) }
        }
    }
}
