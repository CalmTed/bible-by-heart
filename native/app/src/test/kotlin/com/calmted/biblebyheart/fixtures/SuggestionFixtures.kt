package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.onboarding.PassagePicker
import com.calmted.biblebyheart.suggestions.Suggestions
import com.calmted.biblebyheart.translations.ShippedTranslations

/** Lists of suggestions as bbh-api serves them, with the topics a picker shows for each, or refused. */
internal object SuggestionFixtures {
    private const val FEAR = """{"code": "fear", "en": "Fear and worry", "uk": "Страх і тривога"}"""
    private const val WORD = """{"code": "word", "en": "Scripture", "uk": "Писання"}"""
    private const val LONELY = """{"code": "loneliness", "en": "Loneliness", "uk": "Самотність", "older": "fear"}"""

    private val lists = listOf(
        // A renamed topic, a new one before it whose passage older apps find under fear, and one with no passages.
        list("$LONELY, $WORD, $FEAR", """"theme": "word"""", """"theme": "fear", "topic": "loneliness""""),
        list("$WORD, $LONELY", """"theme": "word"""", """"theme": "fear", "topic": "loneliness""""),
        list("$FEAR, $WORD", """"theme": "word"""", """"theme": "fear""""),
        // Refused: no such topic, one listed twice, one with no name in a language, no topics at all.
        list(WORD, """"theme": "word"""", """"theme": "fear""""),
        list("$WORD, $FEAR", """"theme": "word"""", """"theme": "fear", "topic": "loneliness""""),
        list("$WORD, $FEAR, $WORD", """"theme": "word"""", """"theme": "fear""""),
        list("""$WORD, {"code": "fear", "en": "Fear", "uk": " "}""", """"theme": "word"""", """"theme": "fear""""),
        list("""$WORD, {"code": "fear", "en": "Fear"}""", """"theme": "word"""", """"theme": "fear""""),
        """{"passages": [], "popular": {}}""",
    )

    private fun list(topics: String, first: String, second: String): String =
        """{"version": 4, "topics": [$topics], "passages": [{"id": "a", $first, "address": "John 3:16"}, """ +
            """{"id": "b", $second, "address": "John 14:18"}], "popular": {"en": ["a", "b"]}}"""

    fun topicCases(): List<JsonValue> = lists.map { text ->
        val read = try {
            Suggestions.read(text)
        } catch (_: StoredDataException) {
            null
        }
        val kjv = ShippedTranslations.ALL.first { it.id == ShippedTranslations.KJV }
        val topics = read?.let { PassagePicker(it, kjv).topics }.orEmpty().map { topic ->
            obj(
                "code" to str(topic.theme.code),
                "names" to strings(BookNameLanguage.entries.map(topic.theme::name)),
                "ids" to strings(topic.passages.map { it.id }),
            )
        }
        obj("list" to str(text), "accepted" to bool(read != null), "topics" to JsonArray(topics))
    }
}
