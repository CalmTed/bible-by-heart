package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.api.Answer
import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.FakeServer
import java.net.SocketTimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationTextTest {
    private val server = FakeServer().apply { speaks() }
    private val reports = mutableListOf<String>()
    private val source = TranslationText(ApiClient("https://api.test/", server::open) { 0L }, reports::add)

    private val john316 = Address(42, 3, 16)

    private fun serve(status: Int, body: String) {
        server.answers[ApiEndpoint.TRANSLATION_PASSAGE.path] = Answer(status, body)
    }

    private fun askedQuery(): String? = server.opened.last().url.query

    @Test
    fun aVerseIsAskedCountingFromZeroWithNoEnd() {
        serve(200, """{"language":"en","text":"For God so loved the world"}""")

        val answer = source.fetch("esv", john316)

        assertEquals(TranslationText.Answer.Text("For God so loved the world"), answer)
        assertEquals("translationId=esv&bookIndex=42&startChapterNum=2&startVerseNum=15", askedQuery())
    }

    @Test
    fun aRangeAsksItsEndCountingFromZero() {
        serve(200, """{"language":"uk","text":"Бо так полюбив Бог світ"}""")

        source.fetch("ukr-turk", Address(42, 3, 16, 4, 2))

        assertEquals(
            "translationId=ukr-turk&bookIndex=42&startChapterNum=2&startVerseNum=15&endChapterNum=3&endVerseNum=1",
            askedQuery(),
        )
    }

    @Test
    fun typeableTextIsNotReported() {
        serve(200, """{"language":"uk","text":"Бо так полюбив Бог світ, що дав Сина Свого Однородженого!"}""")

        source.fetch("ukr-turk", john316)

        assertEquals(emptyList<String>(), reports)
    }

    @Test
    fun untypeableCharactersAreReportedWithTheAddressAndTheTextIsKept() {
        serve(200, """{"language":"en","text":"Light—life—light"}""")

        val answer = source.fetch("esv", john316)

        assertEquals(TranslationText.Answer.Text("Light—life—light"), answer)
        assertEquals(listOf("Untypeable characters in esv John 3:16: \"—\" (U+2014)"), reports)
    }

    @Test
    fun theWhitelistIsTheLanguageTheServerNames() {
        // typeable in Russian, not in Ukrainian
        serve(200, """{"language":"ru","text":"Ибо так возлюбил Бог мир, что отдал Сына"}""")
        source.fetch("rus-syn", john316)
        assertEquals(emptyList<String>(), reports)

        serve(200, """{"language":"uk","text":"Ибо так возлюбил Бог мир, что отдал Сына"}""")
        source.fetch("rus-syn", john316)
        assertEquals(1, reports.size)
    }

    @Test
    fun textInALanguageWithNoWhitelistIsKeptAndReportedUnchecked() {
        serve(200, """{"language":"de","text":"Denn also hat Gott die Welt geliebt"}""")

        val answer = source.fetch("lut", john316)

        assertEquals(TranslationText.Answer.Text("Denn also hat Gott die Welt geliebt"), answer)
        assertTrue(reports.single().contains("not checked"))
    }

    @Test
    fun notFoundIsNotFound() {
        serve(404, """{"error":"No such passage in this translation"}""")

        assertEquals(TranslationText.Answer.NotFound, source.fetch("ukr-turk", Address(26, 13, 1)))
    }

    @Test
    fun anotherRefusalIsUnavailable() {
        serve(502, """{"error":"Text source is unavailable"}""")

        assertTrue(source.fetch("esv", john316) is TranslationText.Answer.Unavailable)
    }

    @Test
    fun beingOfflineIsUnavailable() {
        server.answers[ApiEndpoint.TRANSLATION_PASSAGE.path] = Answer(0, failure = SocketTimeoutException("timed out"))

        assertTrue(source.fetch("esv", john316) is TranslationText.Answer.Unavailable)
    }

    @Test
    fun anAnswerThatIsNotTheApisIsUnavailable() {
        for (body in listOf("<html>Sign in to the Wi-Fi</html>", "{}", """{"text":""}""", """{"text":42}""")) {
            serve(200, body)

            assertTrue(body, source.fetch("esv", john316) is TranslationText.Answer.Unavailable)
        }
        assertEquals(emptyList<String>(), reports)
    }

    private val kept = mutableMapOf<Pair<String, Address>, String>()
    private fun text(translationId: String, address: Address) =
        source.text(translationId, address, { id, at -> kept[id to at] }, { id, at, text -> kept[id to at] = text })

    @Test
    fun fetchedTextIsKeptAndTheNextAskIsAnsweredWithoutTheServer() {
        serve(200, """{"language":"uk","text":"Бо так полюбив Бог світ"}""")

        val first = text("ukr-turk", john316)
        val calls = server.calls(ApiEndpoint.TRANSLATION_PASSAGE)
        val second = text("ukr-turk", john316)

        assertEquals(TranslationText.Answer.Text("Бо так полюбив Бог світ"), first)
        assertEquals(first, second)
        assertEquals(1, calls)
        assertEquals(calls, server.calls(ApiEndpoint.TRANSLATION_PASSAGE))
        assertEquals(mapOf(("ukr-turk" to john316) to "Бо так полюбив Бог світ"), kept)
    }

    @Test
    fun keptTextIsPerTranslationAndAddress() {
        kept["ukr-turk" to john316] = "Бо так полюбив Бог світ"
        serve(200, """{"language":"uk","text":"Інший текст"}""")

        assertEquals(TranslationText.Answer.Text("Інший текст"), text("ukr-ogienko", john316))
        assertEquals(TranslationText.Answer.Text("Інший текст"), text("ukr-turk", Address(42, 3, 16, 3, 17)))
        assertEquals(2, server.calls(ApiEndpoint.TRANSLATION_PASSAGE))
    }

    @Test
    fun anAnswerWithoutTextIsNotKept() {
        serve(404, """{"error":"No such passage in this translation"}""")
        text("ukr-turk", john316)
        serve(502, """{"error":"Text source is unavailable"}""")
        text("ukr-turk", Address(42, 3, 17))

        assertEquals(emptyMap<Pair<String, Address>, String>(), kept)
    }

    @Test
    fun esvTextIsReadFromTheCacheAndHandedOnToBeKept() {
        kept["esv" to Address(42, 3, 17)] = "For God did not send his Son"
        serve(200, """{"language":"en","text":"For God so loved the world"}""")

        assertEquals(TranslationText.Answer.Text("For God did not send his Son"), text("esv", Address(42, 3, 17)))
        assertEquals(TranslationText.Answer.Text("For God so loved the world"), text("esv", john316))
        assertEquals("For God so loved the world", kept["esv" to john316])
        assertEquals(1, server.calls(ApiEndpoint.TRANSLATION_PASSAGE))
    }
}
