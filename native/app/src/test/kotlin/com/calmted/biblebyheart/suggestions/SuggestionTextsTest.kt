package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.api.Answer
import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.FakeServer
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.text.textToLearn
import com.calmted.biblebyheart.translations.Fetched
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText
import java.io.File
import java.io.IOException
import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class SuggestionTextsTest {
    private val server = FakeServer().apply { speaks() }
    private val reports = mutableListOf<String>()
    private val source = SuggestionTexts(ApiClient("https://api.test/", server::open) { 0L }, reports::add)

    private fun serve(status: Int, body: String) {
        server.answers[ApiEndpoint.SUGGESTION_TEXTS.path] = Answer(status, body)
    }

    /** The ids each request for suggestion texts asked for, in order. */
    private fun askedIds(): List<List<String>> = server.opened
        .filter { it.url.path == "/" + ApiEndpoint.SUGGESTION_TEXTS.path }
        .map { connection ->
            val query = URLDecoder.decode(connection.url.query, "UTF-8")
            query.substringAfter("ids=").substringBefore("&").split(",")
        }

    @Test
    fun manyPassagesComeInOneRequestWithTheirParts() {
        serve(200, KJV_ANSWER)

        val fetched = source.fetch("eng-kjv", listOf("john-3-16", "romans-3-23"))

        assertEquals(listOf(listOf("john-3-16", "romans-3-23")), askedIds())
        assertEquals(Fetched.Found(SuggestionText("For God so loved the world, that he gave", "so loved the world")), fetched["john-3-16"])
        assertEquals(Fetched.Found(SuggestionText("For all have sinned", null)), fetched["romans-3-23"])
    }

    @Test
    fun anIdTheAnswerLeavesOutHasNoText() {
        serve(200, KJV_ANSWER)

        assertEquals(Fetched.NotFound, source.fetch("eng-kjv", listOf("psalm-23"))["psalm-23"])
    }

    @Test
    fun moreIdsThanOneRequestTakesGoInSeveral() {
        serve(200, KJV_ANSWER)
        val ids = (1..SuggestionTexts.MAX_IDS + 5).map { "p-$it" }

        val fetched = source.fetch("eng-kjv", ids + ids.take(3))

        assertEquals(listOf(SuggestionTexts.MAX_IDS, 5), askedIds().map { it.size })
        assertEquals(ids.toSet(), fetched.keys)
    }

    @Test
    fun aTranslationWithNoBundleHasNoTextThere() {
        serve(404, """{"error":"Unknown translation"}""")

        assertEquals(Fetched.NotFound, source.fetch(TranslationText.ESV, listOf("john-3-16"))["john-3-16"])
    }

    @Test
    fun aServerThatFailsOrIsUnreachableMeansNoTextForNow() {
        serve(500, "Unable to get suggestion texts")
        assertTrue(source.fetch("eng-kjv", listOf("john-3-16"))["john-3-16"] is Fetched.Unavailable)

        serve(200, "not json")
        assertTrue(source.fetch("eng-kjv", listOf("john-3-16"))["john-3-16"] is Fetched.Unavailable)

        server.answers[ApiEndpoint.SUGGESTION_TEXTS.path] = Answer(0, failure = IOException("offline"))
        assertTrue(source.fetch("eng-kjv", listOf("john-3-16"))["john-3-16"] is Fetched.Unavailable)
    }

    @Test
    fun anAnswerMissingItsFieldsIsRefused() {
        listOf(
            """{"language":"en","texts":{}}""",
            """{"translationId":"eng-kjv","texts":{}}""",
            """{"translationId":"eng-kjv","language":"en"}""",
            """{"translationId":"eng-kjv","language":"en","texts":{"john-3-16":{"part":null}}}""",
            """{"translationId":"eng-kjv","language":"en","texts":{"john-3-16":{"text":"  ","part":null}}}""",
        ).forEach { body ->
            assertThrows(body, StoredDataException::class.java) { SuggestionTexts.read(body) }
        }
    }

    @Test
    fun aPartThatIsNotWholeWordsOfItsTextIsLeftOutAndReported() {
        listOf("so love", "od so loved", "loved the world so", "", " so loved", "so loved the world,").forEach { part ->
            reports.clear()
            val body = answer("For God so loved the world, that he gave", Json.encode(JsonString(part)))
            assertNull(part, SuggestionTexts.read(body, reports::add).getValue("john-3-16").part)
            assertEquals(part, 1, reports.size)
        }
    }

    @Test
    fun anApostropheBelongsToItsWord() {
        val text = "It is of the LORD's mercies"
        assertEquals("the LORD's mercies", SuggestionTexts.read(answer(text, "\"the LORD's mercies\"")).getValue("john-3-16").part)
        assertNull(SuggestionTexts.read(answer(text, "\"the LORD\"")).getValue("john-3-16").part)
        assertNull(SuggestionTexts.read(answer(text, "\"s mercies\"")).getValue("john-3-16").part)
    }

    @Test
    fun anUntypeableCharacterIsReportedAndTheTextHandedOnAsServed() {
        val served = SuggestionTexts.read(answer("For God so loved the world — that he gave", "null"), reports::add)

        assertEquals("For God so loved the world — that he gave", served.getValue("john-3-16").text)
        assertEquals(1, reports.size)
        assertTrue(reports.single(), reports.single().contains("eng-kjv john-3-16"))
    }

    /**
     * bbh-api serves the bundle from its own repository; next to it on this machine, it is checked
     * against the dataset here, which the API does not have.
     */
    private val apiBundle: JsonObject? by lazy {
        File("../../../bbh-api/src/suggestions/suggestion-texts.json").takeIf { it.exists() }?.let { Json.decode(it.readText()) as JsonObject }
    }

    @Test
    fun theApiBundlesEveryShippedTranslationButTheEsv() {
        val bundle = apiBundle
        assumeTrue("bbh-api is not beside this repository", bundle != null)
        assertEquals(
            ShippedTranslations.ALL.map { it.id }.filter { it != TranslationText.ESV }.toSet(),
            bundle?.members?.keys,
        )
    }

    @Test
    fun theApiBundleIsTakenFromTheAddressesTheDatasetGivesNow() {
        val bundle = apiBundle
        assumeTrue("bbh-api is not beside this repository", bundle != null)
        val dataset = Json.decode(File("src/main/assets/${Suggestions.ASSET}").readText()) as JsonObject
        val passages = (dataset["passages"] as JsonArray).items.map { it as JsonObject }
        bundle?.members?.forEach { (translation, texts) ->
            texts as JsonObject
            passages.forEach { row ->
                val id = (row["id"] as JsonString).value
                val override = (row["in"] as JsonObject?)?.get(translation)
                if (override == JsonNull) {
                    assertNull("$translation has no $id, yet text is bundled", texts[id])
                    return@forEach
                }
                val written = ((override ?: row["address"]) as JsonString).value
                val at = (texts[id] as? JsonObject)?.get("at") as? JsonString
                assertEquals("$translation $id: run scripts/bundleSuggestionTexts.mjs", written, at?.value)
            }
        }
    }

    @Test
    fun everyRememberedPartIsStillInTheTextToLearn() {
        val bundle = apiBundle
        assumeTrue("bbh-api is not beside this repository", bundle != null)
        val parts = Json.decode(File("../../../bbh-api/src/suggestions/suggestion-parts.json").readText()) as JsonObject
        bundle?.members?.forEach { (translation, texts) ->
            (texts as JsonObject).members.forEach { (id, entry) ->
                val text = textToLearn(((entry as JsonObject)["text"] as JsonString).value)
                val part = ((parts[translation] as JsonObject)[id] as JsonString).value
                assertTrue("$translation $id: $part", SuggestionTexts.isWordsOf(part, text))
                if (System.getenv("DUMP") != null && text != (entry["text"] as JsonString).value) File(System.getenv("DUMP")).appendText("$translation $id\n  ${(entry["text"] as JsonString).value}\n  $text\n")
            }
        }
    }

    private companion object {
        const val KJV_ANSWER = """{"translationId":"eng-kjv","language":"en","texts":{
            "john-3-16":{"text":"For God so loved the world, that he gave","part":"so loved the world"},
            "romans-3-23":{"text":"For all have sinned","part":null}}}"""

        fun answer(text: String, part: String) =
            """{"translationId":"eng-kjv","language":"en","texts":{"john-3-16":{"text":${Json.encode(JsonString(text))},"part":$part}}}"""
    }
}
