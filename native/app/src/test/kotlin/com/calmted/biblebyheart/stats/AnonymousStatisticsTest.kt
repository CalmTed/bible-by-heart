package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.api.Answer
import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.FakeServer
import com.calmted.biblebyheart.json.Json
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sending the days; which days and numbers go is in the shared fixtures. */
class AnonymousStatisticsTest {
    private val server = FakeServer().apply {
        speaks()
        answers[ApiEndpoint.HEALTHCHECK.path] = Answer(200, "OK")
    }
    private val api = ApiClient("https://api.test/", server::open) { 0L }
    private val days = listOf(AnonymousStatistics.Day(LocalDate.of(2026, 12, 23), 12, 2, 1))

    private fun send(answer: Answer): Boolean {
        server.answers[ApiEndpoint.STATISTICS_ADD.path] = answer
        return AnonymousStatistics.send(api, days)
    }

    @Test
    fun theDaysGoWithTheirNumbersAndNothingElse() {
        assertTrue(send(Answer(200, "{}")))
        val call = server.opened.single { it.url.path == "/" + ApiEndpoint.STATISTICS_ADD.path }
        assertEquals("POST", call.methodSent)
        assertNull(call.headers["Authorization"])
        assertEquals(
            Json.decode("""{"days":[{"day":"2026-12-23","tests":12,"trainings":2,"reached":1}]}"""),
            Json.decode(call.sent.toString(Charsets.UTF_8.name())),
        )
    }

    @Test
    fun offlineNothingIsSentAndTheDaysWait() {
        server.answers[ApiEndpoint.HEALTHCHECK.path] = Answer(0, failure = ConnectException("offline"))
        assertFalse(send(Answer(200, "{}")))
        assertEquals(0, server.calls(ApiEndpoint.STATISTICS_ADD))
    }

    @Test
    fun aLostAnswerCountsAsSentSoNoDayIsCountedTwice() {
        assertTrue(send(Answer(0, failure = SocketTimeoutException("no answer"))))
    }

    @Test
    fun aServerThatDidNotCountThemLetsTheDaysWait() {
        for (status in listOf(404, 429, 500, 503)) assertFalse("$status", send(Answer(status, "later")))
    }

    @Test
    fun daysTheServerCanNeverTakeAreNotSentAgain() {
        assertTrue(send(Answer(400, "day is not one of the last days")))
    }
}
