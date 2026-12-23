package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/**
 * The tokens of a signed-in account, with the name it is shown by ([AccountName.of]) and its email.
 * They are kept sealed on the phone, never in plain settings.
 */
data class Session(
    val accessToken: String,
    val refreshToken: String,
    val userName: String = "",
    val email: String = "",
    /** The account's id on the server, what the synced copies belong to; empty while the phone has not learned it. */
    val accountId: String = "",
) {
    fun toJson(): JsonObject = JsonObject(
        mapOf(
            "accessToken" to JsonString(accessToken),
            "refreshToken" to JsonString(refreshToken),
            "userName" to JsonString(userName),
            "email" to JsonString(email),
            "accountId" to JsonString(accountId),
        ),
    )

    /** What the settings show of the account: never the tokens. */
    fun summary(): AccountSummary = AccountSummary(userName, email)

    /** This account with [known] as its name and email. */
    fun with(known: AccountSummary): Session = copy(userName = known.userName, email = known.email)

    /** This account with what the server keeps of it. */
    fun with(known: AccountInfo): Session = with(known.summary).copy(accountId = known.id)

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
                accountId = members.optionalText("accountId"),
            )
        }

        private fun Map<String, JsonValue>.text(key: String): String =
            (this[key] as? JsonString)?.value ?: throw IllegalArgumentException("$key is not a string")

        private fun Map<String, JsonValue>.optionalText(key: String): String =
            (this[key] as? JsonString)?.value.orEmpty()
    }
}

/** What the server keeps of an account: its [id] and what the screens show of it. */
data class AccountInfo(val id: String, val summary: AccountSummary)

/** The account as the screens show it. Either part is empty while the server has not told it. */
data class AccountSummary(val userName: String, val email: String) {
    /** The email with half of its name hidden; empty when it is not known. */
    val hiddenEmail: String get() = AccountName.hiddenEmail(email)

    /** What names the account: its name, else its half-hidden email, else null, for the caller's own word. */
    val shownName: String? get() = userName.ifEmpty { hiddenEmail }.ifEmpty { null }

    /** The letter in the account's picture: the first letter or digit of its name, else of its email; empty when there is none. */
    val initial: String
        get() = (userName + email).firstOrNull(Char::isLetterOrDigit)?.uppercase().orEmpty()
}
