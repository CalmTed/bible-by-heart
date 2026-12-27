package com.calmted.biblebyheart.translations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestsTest {
    /** Each call of fetch: the keys it was handed and how to answer them. */
    private val calls = mutableListOf<Pair<List<String>, (String, Fetched<String>) -> Unit>>()

    /** Blocks [Requests] put off to the next turn, run by [nextTurn]. */
    private val later = ArrayDeque<() -> Unit>()

    private val requests = Requests<String, String>({ keys, onAnswer -> calls += keys to onAnswer }, later = { later.addLast(it) }, afterPause = { paused.addLast(it) })

    /** Blocks put off for the pause, run by [pauseEnds]. */
    private val paused = ArrayDeque<() -> Unit>()

    private fun pauseEnds() {
        paused.removeFirst()()
        nextTurn()
    }

    private fun nextTurn() {
        while (later.isNotEmpty()) later.removeFirst()()
    }

    @Test
    fun keysAskedInOneTurnAreFetchedInOneCall() {
        requests.ask("john-3-16") {}
        requests.ask("psalm-23") {}
        requests.ask("john-3-16") {}
        assertTrue("nothing is fetched before the turn ends", calls.isEmpty())

        nextTurn()

        assertEquals(listOf(listOf("john-3-16", "psalm-23")), calls.map { it.first })
    }

    @Test
    fun keysAskedInALaterTurnGoInTheirOwnCall() {
        requests.ask("john-3-16") {}
        nextTurn()
        requests.ask("john-3-16") {}
        requests.ask("psalm-23") {}
        nextTurn()

        assertEquals(listOf(listOf("john-3-16"), listOf("psalm-23")), calls.map { it.first })
    }

    @Test
    fun eachKeyOfACallIsAnsweredOnItsOwn() {
        val got = mutableListOf<String>()
        var missing = 0
        requests.ask("john-3-16", onValue = got::add)
        requests.ask("psalm-23", onMissing = { missing++ }, onValue = got::add)
        requests.ask("romans-8-28", onValue = got::add)
        nextTurn()
        val (_, answer) = calls.single()

        answer("john-3-16", Fetched.Found("For God so loved"))
        answer("psalm-23", Fetched.NotFound)
        answer("romans-8-28", Fetched.Unavailable("offline"))

        assertEquals(listOf("For God so loved"), got)
        assertEquals(1, missing)
        requests.retry()
        nextTurn()
        assertEquals("only the key with no answer yet is fetched again", listOf("romans-8-28"), calls.last().first)
    }

    @Test
    fun aRefusedKeyIsFetchedAgainAfterEachPauseUntilItComes() {
        val got = mutableListOf<String>()
        requests.ask("john-3-16", onValue = got::add)
        requests.ask("psalm-23", onValue = got::add)
        nextTurn()
        calls.single().let { (keys, answer) -> keys.forEach { answer(it, Fetched.Unavailable("refused 429")) } }
        nextTurn()
        assertEquals("not at once", 1, calls.size)
        assertEquals("one pause for all", 1, paused.size)

        pauseEnds()
        assertEquals(listOf("john-3-16", "psalm-23"), calls.last().first.sorted())
        calls.last().second("john-3-16", Fetched.Found("For God so loved"))
        calls.last().second("psalm-23", Fetched.Unavailable("refused 429"))

        pauseEnds()
        assertEquals(listOf("psalm-23"), calls.last().first)
        calls.last().second("psalm-23", Fetched.Found("The LORD is my shepherd"))
        assertEquals(listOf("For God so loved", "The LORD is my shepherd"), got)
        assertTrue("nothing waits any more", paused.isEmpty())
    }

    @Test
    fun aRefusedKeyNobodyWaitsForIsLeft() {
        val wait = requests.ask("john-3-16") {}
        nextTurn()
        calls.single().second("john-3-16", Fetched.Unavailable("refused 429"))
        wait?.cancel()

        pauseEnds()

        assertEquals(1, calls.size)
        assertTrue(paused.isEmpty())
    }
}
