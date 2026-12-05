package com.calmted.biblebyheart.feedback

import com.calmted.biblebyheart.feedback.ReportSender.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ReportQueueTest {
    /** The phone's waiting reports, oldest first. */
    private val waiting = mutableListOf<Report>()
    private val sent = mutableListOf<String>()
    private var outcomes: (Report) -> Outcome = { Outcome.TAKEN }
    private val logged = mutableListOf<String>()
    private val queue = ReportQueue(
        { report ->
            sent += report.id
            outcomes(report)
        },
        logged::add,
    )

    private fun report(id: String) = Report(id, 0, "text", "home", "0.3.19", "16")

    private fun sendWaiting() = queue.sendWaiting({ waiting.firstOrNull() }) { id -> waiting.removeAll { it.id == id } }

    @Test
    fun everyWaitingReportIsSentOldestFirstAndLeavesThePhone() {
        waiting += listOf(report("a"), report("b"), report("c"))
        assertEquals(3, sendWaiting())
        assertEquals(listOf("a", "b", "c"), sent)
        assertEquals(emptyList<Report>(), waiting)
    }

    @Test
    fun theFirstReportThatHasToWaitStopsTheRoundAndStaysWithTheOnesAfterIt() {
        waiting += listOf(report("a"), report("b"), report("c"))
        outcomes = { if (it.id == "b") Outcome.LATER else Outcome.TAKEN }
        assertEquals(1, sendWaiting())
        assertEquals(listOf("a", "b"), sent)
        assertEquals(listOf("b", "c"), waiting.map { it.id })
    }

    @Test
    fun aRefusedReportLeavesThePhoneWithoutCountingAsTakenAndIsLoggedWithoutItsText() {
        waiting += listOf(report("a"), report("b"))
        outcomes = { if (it.id == "a") Outcome.REFUSED else Outcome.TAKEN }
        assertEquals(1, sendWaiting())
        assertEquals(emptyList<Report>(), waiting)
        assertEquals(listOf("Report a from home refused by the API, dropped"), logged)
    }

    @Test
    fun aReportWrittenDuringTheRoundIsSentInIt() {
        waiting += report("a")
        outcomes = {
            if (it.id == "a") waiting += report("b")
            Outcome.TAKEN
        }
        assertEquals(2, sendWaiting())
        assertEquals(listOf("a", "b"), sent)
    }

    @Test
    fun aRoundAskedForWhileOneRunsIsSkipped() {
        waiting += listOf(report("a"), report("b"))
        var inner = -1
        outcomes = {
            if (inner < 0) inner = sendWaiting()
            Outcome.TAKEN
        }
        assertEquals(2, sendWaiting())
        assertEquals(0, inner)
        assertEquals(listOf("a", "b"), sent)
        // The guard is let go once the round ends.
        waiting += report("c")
        assertEquals(1, sendWaiting())
    }

    @Test
    fun aReportThatCannotBeRemovedIsNotSentAgainAndAgain() {
        waiting += report("a")
        assertThrows(IllegalStateException::class.java) {
            queue.sendWaiting({ waiting.firstOrNull() }) {}
        }
        assertEquals(listOf("a"), sent)
        // The guard is let go after a failure too.
        assertEquals(1, sendWaiting())
    }
}
