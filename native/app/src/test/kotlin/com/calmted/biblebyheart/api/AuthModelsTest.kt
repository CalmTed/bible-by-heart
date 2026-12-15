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
    fun aCreateRequestNamesEnglishEn() {
        val json = CreateUserRequest("fedir", "a@b.c", "secret", AppLanguage.ENGLISH).toJson()

        assertEquals(
            """{"userName":"fedir","email":"a@b.c","password":"secret","appLanguage":"en"}""",
            Json.encode(json),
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
    fun answersAreReadFromTheServersJson() {
        assertEquals(
            LoginResponse("a", "r"),
            LoginResponse.from(Json.decode("""{"token":"a","refreshToken":"r"}""")),
        )
        assertEquals(
            RefreshTokenResponse("a2", "r2"),
            RefreshTokenResponse.from(Json.decode("""{"newAccessToken":"a2","refreshToken":"r2"}""")),
        )
        assertEquals(
            CreateUserResponse("u1", "a@b.c", "fedir", "free", 1700000000000, 0),
            CreateUserResponse.from(
                Json.decode(
                    """{"uuid":"u1","email":"a@b.c","userName":"fedir","userRights":"free",""" +
                        """"registrationDate":1700000000000,"isEmailConfirmed":0}""",
                ),
            ),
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
            LoginRequest("a@b.c", "secret").toString(),
            LoginResponse("secret", "secret").toString(),
            OauthLoginRequest(OauthProvider.GOOGLE, "secret").toString(),
            RequestEmailCodeRequest("secret").toString(),
            EmailCodeLoginRequest("secret", "secret").toString(),
            RefreshTokenRequest("secret", "secret").toString(),
            RefreshTokenResponse("secret", "secret").toString(),
            CreateUserRequest("fedir", "secret", "secret").toString(),
            CreateUserResponse("u1", "secret", "fedir", "free", 0, 0).toString(),
            EditUserRequest("u1", password = "secret").toString(),
            ConfirmPasswordResetRequest("secret", "secret").toString(),
        )
        texts.forEach { assertFalse(it, it.contains("secret")) }
    }
}
