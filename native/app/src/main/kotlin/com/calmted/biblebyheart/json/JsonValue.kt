package com.calmted.biblebyheart.json

/**
 * A JSON value. [Json] turns text into these and these into text.
 *
 * Whole numbers and fractions are separate kinds so a whole number (an epoch millisecond, an
 * index) comes back exactly as it was written; a double cannot hold every [Long].
 */
sealed interface JsonValue

data object JsonNull : JsonValue

data class JsonBoolean(val value: Boolean) : JsonValue

/** A number written without a fraction or an exponent that fits in a [Long]. */
data class JsonInteger(val value: Long) : JsonValue

/** Any other number. JSON has no NaN or infinity, so neither is accepted. */
data class JsonDecimal(val value: Double) : JsonValue {
    init {
        require(value.isFinite()) { "JSON has no $value" }
    }
}

data class JsonString(val value: String) : JsonValue

data class JsonArray(val items: List<JsonValue>) : JsonValue

/** An object; its members keep the order they were written or put in. */
data class JsonObject(val members: Map<String, JsonValue>) : JsonValue {
    operator fun get(key: String): JsonValue? = members[key]
}
