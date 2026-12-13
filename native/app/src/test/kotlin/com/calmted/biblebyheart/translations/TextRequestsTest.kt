package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.translations.TranslationText.Answer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextRequestsTest {
    private class Fetch(val translationId: String, val address: Address, val answer: (Answer) -> Unit)

    /** Fetches started and not answered yet, oldest first. */
    private val fetches = ArrayDeque<Fetch>()
    private var fetchCount = 0

    private val requests = TextRequests { translationId, address, onAnswer ->
        fetchCount++
        fetches.addLast(Fetch(translationId, address, onAnswer))
    }

    private val john = Address(42, 3, 16)
    private val psalm = Address(18, 23, 1)

    private fun answerNext(answer: Answer) = fetches.removeFirst().answer(answer)

    @Test
    fun textArrivesForEveryoneWaitingAndIsRememberedAfter() {
        val first = mutableListOf<String>()
        val second = mutableListOf<String>()
        requests.ask(TranslationText.ESV, john, onText = first::add)
        requests.ask(TranslationText.ESV, john, onText = second::add)
        assertEquals("one fetch however many wait", 1, fetchCount)
        assertNull(requests.text(TranslationText.ESV, john))

        answerNext(Answer.Text("For God so loved"))

        assertEquals(listOf("For God so loved"), first)
        assertEquals(listOf("For God so loved"), second)
        assertEquals("For God so loved", requests.text(TranslationText.ESV, john))
        val later = mutableListOf<String>()
        requests.ask(TranslationText.ESV, john, onText = later::add)
        assertEquals(listOf("For God so loved"), later)
        assertEquals("arrived text is not fetched again", 1, fetchCount)
    }

    @Test
    fun eachTranslationAndAddressIsFetchedOnItsOwn() {
        requests.ask(TranslationText.ESV, john) {}
        requests.ask("ukr-ogi", john) {}
        requests.ask(TranslationText.ESV, psalm) {}
        assertEquals(
            listOf(TranslationText.ESV to john, "ukr-ogi" to john, TranslationText.ESV to psalm),
            fetches.map { it.translationId to it.address },
        )
    }

    @Test
    fun textThatCouldNotComeIsFetchedAgainOnRetry() {
        val got = mutableListOf<String>()
        requests.ask("ukr-ogi", john, onText = got::add)
        answerNext(Answer.Unavailable("offline"))
        assertTrue(got.isEmpty())

        requests.retry()
        assertEquals(2, fetchCount)
        answerNext(Answer.Text("Так бо Бог полюбив світ"))
        assertEquals(listOf("Так бо Бог полюбив світ"), got)
    }

    @Test
    fun retryLeavesAFetchStillUnderWayAlone() {
        requests.ask("ukr-ogi", john) {}
        requests.retry()
        assertEquals(1, fetchCount)
    }

    @Test
    fun aRetryAskedWhileAFetchFailsFetchesAgainAfterIt() {
        val got = mutableListOf<String>()
        requests.ask("ukr-ogi", john, onText = got::add)
        requests.retry()
        answerNext(Answer.Unavailable("offline"))
        assertEquals(2, fetchCount)
        answerNext(Answer.Text("Так бо Бог"))
        assertEquals(listOf("Так бо Бог"), got)
    }

    @Test
    fun retryFetchesNothingThatNobodyWaitsFor() {
        requests.ask("ukr-ogi", john) {}?.cancel()
        answerNext(Answer.Unavailable("offline"))
        requests.retry()
        assertEquals(1, fetchCount)
    }

    @Test
    fun aCancelledWaitGetsNoTextButOthersStillDo() {
        val cancelled = mutableListOf<String>()
        val kept = mutableListOf<String>()
        requests.ask("ukr-ogi", john, onText = cancelled::add)?.cancel()
        requests.ask("ukr-ogi", john, onText = kept::add)
        answerNext(Answer.Text("Так бо Бог"))
        assertTrue(cancelled.isEmpty())
        assertEquals(listOf("Так бо Бог"), kept)
    }

    @Test
    fun aPassageTheTranslationDoesNotHaveIsNeverAskedForAgain() {
        val got = mutableListOf<String>()
        var missing = 0
        requests.ask("ukr-kul", john, onMissing = { missing++ }, onText = got::add)
        answerNext(Answer.NotFound)
        assertEquals("the one waiting hears no text will come", 1, missing)
        requests.retry()
        assertNull(requests.ask("ukr-kul", john) {})
        assertEquals(1, fetchCount)
        assertTrue(got.isEmpty())
    }
}
