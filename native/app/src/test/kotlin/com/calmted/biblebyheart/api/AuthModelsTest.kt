package com.calmted.biblebyheart.api

import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.ui.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AuthModelsTest {
    @Test
    fun anEditRequestSendsOnlyTheGivenFieldsInTheServersNames() {
        val request = EditUserRequest(
            uuid = "u1",
            appLanguage = AppLanguage.UKRAINIAN,
            birthDate = 946684800000,
            isProfilePublic = ProfileVisibility.REFERENCE_LINK_ONLY,
        )

        assertEquals(
            """{"uuid":"u1","appLanguage":"ua","birthDate":946684800000,"isProfilePublic":"reference_link_olny"}""",
            Json.encode(request.toJson()),
        )
    }

    @Test
    fun theEmailCodeRequestsUseTheServersNames() {
        assertEquals(
            """{"email":"a@b.c","appLanguage":"ua"}""",
            Json.encode(RequestEmailCodeRequest("a@b.c", AppLanguage.UKRAINIAN).toJson()),
        )
        assertEquals(
            """{"email":"a@b.c","code":"012345"}""",
            Json.encode(EmailCodeLoginRequest("a@b.c", "012345").toJson()),
        )
    }

    @Test
    fun aProviderSignInSendsAppleItsNonceAndCodeAndGoogleNeither() {
        assertEquals(
            """{"provider":"google","idToken":"t","appLanguage":"en"}""",
            Json.encode(OauthLoginRequest(OauthProvider.GOOGLE, "t", AppLanguage.ENGLISH).toJson()),
        )
        assertEquals(
            """{"provider":"apple","idToken":"t","nonce":"n","authorizationCode":"c"}""",
            Json.encode(OauthLoginRequest(OauthProvider.APPLE, "t", nonce = "n", authorizationCode = "c").toJson()),
        )
    }

    @Test
    fun answersAreReadFromTheServersJson() {
        assertEquals(
            LoginResponse("a", "r"),
            LoginResponse.from(Json.decode("""{"token":"a","refreshToken":"r"}""")),
        )
        assertEquals(
            RefreshTokenResponse("a2", "r2"),
            RefreshTokenResponse.from(Json.decode("""{"newAccessToken":"a2","refreshToken":"r2"}""")),
        )
    }

    @Test(expected = ApiFormatException::class)
    fun anAnswerMissingAFieldIsRefused() {
        LoginResponse.from(Json.decode("""{"token":"a"}"""))
    }

    @Test(expected = ApiFormatException::class)
    fun anAnswerThatIsNotAnObjectIsRefused() {
        LoginResponse.from(Json.decode("""["a","r"]"""))
    }

    @Test
    fun secretsStayOutOfTheTextForm() {
        val texts = listOf(
            LoginResponse("secret", "secret").toString(),
            OauthLoginRequest(OauthProvider.APPLE, "secret", nonce = "secret", authorizationCode = "secret").toString(),
            RequestEmailCodeRequest("secret").toString(),
            EmailCodeLoginRequest("secret", "secret").toString(),
            RefreshTokenRequest("secret", "secret").toString(),
            RefreshTokenResponse("secret", "secret").toString(),
        )
        texts.forEach { assertFalse(it, it.contains("secret")) }
    }
}
