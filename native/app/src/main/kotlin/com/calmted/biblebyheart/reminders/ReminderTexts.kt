package com.calmted.biblebyheart.reminders

import java.time.LocalTime
import kotlin.random.Random

/**
 * Which reminder text comes at a time of day. Texts are the positions of the `reminder_titles`
 * and `reminder_bodies` lists; a text that speaks of a time of day (lunch, night) comes only
 * inside its hours, the others at any time.
 */
object ReminderTexts {
    /** The hours from [startHour] up to, not including, [endHour]; a window may pass midnight. */
    data class Hours(val startHour: Int, val endHour: Int) {
        fun contains(time: LocalTime): Boolean =
            if (startHour <= endHour) time.hour in startHour until endHour
            else time.hour >= startHour || time.hour < endHour
    }

    private val LUNCH = Hours(12, 13)
    private val NIGHT = Hours(22, 3)

    /** The hours of each text that has them, by its position in the lists. */
    val hoursByText: Map<Int, Hours> = mapOf(
        4 to NIGHT, // David meditated on the Word at night
        7 to LUNCH, // A lunch break is a great time for a review
    )

    /** The texts of a list of [count] that may come at [time]. */
    fun allowed(count: Int, time: LocalTime): List<Int> =
        (0 until count).filter { hoursByText[it]?.contains(time) ?: true }

    /** One text of a list of [count] picked at random among those that may come at [time]. */
    fun pick(count: Int, time: LocalTime, random: Random = Random): Int = allowed(count, time).random(random)
}
