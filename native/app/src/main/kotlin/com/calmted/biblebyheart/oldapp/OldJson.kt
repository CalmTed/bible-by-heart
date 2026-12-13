package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

// Reading the old JSON, each kind checked; `at` names the place for the report. A member that
// is missing and one that is `null` are the same to the old app, so they are the same here.

internal fun JsonValue.obj(at: String): JsonObject = this as? JsonObject ?: throw OldStateException("$at: not an object")

internal fun JsonValue.list(at: String): List<JsonValue> = (this as? JsonArray)?.items ?: throw OldStateException("$at: not a list")

internal fun JsonValue.long(at: String): Long = (this as? JsonInteger)?.value ?: throw OldStateException("$at: not a whole number: $this")

internal fun JsonValue.string(at: String): String = (this as? JsonString)?.value ?: throw OldStateException("$at: not a text: $this")

internal fun JsonObject.present(key: String): JsonValue? = this[key]?.takeIf { it != JsonNull }

internal fun JsonObject.need(key: String, at: String): JsonValue = present(key) ?: throw OldStateException("$at: no $key")

internal fun JsonObject.obj(key: String, at: String): JsonObject = need(key, at).obj("$at.$key")

internal fun JsonObject.objOrNull(key: String, at: String): JsonObject? = present(key)?.obj("$at.$key")

internal fun JsonObject.list(key: String, at: String): List<JsonValue> = need(key, at).list("$at.$key")

internal fun JsonObject.listOrNull(key: String, at: String): List<JsonValue>? = present(key)?.list("$at.$key")

internal fun JsonObject.long(key: String, at: String): Long = need(key, at).long("$at.$key")

internal fun JsonObject.longOrNull(key: String, at: String): Long? = present(key)?.long("$at.$key")

internal fun JsonObject.string(key: String, at: String): String = need(key, at).string("$at.$key")

internal fun JsonObject.stringOrNull(key: String, at: String): String? = present(key)?.string("$at.$key")

internal fun JsonObject.booleanOrNull(key: String, at: String): Boolean? =
    present(key)?.let { (it as? JsonBoolean)?.value ?: throw OldStateException("$at.$key: not true or false: $it") }
