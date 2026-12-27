package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.reminders.ReminderTimes
import kotlin.random.Random

/** The minute of the day a reminder comes at, from the minutes the days' trainings began at. */
object ReminderTimeFixtures {
    fun cases(): List<JsonValue> {
        val random = Random(11)
        val given = listOf(
            emptyList(), listOf(4), listOf(541), listOf(1262, 460), listOf(475, 485, 478, 1210, 1220),
            listOf(1439, 0, 1), listOf(600, 645, 690, 735),
        )
        val made = List(20) { List(random.nextInt(2, 31)) { random.nextInt(0, 1440) } }
        return (given + made).map { begun ->
            obj("begun" to ints(begun), "reminder" to (ReminderTimes.reminderMinute(begun)?.let { JsonInteger(it.toLong()) } ?: JsonNull))
        }
    }
}
