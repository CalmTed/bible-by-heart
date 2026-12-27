package com.calmted.biblebyheart.api

import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.ui.AppLanguage

/*
 * The bodies of the account calls, as they cross the network. Mirrors the bbh-shared contract
 * package; the field names are the server's. Requests turn into JSON, answers are read from it
 * and refuse a shape they do not expect with [ApiFormatException].
 */

/** An answer whose JSON does not have the shape the contract promises. */
class ApiFormatException(reason: String) : Exception(reason)

/** Who may see an account's profile. */
enum class ProfileVisibility(val wire: String) {
    PRIVATE("private"),
    REFERENCE_LINK_ONLY("reference_link_olny"),
    PUBLIC("public"),
}

/** Who may see an account's learning data. */
enum class DataVisibility(val wire: String) {
    PRIVATE("private"),
    PUBLIC("public"),
}

/** A login provider the server knows. */
enum class OauthProvider(val wire: String) {
    GOOGLE("google"),
    APPLE("apple"),
}

/**
 * [OAUTH_LOGIN][ApiEndpoint.OAUTH_LOGIN], answered with a [LoginResponse]; [idToken] is what the provider made on this phone.
 * Apple's also carry the [nonce] the token was asked over and the one-time [authorizationCode].
 */
data class OauthLoginRequest(
    val provider: OauthProvider,
    val idToken: String,
    val appLanguage: AppLanguage? = null,
    val nonce: String? = null,
    val authorizationCode: String? = null,
) {
    fun toJson(): JsonObject = jsonOf(
        "provider" to JsonString(provider.wire),
        "idToken" to JsonString(idToken),
        "nonce" to nonce?.let(::JsonString),
        "authorizationCode" to authorizationCode?.let(::JsonString),
        "appLanguage" to appLanguage?.let { JsonString(it.wire) },
    )

    /** Keeps the token, nonce and code out of logs and crash reports. */
    override fun toString(): String =
        "OauthLoginRequest(provider=$provider, idToken=***, appLanguage=$appLanguage, nonce=***, authorizationCode=***)"
}

/**
 * [REQUEST_EMAIL_CODE][ApiEndpoint.REQUEST_EMAIL_CODE]: a six-digit sign-in code is sent to [email],
 * written in [appLanguage]; answered with 429 and Retry-After when one went out less than a minute ago.
 */
data class RequestEmailCodeRequest(val email: String, val appLanguage: AppLanguage? = null) {
    fun toJson(): JsonObject = jsonOf(
        "email" to JsonString(email),
        "appLanguage" to appLanguage?.let { JsonString(it.wire) },
    )

    override fun toString(): String = "RequestEmailCodeRequest(email=***, appLanguage=$appLanguage)"
}

/**
 * [EMAIL_CODE_LOGIN][ApiEndpoint.EMAIL_CODE_LOGIN], answered with a [LoginResponse]: signs in with the
 * code sent to [email], making the account on the first sign-in.
 */
data class EmailCodeLoginRequest(val email: String, val code: String, val appLanguage: AppLanguage? = null) {
    fun toJson(): JsonObject = jsonOf(
        "email" to JsonString(email),
        "code" to JsonString(code),
        "appLanguage" to appLanguage?.let { JsonString(it.wire) },
    )

    /** Keeps the code out of logs and crash reports. */
    override fun toString(): String = "EmailCodeLoginRequest(email=***, code=***, appLanguage=$appLanguage)"
}

data class LoginResponse(val token: String, val refreshToken: String) {
    override fun toString(): String = "LoginResponse(token=***, refreshToken=***)"

    companion object {
        fun from(json: JsonValue): LoginResponse {
            val members = json.members()
            return LoginResponse(token = members.string("token"), refreshToken = members.string("refreshToken"))
        }
    }
}

/** [REFRESH_TOKEN][ApiEndpoint.REFRESH_TOKEN] */
data class RefreshTokenRequest(val accessToken: String, val refreshToken: String) {
    fun toJson(): JsonObject =
        jsonOf("accessToken" to JsonString(accessToken), "refreshToken" to JsonString(refreshToken))

    override fun toString(): String = "RefreshTokenRequest(accessToken=***, refreshToken=***)"
}

data class RefreshTokenResponse(val newAccessToken: String, val refreshToken: String) {
    override fun toString(): String = "RefreshTokenResponse(newAccessToken=***, refreshToken=***)"

    companion object {
        fun from(json: JsonValue): RefreshTokenResponse {
            val members = json.members()
            return RefreshTokenResponse(
                newAccessToken = members.string("newAccessToken"),
                refreshToken = members.string("refreshToken"),
            )
        }
    }
}

/** [EDIT_USER_DATA][ApiEndpoint.EDIT_USER_DATA]; only the fields given are changed. */
data class EditUserRequest(
    val uuid: String,
    val appLanguage: AppLanguage? = null,
    val userTitle: String? = null,
    val birthDate: Long? = null,
    val isProfilePublic: ProfileVisibility? = null,
    val isDataPublic: DataVisibility? = null,
    val friends: String? = null,
    val blockedUsers: String? = null,
) {
    fun toJson(): JsonObject = jsonOf(
        "uuid" to JsonString(uuid),
        "appLanguage" to appLanguage?.let { JsonString(it.wire) },
        "userTitle" to userTitle?.let(::JsonString),
        "birthDate" to birthDate?.let(::JsonInteger),
        "isProfilePublic" to isProfilePublic?.let { JsonString(it.wire) },
        "isDataPublic" to isDataPublic?.let { JsonString(it.wire) },
        "friends" to friends?.let(::JsonString),
        "blockedUsers" to blockedUsers?.let(::JsonString),
    )

    override fun toString(): String =
        "EditUserRequest(uuid=$uuid, appLanguage=$appLanguage, " +
            "userTitle=$userTitle, birthDate=$birthDate, isProfilePublic=$isProfilePublic, " +
            "isDataPublic=$isDataPublic, friends=$friends, blockedUsers=$blockedUsers)"
}

/**
 * The server's name for an interface language. The server predates the interface's own codes
 * and names Ukrainian "ua".
 */
private val AppLanguage.wire: String
    get() = when (this) {
        AppLanguage.ENGLISH -> "en"
        AppLanguage.UKRAINIAN -> "ua"
    }

/** An object of the given members, leaving out the absent ones. */
private fun jsonOf(vararg members: Pair<String, JsonValue?>): JsonObject =
    JsonObject(members.mapNotNull { (key, value) -> value?.let { key to it } }.toMap())

private fun JsonValue.members(): JsonObject = this as? JsonObject ?: throw ApiFormatException("not an object")

private fun JsonObject.string(key: String): String =
    (this[key] as? JsonString)?.value ?: throw ApiFormatException("$key is not a string")
