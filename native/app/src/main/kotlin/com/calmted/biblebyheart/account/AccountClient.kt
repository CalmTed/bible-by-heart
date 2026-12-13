package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.ApiFormatException
import com.calmted.biblebyheart.api.ApiResult
import com.calmted.biblebyheart.api.ConfirmPasswordResetRequest
import com.calmted.biblebyheart.api.CreateUserRequest
import com.calmted.biblebyheart.api.CreateUserResponse
import com.calmted.biblebyheart.api.LoginRequest
import com.calmted.biblebyheart.api.LoginResponse
import com.calmted.biblebyheart.api.OauthLoginRequest
import com.calmted.biblebyheart.api.OauthProvider
import com.calmted.biblebyheart.api.RefreshTokenRequest
import com.calmted.biblebyheart.api.RefreshTokenResponse
import com.calmted.biblebyheart.api.RequestPasswordResetRequest
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonException
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.ui.AppLanguage

/** How an account call ended. Refusals and missing answers are normal outcomes, never crashes. */
sealed interface AccountResult<out T> {
    data class Done<T>(val value: T) : AccountResult<T>

    /** The server refused the call; [message] is its text, shown to the person as guidance. */
    data class Refused(val status: Int, val message: String) : AccountResult<Nothing>

    /** No usable answer: offline, a timeout, a server this app does not speak, or a shape it does not know. */
    data class Unavailable(val reason: String) : AccountResult<Nothing>
}

/**
 * The account calls of bbh-api. [saveSession] receives the tokens of every sign-in and refresh,
 * so the tokens never pass through the caller. Blocking: run it on the task executor.
 */
class AccountClient(
    private val api: ApiClient,
    private val saveSession: (Session) -> Unit,
) {
    fun register(userName: String, email: String, password: String, language: AppLanguage?): AccountResult<CreateUserResponse> =
        send(ApiEndpoint.CREATE_USER, CreateUserRequest(userName, email, password, language).toJson()) {
            CreateUserResponse.from(Json.decode(it))
        }

    /** Signs in and keeps the session. [email] also accepts a user name. */
    fun logIn(email: String, password: String): AccountResult<LoginResponse> =
        openSession(ApiEndpoint.LOGIN, LoginRequest(email, password).toJson())

    /**
     * Signs in with the [idToken] Google made for this app and keeps the session. The server makes
     * the account when there is none, its mails in [language].
     */
    fun logInWithGoogle(idToken: String, language: AppLanguage?): AccountResult<LoginResponse> =
        openSession(ApiEndpoint.OAUTH_LOGIN, OauthLoginRequest(OauthProvider.GOOGLE, idToken, language).toJson())

    private fun openSession(endpoint: ApiEndpoint, body: JsonObject): AccountResult<LoginResponse> {
        val result = send(endpoint, body) { LoginResponse.from(Json.decode(it)) }
        if (result is AccountResult.Done) saveSession(Session(result.value.token, result.value.refreshToken))
        return result
    }

    /** Exchanges [session] for a new pair of tokens and keeps the new pair. */
    fun refresh(session: Session): AccountResult<Session> {
        val result = send(
            ApiEndpoint.REFRESH_TOKEN,
            RefreshTokenRequest(session.accessToken, session.refreshToken).toJson(),
        ) { RefreshTokenResponse.from(Json.decode(it)) }
        return when (result) {
            is AccountResult.Done -> AccountResult.Done(
                Session(result.value.newAccessToken, result.value.refreshToken).also(saveSession),
            )
            is AccountResult.Refused -> result
            is AccountResult.Unavailable -> result
        }
    }

    /** Asks for a reset code to be sent to [email]. The answer does not say whether the address has an account. */
    fun requestPasswordReset(email: String): AccountResult<Unit> =
        send(ApiEndpoint.REQUEST_PASSWORD_RESET, RequestPasswordResetRequest(email).toJson()) { Unit }

    /** Sets a new password with the code the person received. */
    fun confirmPasswordReset(code: String, password: String): AccountResult<Unit> =
        send(ApiEndpoint.CONFIRM_PASSWORD_RESET, ConfirmPasswordResetRequest(code, password).toJson()) { Unit }

    /** The name and email the server keeps for the account of [accessToken]. */
    fun userInfo(accessToken: String): AccountResult<AccountSummary> =
        send(ApiEndpoint.GET_USER_DATA, body = null, method = ApiClient.Method.GET, accessToken = accessToken) { body ->
            val members = (Json.decode(body) as? JsonObject)?.members ?: throw ApiFormatException("not an object")
            AccountSummary(userName = members.text("userName"), email = members.text("email"))
        }

    /** Ends the server session of [accessToken]. */
    fun logOut(accessToken: String): AccountResult<Unit> =
        send(ApiEndpoint.LOGOUT, JsonObject(emptyMap()), accessToken = accessToken) { Unit }

    /** Removes the account of [accessToken] from the server; only that account can be removed. */
    fun remove(accessToken: String): AccountResult<Unit> =
        send(ApiEndpoint.REMOVE_USER, JsonObject(emptyMap()), method = ApiClient.Method.DELETE, accessToken = accessToken) { Unit }

    private fun Map<String, JsonValue>.text(key: String): String =
        (this[key] as? JsonString)?.value ?: throw ApiFormatException("$key is not a string")

    private fun <T> send(
        endpoint: ApiEndpoint,
        body: JsonValue?,
        method: ApiClient.Method = ApiClient.Method.POST,
        accessToken: String? = null,
        read: (String) -> T,
    ): AccountResult<T> =
        when (val answer = api.call(method, endpoint, body, accessToken = accessToken)) {
            is ApiResult.Ok -> try {
                AccountResult.Done(read(answer.body))
            } catch (notJson: JsonException) {
                AccountResult.Unavailable("answer is not JSON")
            } catch (wrongShape: ApiFormatException) {
                AccountResult.Unavailable("answer has an unexpected shape")
            }
            is ApiResult.Refused -> AccountResult.Refused(answer.status, answer.message)
            is ApiResult.NoAnswer -> AccountResult.Unavailable(answer.reason)
            is ApiResult.Incompatible -> AccountResult.Unavailable("server speaks ${answer.serverVersion}")
        }
}
