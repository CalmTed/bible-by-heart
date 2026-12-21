package com.calmted.biblebyheart.api

import com.calmted.biblebyheart.BuildConfig
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import java.net.SocketTimeoutException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiClientTest {
    private val server = FakeServer()
    private var now = 1_000L
    private val client = ApiClient("https://api.test/", server::open) { now }

    private fun serverVersion(version: String) = server.speaks(version)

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
        server.answers[ApiEndpoint.EMAIL_CODE_LOGIN.path] = Answer(401, "Wrong or expired code")

        assertEquals(
            ApiResult.Refused(401, "Wrong or expired code"),
            client.call(ApiClient.Method.POST, ApiEndpoint.EMAIL_CODE_LOGIN, JsonObject(emptyMap())),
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
        assertEquals("BibleByHeart/${BuildConfig.VERSION_NAME} (Android)", sent.getRequestProperty("User-Agent"))
        assertEquals(false, sent.instanceFollowRedirects)
        assertEquals(body, Json.decode(sent.sent.toString(Charsets.UTF_8.name())))
    }

    @Test
    fun aQueryIsAddedToThePathEncoded() {
        serverVersion(ApiVersion.CURRENT)
        server.answers[ApiEndpoint.TRANSLATION_PASSAGE.path] = Answer(200, "{}")

        client.call(
            ApiClient.Method.GET,
            ApiEndpoint.TRANSLATION_PASSAGE,
            query = listOf("translationId" to "a b&c", "bookIndex" to "42"),
        )

        assertEquals(
            "https://api.test/api/translation/getPassage?translationId=a+b%26c&bookIndex=42",
            server.opened.last().url.toString(),
        )
    }

    @Test
    fun everyConnectionIsClosed() {
        serverVersion(ApiVersion.CURRENT)
        server.answers[ApiEndpoint.EMAIL_CODE_LOGIN.path] = Answer(401, "no")

        client.call(ApiClient.Method.POST, ApiEndpoint.EMAIL_CODE_LOGIN, JsonObject(emptyMap()))

        assertEquals(2, server.opened.size)
        assertTrue(server.opened.all { it.disconnected })
    }

    @Test(expected = IllegalArgumentException::class)
    fun aPlainHttpHostIsRefused() {
        ApiClient("http://api.test/")
    }

    @Test
    fun onlyTheLocalServerIsCalledByPlainHttp() {
        ApiClient(ApiHost.Server.LOCAL.url)
        for (lookalike in listOf("http://localhost:3901.api.test/", "http://localhost:39010/", "http://localhost/")) {
            assertTrue(lookalike, runCatching { ApiClient(lookalike) }.isFailure)
        }
    }
}
