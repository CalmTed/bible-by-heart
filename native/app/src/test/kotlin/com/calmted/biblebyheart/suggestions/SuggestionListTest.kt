package com.calmted.biblebyheart.suggestions

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionListTest {
    private fun list(id: String) = Suggestions.read(
        """{"version": 3, "topics": [{"code": "word", "en": "The Word", "uk": "Слово"}], "passages": [{"id": "$id", "theme": "word", "address": "John 3:16"}], "popular": {"en": ["$id"]}}""",
    )

    private val served = list("served")
    private val shipped = list("shipped")

    private val answers = mutableListOf<(Result<Suggestions>) -> Unit>()
    private val waits = mutableListOf<() -> Unit>()
    private val shown = mutableListOf<String>()
    private var reads: Result<Suggestions> = Result.success(shipped)

    private val source = SuggestionList(
        serve = { answers += it },
        ship = { it(reads) },
        later = { _, work -> waits += work },
        report = { _, _ -> },
    )

    private fun open() = source.load { loaded -> shown += loaded.fold({ it.passages.single().id }, { "failed" }) }

    @Test
    fun theServedListIsShownAtOnceNextTimeWhileANewerOneIsAskedFor() {
        open()
        assertTrue(shown.isEmpty())
        answers.single()(Result.success(served))
        waits.single()()
        assertEquals(listOf("served"), shown)

        open()
        assertEquals(listOf("served", "served"), shown)
        answers.last()(Result.success(list("newer")))
        assertEquals(listOf("served", "served"), shown)
        assertEquals("a kept list needs no wait", 1, waits.size)

        open()
        answers.last()(Result.failure(IOException("offline")))
        assertEquals(listOf("served", "served", "newer"), shown)
    }

    @Test
    fun withNoConnectionTheShippedListIsShownAndTheServerAskedAgainNextTime() {
        open()
        answers.single()(Result.failure(IOException("offline")))
        waits.single()()
        assertEquals(listOf("shipped"), shown)

        open()
        answers.last()(Result.success(served))
        assertEquals(listOf("shipped", "served"), shown)
    }

    @Test
    fun aLateAnswerDoesNotChangeTheListInSightButIsShownNextTime() {
        open()
        waits.single()()
        answers.single()(Result.success(served))
        assertEquals(listOf("shipped"), shown)

        open()
        assertEquals(listOf("shipped", "served"), shown)
    }

    @Test
    fun aLateFailureChangesNothing() {
        open()
        waits.single()()
        answers.single()(Result.failure(IOException("timed out")))
        assertEquals(listOf("shipped"), shown)
    }

    @Test
    fun aShippedListThatCannotBeReadIsAFailure() {
        reads = Result.failure(IOException("unreadable"))
        open()
        answers.single()(Result.failure(IOException("offline")))
        assertEquals(listOf("failed"), shown)
    }
}
