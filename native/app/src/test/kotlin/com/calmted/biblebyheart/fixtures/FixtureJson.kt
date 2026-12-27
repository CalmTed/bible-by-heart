package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/** Short builders for the fixture cases. */
internal fun obj(vararg members: Pair<String, JsonValue>) = JsonObject(linkedMapOf(*members))

internal fun str(value: String?): JsonValue = value?.let(::JsonString) ?: JsonNull

internal fun int(value: Int?): JsonValue = value?.let { JsonInteger(it.toLong()) } ?: JsonNull

internal fun bool(value: Boolean) = JsonBoolean(value)

internal fun ints(values: List<Int>) = JsonArray(values.map { JsonInteger(it.toLong()) })

internal fun strings(values: List<String>) = JsonArray(values.map(::JsonString))
