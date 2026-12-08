package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/**
 * The tokens of a signed-in account, with the name and email the server gave for it. They are kept
 * sealed on the phone, never in plain settings.
 */
data class Session(
    val accessToken: String,
    val refreshToken: String,
    val userName: String = "",
    val email: String = "",
) {
    fun toJson(): JsonObject = JsonObject(
        mapOf(
            "accessToken" to JsonString(accessToken),
            "refreshToken" to JsonString(refreshToken),
            "userName" to JsonString(userName),
            "email" to JsonString(email),
        ),
    )

    /** What the settings show of the account: never the tokens. */
    fun summary(): AccountSummary = AccountSummary(userName, email)

    /** Keeps the tokens out of logs and crash reports. */
    override fun toString(): String = "Session(accessToken=***, refreshToken=***)"

    companion object {
        /** Reads what [toJson] wrote; throws [IllegalArgumentException] for any other shape. */
        fun from(json: JsonValue): Session {
            val members = (json as? JsonObject)?.members ?: throw IllegalArgumentException("session is not an object")
            return Session(
                accessToken = members.text("accessToken"),
                refreshToken = members.text("refreshToken"),
                // Sessions sealed before the name and email were kept read as empty.
                userName = members.optionalText("userName"),
                email = members.optionalText("email"),
            )
        }

        private fun Map<String, JsonValue>.text(key: String): String =
            (this[key] as? JsonString)?.value ?: throw IllegalArgumentException("$key is not a string")

        private fun Map<String, JsonValue>.optionalText(key: String): String =
            (this[key] as? JsonString)?.value.orEmpty()
    }
}

/** The account as the settings show it. */
data class AccountSummary(val userName: String, val email: String)
