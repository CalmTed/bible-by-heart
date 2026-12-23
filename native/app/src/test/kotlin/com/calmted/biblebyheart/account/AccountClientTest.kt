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
    fun aCodeRequestSendsTheEmailAndLanguageAndKeepsNothing() {
        server.answers[ApiEndpoint.REQUEST_EMAIL_CODE.path] = Answer(200, """{"sent":true}""")

        assertEquals(AccountResult.Done(Unit), client.requestEmailCode("a@b.c", AppLanguage.UKRAINIAN))
        assertEquals("""{"email":"a@b.c","appLanguage":"ua"}""", sentTo(ApiEndpoint.REQUEST_EMAIL_CODE))
        assertTrue(saved.isEmpty())
    }

    @Test
    fun aCodeRequestTooSoonIsRefusedWithItsStatus() {
        server.answers[ApiEndpoint.REQUEST_EMAIL_CODE.path] = Answer(429, "A code was sent a moment ago")

        val result = client.requestEmailCode("a@b.c", null)

        assertEquals(429, (result as AccountResult.Refused).status)
    }

    @Test
    fun userInfoAsksWithTheAccessTokenAndReadsTheIdNameAndEmail() {
        server.answers[ApiEndpoint.GET_USER_DATA.path] = Answer(200, """{"uuid":"u-1","userName":"Anna","email":"a@b.c","passwordHash":"x"}""")

        val result = client.userInfo("access-1")

        assertEquals(AccountResult.Done(AccountInfo("u-1", AccountSummary("Anna", "a@b.c"))), result)
        assertEquals("Bearer access-1", server.opened.last().headers["Authorization"])
    }

    @Test
    fun theTitleAPersonChoseIsTheNameShown() {
        server.answers[ApiEndpoint.GET_USER_DATA.path] = Answer(200, """{"uuid":"u-1","userName":"Anna","userTitle":"Анна Марія","email":"a@b.c"}""")

        assertEquals(AccountResult.Done(AccountInfo("u-1", AccountSummary("Анна Марія", "a@b.c"))), client.userInfo("access-1"))
    }

    @Test
    fun anAccountWithoutATitleIsShownByItsUserName() {
        listOf("""""""", "null", """"  """").forEach { title ->
            server.answers[ApiEndpoint.GET_USER_DATA.path] =
                Answer(200, """{"uuid":"u-1","userName":"Anna","userTitle":$title,"email":"a@b.c"}""")

            assertEquals(AccountResult.Done(AccountInfo("u-1", AccountSummary("Anna", "a@b.c"))), client.userInfo("access-1"))
        }
    }

    @Test
    fun aNewNameIsSentAsTheTitleOfTheTokensOwnAccount() {
        server.answers[ApiEndpoint.GET_USER_DATA.path] = Answer(200, """{"uuid":"u-1","userName":"Anna","email":"a@b.c"}""")
        server.answers[ApiEndpoint.EDIT_USER_DATA.path] = Answer(200, "User data updated")

        assertEquals(AccountResult.Done(Unit), client.rename("access-1", "Оля"))
        assertEquals("""{"uuid":"u-1","userTitle":"Оля"}""", sentTo(ApiEndpoint.EDIT_USER_DATA))
        assertEquals("Bearer access-1", server.opened.last().headers["Authorization"])
    }

    @Test
    fun aNameTheServerRefusesOrDoesNotAnswerIsNotDone() {
        server.answers[ApiEndpoint.GET_USER_DATA.path] = Answer(200, """{"uuid":"u-1","userName":"Anna","email":"a@b.c"}""")
        server.answers[ApiEndpoint.EDIT_USER_DATA.path] = Answer(400, "[]")
        assertEquals(400, (client.rename("access-1", "ab") as AccountResult.Refused).status)

        server.answers[ApiEndpoint.GET_USER_DATA.path] = Answer(200, "", failure = IOException("offline"))
        assertTrue(client.rename("access-1", "Anna B") is AccountResult.Unavailable)
        assertEquals(1, server.calls(ApiEndpoint.EDIT_USER_DATA))
    }

    @Test
    fun aRefreshKeepsTheAccountsNameAndEmail() {
        server.answers[ApiEndpoint.REFRESH_TOKEN.path] = Answer(200, """{"newAccessToken":"access-2","refreshToken":"refresh-2"}""")

        client.refresh(Session("access-1", "refresh-1", userName = "Anna", email = "a@b.c"))

        assertEquals(listOf(Session("access-2", "refresh-2", userName = "Anna", email = "a@b.c")), saved)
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
        server.answers[ApiEndpoint.EMAIL_CODE_LOGIN.path] = Answer(200, """{"token":"access-1","refreshToken":"refresh-1"}""")

        client.logInWithEmailCode("a@b.c", "123456", AppLanguage.ENGLISH)

        assertEquals(listOf(Session("access-1", "refresh-1")), saved)
        assertEquals("""{"email":"a@b.c","code":"123456","appLanguage":"en"}""", sentTo(ApiEndpoint.EMAIL_CODE_LOGIN))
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
        server.answers[ApiEndpoint.EMAIL_CODE_LOGIN.path] = Answer(401, "Wrong or expired code")

        val result = client.logInWithEmailCode("a@b.c", "000000", null)

        assertEquals(AccountResult.Refused(401, "Wrong or expired code"), result)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun aSignInWithoutAnAnswerIsUnavailableNotAFailure() {
        server.answers[ApiEndpoint.EMAIL_CODE_LOGIN.path] = Answer(200, "", failure = IOException("offline"))

        val result = client.logInWithEmailCode("a@b.c", "123456", null)

        assertTrue(result is AccountResult.Unavailable)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun anAnswerThatIsNotTheContractIsUnavailable() {
        server.answers[ApiEndpoint.EMAIL_CODE_LOGIN.path] = Answer(200, """{"token":"access-1"}""")

        assertTrue(client.logInWithEmailCode("a@b.c", "123456", null) is AccountResult.Unavailable)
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
}
