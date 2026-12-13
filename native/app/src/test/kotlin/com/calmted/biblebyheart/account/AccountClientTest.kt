package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.api.Answer
import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.FakeServer
import com.calmted.biblebyheart.ui.AppLanguage
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountClientTest {
    private val server = FakeServer().also { it.speaks() }
    private val saved = mutableListOf<Session>()
    private val client = AccountClient(ApiClient("https://api.test/", server::open) { 1_000L }) { saved += it }

    private fun sentTo(endpoint: ApiEndpoint): String =
        server.opened.last { it.url.path == "/" + endpoint.path }.sent.toString(Charsets.UTF_8.name())

    @Test
    fun registerSendsTheFieldsAndReadsTheNewAccount() {
        server.answers[ApiEndpoint.CREATE_USER.path] = Answer(
            200,
            """{"uuid":"u-1","email":"a@b.c","userName":"Anna","userRights":"user","registrationDate":5,"isEmailConfirmed":0}""",
        )

        val result = client.register("Anna", "a@b.c", "secret-pass", AppLanguage.UKRAINIAN)

        assertEquals("u-1", (result as AccountResult.Done).value.uuid)
        assertTrue(sentTo(ApiEndpoint.CREATE_USER).contains(""""appLanguage":"ua""""))
    }

    @Test
    fun userInfoAsksWithTheAccessTokenAndReadsTheNameAndEmail() {
        server.answers[ApiEndpoint.GET_USER_DATA.path] = Answer(200, """{"uuid":"u-1","userName":"Anna","email":"a@b.c","passwordHash":"x"}""")

        val result = client.userInfo("access-1")

        assertEquals(AccountResult.Done(AccountSummary("Anna", "a@b.c")), result)
        assertEquals("Bearer access-1", server.opened.last().headers["Authorization"])
    }

    @Test
    fun removeSendsADeleteWithTheAccessTokenAndNoUserId() {
        server.answers[ApiEndpoint.REMOVE_USER.path] = Answer(200, "User was removed if existed")

        val result = client.remove("access-1")

        assertEquals(AccountResult.Done(Unit), result)
        val sent = server.opened.last { it.url.path == "/" + ApiEndpoint.REMOVE_USER.path }
        assertEquals("DELETE", sent.methodSent)
        assertEquals("Bearer access-1", sent.headers["Authorization"])
        assertEquals("{}", sent.sent.toString(Charsets.UTF_8.name()))
    }

    @Test
    fun aSignInKeepsTheTokens() {
        server.answers[ApiEndpoint.LOGIN.path] = Answer(200, """{"token":"access-1","refreshToken":"refresh-1"}""")

        client.logIn("a@b.c", "secret-pass")

        assertEquals(listOf(Session("access-1", "refresh-1")), saved)
    }

    @Test
    fun aGoogleSignInSendsTheTokenAndKeepsTheSession() {
        server.answers[ApiEndpoint.OAUTH_LOGIN.path] = Answer(200, """{"token":"access-1","refreshToken":"refresh-1"}""")

        val result = client.logInWithGoogle("google-token", AppLanguage.UKRAINIAN)

        assertTrue(result is AccountResult.Done)
        assertEquals("""{"provider":"google","idToken":"google-token","appLanguage":"ua"}""", sentTo(ApiEndpoint.OAUTH_LOGIN))
        assertEquals(listOf(Session("access-1", "refresh-1")), saved)
    }

    @Test
    fun aGoogleSignInTheServerRefusesKeepsNothing() {
        listOf(400, 401, 500, 502, 503).forEach { status ->
            server.answers[ApiEndpoint.OAUTH_LOGIN.path] = Answer(status, "Unable to login")

            assertEquals(AccountResult.Refused(status, "Unable to login"), client.logInWithGoogle("google-token", null))
        }
        assertTrue(saved.isEmpty())
    }

    @Test
    fun aGoogleSignInWithoutAnAnswerKeepsNothing() {
        server.answers[ApiEndpoint.OAUTH_LOGIN.path] = Answer(200, "", failure = IOException("offline"))

        assertTrue(client.logInWithGoogle("google-token", null) is AccountResult.Unavailable)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun aRefusedSignInKeepsNothingAndSaysWhy() {
        server.answers[ApiEndpoint.LOGIN.path] = Answer(401, "Wrong password")

        val result = client.logIn("a@b.c", "wrong")

        assertEquals(AccountResult.Refused(401, "Wrong password"), result)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun aSignInWithoutAnAnswerIsUnavailableNotAFailure() {
        server.answers[ApiEndpoint.LOGIN.path] = Answer(200, "", failure = IOException("offline"))

        val result = client.logIn("a@b.c", "secret-pass")

        assertTrue(result is AccountResult.Unavailable)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun anAnswerThatIsNotTheContractIsUnavailable() {
        server.answers[ApiEndpoint.LOGIN.path] = Answer(200, """{"token":"access-1"}""")

        assertTrue(client.logIn("a@b.c", "secret-pass") is AccountResult.Unavailable)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun aRefreshReplacesTheTokensWithTheNewPair() {
        server.answers[ApiEndpoint.REFRESH_TOKEN.path] = Answer(200, """{"newAccessToken":"access-2","refreshToken":"refresh-2"}""")

        val result = client.refresh(Session("access-1", "refresh-1"))

        assertEquals(AccountResult.Done(Session("access-2", "refresh-2")), result)
        assertEquals(listOf(Session("access-2", "refresh-2")), saved)
        assertTrue(sentTo(ApiEndpoint.REFRESH_TOKEN).contains(""""accessToken":"access-1""""))
    }

    @Test
    fun aFailedRefreshKeepsTheOldTokens() {
        server.answers[ApiEndpoint.REFRESH_TOKEN.path] = Answer(401, "Expired")

        assertEquals(AccountResult.Refused(401, "Expired"), client.refresh(Session("access-1", "refresh-1")))
        assertTrue(saved.isEmpty())
    }

    @Test
    fun aPasswordResetRequestSendsTheAddressOnly() {
        server.answers[ApiEndpoint.REQUEST_PASSWORD_RESET.path] = Answer(200, "")

        assertEquals(AccountResult.Done(Unit), client.requestPasswordReset("a@b.c"))
        assertEquals("""{"email":"a@b.c"}""", sentTo(ApiEndpoint.REQUEST_PASSWORD_RESET))
        assertTrue(saved.isEmpty())
    }

    @Test
    fun aPasswordResetConfirmationSendsTheCodeAndNewPassword() {
        server.answers[ApiEndpoint.CONFIRM_PASSWORD_RESET.path] = Answer(200, "")

        assertEquals(AccountResult.Done(Unit), client.confirmPasswordReset("123456", "new-secret"))
        assertEquals("""{"code":"123456","password":"new-secret"}""", sentTo(ApiEndpoint.CONFIRM_PASSWORD_RESET))
    }
}
