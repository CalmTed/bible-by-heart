package com.calmted.biblebyheart.api

import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiClientTest {
    private class Answer(val status: Int, val body: String = "", val failure: IOException? = null)

    /** Stands in for the network: answers by path and keeps every connection it opened. */
    private class FakeServer {
        val answers = mutableMapOf<String, Answer>()
        val opened = mutableListOf<FakeConnection>()

        fun open(url: URL): HttpURLConnection {
            val answer = answers[url.path.removePrefix("/")] ?: Answer(404, "Not found")
            return FakeConnection(url, answer).also { opened += it }
        }

        fun calls(endpoint: ApiEndpoint) = opened.count { it.url.path == "/" + endpoint.path }
    }

    private class FakeConnection(url: URL, private val answer: Answer) : HttpURLConnection(url) {
        val sent = ByteArrayOutputStream()
        var disconnected = false

        override fun connect() = Unit
        override fun usingProxy() = false
        override fun disconnect() {
            disconnected = true
        }

        override fun getResponseCode(): Int {
            answer.failure?.let { throw it }
            return answer.status
        }

        override fun getInputStream(): InputStream =
            if (answer.status in 200..299) answer.body.byteInputStream() else throw IOException("status ${answer.status}")

        override fun getErrorStream(): InputStream? =
            if (answer.status in 200..299) null else answer.body.byteInputStream()

        override fun getOutputStream(): OutputStream = sent
    }

    private val server = FakeServer()
    private var now = 1_000L
    private val client = ApiClient("https://api.test/", server::open) { now }

    private fun serverVersion(version: String) {
        server.answers[ApiEndpoint.API_VERSION.path] = Answer(200, """{"version":"$version"}""")
    }

    @Test
    fun aCompatibleServerIsCalledAndItsAnswerReturned() {
        serverVersion(ApiVersion.CURRENT)
        server.answers[ApiEndpoint.HEALTHCHECK.path] = Answer(200, "OK")

        assertEquals(ApiResult.Ok("OK"), client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK))
        assertEquals(1, server.calls(ApiEndpoint.HEALTHCHECK))
    }

    @Test
    fun anIncompatibleServerIsNotCalled() {
        serverVersion("9.9.9")

        assertEquals(ApiResult.Incompatible("9.9.9"), client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK))
        assertEquals(0, server.calls(ApiEndpoint.HEALTHCHECK))
    }

    @Test
    fun theVersionIsAskedOnceAMinute() {
        serverVersion(ApiVersion.CURRENT)
        server.answers[ApiEndpoint.HEALTHCHECK.path] = Answer(200)

        client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK)
        now += ApiClient.VERSION_CHECK_INTERVAL_MS - 1
        client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK)
        assertEquals(1, server.calls(ApiEndpoint.API_VERSION))

        now += 1
        client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK)
        assertEquals(2, server.calls(ApiEndpoint.API_VERSION))
    }

    @Test
    fun aServerUpdatedToAnIncompatibleVersionIsNoticedAtTheNextCheck() {
        serverVersion(ApiVersion.CURRENT)
        server.answers[ApiEndpoint.HEALTHCHECK.path] = Answer(200)
        client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK)

        serverVersion("9.9.9")
        now += ApiClient.VERSION_CHECK_INTERVAL_MS

        assertEquals(ApiResult.Incompatible("9.9.9"), client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK))
    }

    @Test
    fun aVersionAnswerThatIsNotTheApisIsNoAnswerAndIsNotRemembered() {
        server.answers[ApiEndpoint.API_VERSION.path] = Answer(200, "<html>Sign in to the Wi-Fi</html>")

        val result = client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK)

        assertTrue(result is ApiResult.NoAnswer)
        assertEquals(0, server.calls(ApiEndpoint.HEALTHCHECK))
        serverVersion(ApiVersion.CURRENT)
        server.answers[ApiEndpoint.HEALTHCHECK.path] = Answer(200)
        assertEquals(ApiResult.Ok(""), client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK))
    }

    @Test
    fun beingOfflineIsNoAnswer() {
        server.answers[ApiEndpoint.API_VERSION.path] = Answer(0, failure = SocketTimeoutException("timed out"))

        assertTrue(client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK) is ApiResult.NoAnswer)
    }

    @Test
    fun aStatusOutside2xxIsRefusedWithTheServersText() {
        serverVersion(ApiVersion.CURRENT)
        server.answers[ApiEndpoint.LOGIN.path] = Answer(401, "Invalid email or password")

        assertEquals(
            ApiResult.Refused(401, "Invalid email or password"),
            client.call(ApiClient.Method.POST, ApiEndpoint.LOGIN, JsonObject(emptyMap())),
        )
    }

    @Test
    fun aFailingVersionCallIsReturnedAsItIs() {
        server.answers[ApiEndpoint.API_VERSION.path] = Answer(502, "Bad gateway")

        assertEquals(ApiResult.Refused(502, "Bad gateway"), client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK))
    }

    @Test
    fun aLongRefusalIsCut() {
        serverVersion(ApiVersion.CURRENT)
        server.answers[ApiEndpoint.HEALTHCHECK.path] = Answer(502, "<html>" + "x".repeat(10_000))

        val result = client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK)

        assertTrue(result is ApiResult.Refused && result.message.length == 500)
    }

    @Test
    fun anOversizedAnswerIsNoAnswer() {
        serverVersion(ApiVersion.CURRENT)
        server.answers[ApiEndpoint.HEALTHCHECK.path] = Answer(200, "x".repeat(5 * 1024 * 1024))

        assertTrue(client.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK) is ApiResult.NoAnswer)
    }

    @Test
    fun aBodyIsSentAsUtf8JsonWithTheMethodAndHeaders() {
        serverVersion(ApiVersion.CURRENT)
        server.answers[ApiEndpoint.EDIT_USER_DATA.path] = Answer(200, "User data updated")
        val body = JsonObject(mapOf("userTitle" to JsonString("Федір")))

        client.call(ApiClient.Method.POST, ApiEndpoint.EDIT_USER_DATA, body)

        val sent = server.opened.last()
        assertEquals("https://api.test/api/user/edit", sent.url.toString())
        assertEquals("POST", sent.requestMethod)
        assertEquals("application/json; charset=utf-8", sent.getRequestProperty("Content-Type"))
        assertEquals("application/json", sent.getRequestProperty("Accept"))
        assertEquals(false, sent.instanceFollowRedirects)
        assertEquals(body, Json.decode(sent.sent.toString(Charsets.UTF_8.name())))
    }

    @Test
    fun everyConnectionIsClosed() {
        serverVersion(ApiVersion.CURRENT)
        server.answers[ApiEndpoint.LOGIN.path] = Answer(401, "no")

        client.call(ApiClient.Method.POST, ApiEndpoint.LOGIN, JsonObject(emptyMap()))

        assertEquals(2, server.opened.size)
        assertTrue(server.opened.all { it.disconnected })
    }

    @Test(expected = IllegalArgumentException::class)
    fun aPlainHttpHostIsRefused() {
        ApiClient("http://api.test/")
    }
}
