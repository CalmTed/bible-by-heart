package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/** The tokens of a signed-in account. They are kept sealed on the phone, never in plain settings. */
data class Session(val accessToken: String, val refreshToken: String) {
    fun toJson(): JsonObject = JsonObject(
        mapOf("accessToken" to JsonString(accessToken), "refreshToken" to JsonString(refreshToken)),
    )

    /** Keeps the tokens out of logs and crash reports. */
    override fun toString(): String = "Session(accessToken=***, refreshToken=***)"

    companion object {
        /** Reads what [toJson] wrote; throws [IllegalArgumentException] for any other shape. */
        fun from(json: JsonValue): Session {
            val members = (json as? JsonObject)?.members ?: throw IllegalArgumentException("session is not an object")
            return Session(accessToken = members.text("accessToken"), refreshToken = members.text("refreshToken"))
        }

        private fun Map<String, JsonValue>.text(key: String): String =
            (this[key] as? JsonString)?.value ?: throw IllegalArgumentException("$key is not a string")
    }
}
