package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.home.HomeMessages
import com.calmted.biblebyheart.home.KeptMessages
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.ui.AppLanguage

/** Which of Fedir's messages home shows, at moments around their starts and ends, closed or not. */
internal object HomeMessageFixtures {
    /** An answer of bbh-api: news begun, a problem only in Ukrainian, maintenance later, one empty, a kind to come. */
    const val SERVED = """{"messages":[""" +
        """{"id":"a","kind":"news","start":1000,"end":5000,"en":"New passages","uk":"Нові уривки"},""" +
        """{"id":"b","kind":"problem","start":2000,"end":4000,"en":"","uk":"  Зачекай, будь ласка  "},""" +
        """{"id":"c","kind":"maintenance","start":6000,"end":7000,"en":"Sync is off","uk":""},""" +
        """{"id":"d","kind":"news","start":0,"end":9000,"en":" ","uk":""},""" +
        """{"id":"e","kind":"party","start":1500,"end":2500,"en":"Later kind","uk":"Новий вид","extra":1}""" +
        """]}"""

    fun cases(): List<JsonValue> {
        val messages = HomeMessages.read(SERVED)
        return listOf(0L, 999L, 1000L, 2000L, 2500L, 3999L, 4000L, 5000L, 6500L, 7000L, 9000L).flatMap { now ->
            listOf(emptySet(), setOf("a"), setOf("b", "c")).flatMap { closed ->
                AppLanguage.entries.map { language ->
                    val kept = KeptMessages(messages, closed)
                    obj(
                        "now" to JsonInteger(now),
                        "closed" to strings(closed.sorted()),
                        "language" to str(language.code),
                        "shown" to JsonArray(
                            kept.shown(now, language).map { obj("id" to str(it.id), "kind" to str(it.kind.code), "text" to str(it.text)) },
                        ),
                        "nextChange" to (kept.nextChange(now)?.let(::JsonInteger) ?: JsonNull),
                    )
                }
            }
        } + listOf(
            obj("served" to str(SERVED), "stillClosed" to strings(HomeMessages.stillClosed(setOf("a", "gone", "e"), messages).sorted())),
        )
    }
}
