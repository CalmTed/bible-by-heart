package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.ui.theme.Easter

/** Easter Sunday of every year of two centuries, and for a few years each day around it with what it is. */
internal object EasterFixtures {
    fun cases(): List<JsonValue> = (1900..2100).map { year ->
        obj("year" to int(year), "sunday" to str(Easter.sunday(year).toString()))
    } + listOf(2026, 2027, 2028, 2038).flatMap { year ->
        (-9L..9L).map { Easter.sunday(year).plusDays(it) }.map { day ->
            obj(
                "day" to str(day.toString()),
                "epochDay" to JsonInteger(day.toEpochDay()),
                "beforeTomb" to JsonBoolean(Easter.isBeforeTomb(day)),
                "inTomb" to JsonBoolean(Easter.isInTomb(day)),
                "red" to JsonBoolean(Easter.isRed(day)),
                "easterWeek" to JsonBoolean(Easter.isEasterWeek(day)),
            )
        }
    }
}
