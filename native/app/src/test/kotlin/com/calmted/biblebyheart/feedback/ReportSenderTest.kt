package com.calmted.biblebyheart.feedback

import com.calmted.biblebyheart.api.Answer
import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.FakeServer
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import java.net.ConnectException
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportSenderTest {
    private val server = FakeServer().apply { speaks() }
    private val sender = ReportSender(ApiClient("https://api.test/", server::open) { 0L })
    private val report = Report("7d1f0c52-9f7e-4c1b-9a51-0e3c4b8f2a10", 5, "Бо так", "home", "0.3.19", "16")

    private fun answer(status: Int, body: String = "") {
        server.answers[ApiEndpoint.FEEDBACK_REPORT.path] = Answer(status, body)
    }

    @Test
    fun theReportIsPostedWithItsFieldsAndNothingElse() {
        answer(200, """{"id":"${report.id}"}""")
        assertEquals(ReportSender.Outcome.TAKEN, sender.send(report))

        val call = server.opened.single { it.url.path == "/" + ApiEndpoint.FEEDBACK_REPORT.path }
        assertEquals("POST", call.requestMethod)
        val sent = Json.decode(call.sent.toString(Charsets.UTF_8.name()))
        assertEquals(
            JsonObject(
                mapOf(
                    "id" to JsonString(report.id),
                    "text" to JsonString("Бо так"),
                    "screen" to JsonString("home"),
                    "appVersion" to JsonString("0.3.19"),
                    "androidVersion" to JsonString("16"),
                ),
            ),
            sent,
        )
    }

    @Test
    fun theEmailForAReplyIsPostedOnlyWhenGiven() {
        answer(200, """{"id":"${report.id}"}""")
        sender.send(report.copy(email = "someone@example.com"))
        val call = server.opened.single { it.url.path == "/" + ApiEndpoint.FEEDBACK_REPORT.path }
        val sent = Json.decode(call.sent.toString(Charsets.UTF_8.name())) as JsonObject
        assertEquals(JsonString("someone@example.com"), sent.members["email"])
    }

    @Test
    fun aReportTheApiCannotReadIsRefusedForGood() {
        answer(400, "text is required")
        assertEquals(ReportSender.Outcome.REFUSED, sender.send(report))
    }

    @Test
    fun limitsServerErrorsAndAServerWithoutTheEndpointMeanLater() {
        for (status in listOf(429, 500, 502, 404)) {
            answer(status)
            assertEquals("status $status", ReportSender.Outcome.LATER, sender.send(report))
        }
    }

    @Test
    fun noNetworkMeansLater() {
        server.answers[ApiEndpoint.FEEDBACK_REPORT.path] = Answer(0, failure = ConnectException("offline"))
        assertEquals(ReportSender.Outcome.LATER, sender.send(report))
    }

    @Test
    fun anIncompatibleServerIsNotSentTheReport() {
        server.speaks("9.9.9")
        answer(200)
        assertEquals(ReportSender.Outcome.LATER, sender.send(report))
        assertEquals(0, server.calls(ApiEndpoint.FEEDBACK_REPORT))
    }
}
