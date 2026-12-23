package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.ApiFormatException
import com.calmted.biblebyheart.api.ApiResult
import com.calmted.biblebyheart.api.EditUserRequest
import com.calmted.biblebyheart.api.EmailCodeLoginRequest
import com.calmted.biblebyheart.api.LoginResponse
import com.calmted.biblebyheart.api.OauthLoginRequest
import com.calmted.biblebyheart.api.OauthProvider
import com.calmted.biblebyheart.api.RefreshTokenRequest
import com.calmted.biblebyheart.api.RefreshTokenResponse
import com.calmted.biblebyheart.api.RequestEmailCodeRequest
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.sync.SyncAnswer
import com.calmted.biblebyheart.sync.SyncAsk
import com.calmted.biblebyheart.sync.SyncWire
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

    companion object {
        /** The reason of a call that needs a sign-in, made while nobody is signed in. */
        const val NOT_SIGNED_IN = "not signed in"
    }
}

/**
 * The account calls of bbh-api. [saveSession] receives the tokens of every sign-in and refresh,
 * so the tokens never pass through the caller. Blocking: run it on the task executor.
 */
class AccountClient(
    private val api: ApiClient,
    private val saveSession: (Session) -> Unit,
) {
    /**
     * Asks for a sign-in code to be sent to [email], the email written in [language]. The answer is
     * the same whether or not an account has the email.
     */
    fun requestEmailCode(email: String, language: AppLanguage?): AccountResult<Unit> =
        send(ApiEndpoint.REQUEST_EMAIL_CODE, RequestEmailCodeRequest(email, language).toJson()) { Unit }

    /**
     * Signs in with the [code] sent to [email] and keeps the session. The server makes the account,
     * its mails in [language], when the email has none.
     */
    fun logInWithEmailCode(email: String, code: String, language: AppLanguage?): AccountResult<LoginResponse> =
        openSession(ApiEndpoint.EMAIL_CODE_LOGIN, EmailCodeLoginRequest(email, code, language).toJson())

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

    /** Exchanges [session] for one with a new pair of tokens, its name and email the same, and keeps it. */
    fun refresh(session: Session): AccountResult<Session> {
        val result = send(
            ApiEndpoint.REFRESH_TOKEN,
            RefreshTokenRequest(session.accessToken, session.refreshToken).toJson(),
        ) { RefreshTokenResponse.from(Json.decode(it)) }
        return when (result) {
            is AccountResult.Done -> AccountResult.Done(
                session.copy(accessToken = result.value.newAccessToken, refreshToken = result.value.refreshToken).also(saveSession),
            )
            is AccountResult.Refused -> result
            is AccountResult.Unavailable -> result
        }
    }

    /** Makes [call] with the access token of [session]; a token that has expired is renewed and the call made once more. */
    fun <T> renewing(session: Session, call: (accessToken: String) -> AccountResult<T>): AccountResult<T> {
        val first = call(session.accessToken)
        if (first !is AccountResult.Refused || first.status != UNAUTHORIZED) return first
        return when (val fresh = refresh(session)) {
            is AccountResult.Done -> call(fresh.value.accessToken)
            is AccountResult.Refused -> fresh
            is AccountResult.Unavailable -> fresh
        }
    }

    /** The id, name and email the server keeps for the account of [accessToken]. */
    fun userInfo(accessToken: String): AccountResult<AccountInfo> = userData(accessToken) { members ->
        // The title is null in an account made before people had one.
        val title = (members["userTitle"] as? JsonString)?.value.orEmpty()
        AccountInfo(members.text("uuid"), AccountSummary(userName = AccountName.of(title, members.text("userName")), email = members.text("email")))
    }

    /** The id the server keeps for the account of [accessToken]: what the synced copies belong to. */
    fun accountId(accessToken: String): AccountResult<String> = userData(accessToken) { it.text("uuid") }

    /** Gives the account of [accessToken] the name [name]. */
    fun rename(accessToken: String, name: String): AccountResult<Unit> =
        when (val uuid = accountId(accessToken)) {
            is AccountResult.Done ->
                send(ApiEndpoint.EDIT_USER_DATA, EditUserRequest(uuid.value, userTitle = name).toJson(), accessToken = accessToken) { Unit }
            is AccountResult.Refused -> uuid
            is AccountResult.Unavailable -> uuid
        }

    private fun <T> userData(accessToken: String, read: (Map<String, JsonValue>) -> T): AccountResult<T> =
        send(ApiEndpoint.GET_USER_DATA, body = null, method = ApiClient.Method.GET, accessToken = accessToken) { body ->
            read((Json.decode(body) as? JsonObject)?.members ?: throw ApiFormatException("not an object"))
        }

    /** Ends the server session of [accessToken]. */
    fun logOut(accessToken: String): AccountResult<Unit> =
        send(ApiEndpoint.LOGOUT, JsonObject(emptyMap()), accessToken = accessToken) { Unit }

    /** Removes the account of [accessToken] from the server; only that account can be removed. */
    fun remove(accessToken: String): AccountResult<Unit> =
        send(ApiEndpoint.REMOVE_USER, JsonObject(emptyMap()), method = ApiClient.Method.DELETE, accessToken = accessToken) { Unit }

    /** One ask of the sync call, always for the account of [accessToken]. */
    fun sync(accessToken: String, ask: SyncAsk): AccountResult<SyncAnswer> =
        send(ApiEndpoint.SYNC_EXCHANGE, SyncWire.ask(ask), accessToken = accessToken) { SyncWire.answer(it, ask.log) }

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

    companion object {
        /** The status the API answers an expired or unknown access token with. */
        const val UNAUTHORIZED = 401
    }
}
