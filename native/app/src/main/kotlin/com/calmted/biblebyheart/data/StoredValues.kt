package com.calmted.biblebyheart.data

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/**
 * A stored record that cannot be read back as what the app writes. The app never writes one, so
 * it means a damaged file or a record from a newer app version; it is reported, never guessed at.
 */
class StoredDataException(message: String) : IllegalStateException(message)

/** [value], or a [StoredDataException] naming [what] when it is missing. */
internal fun <T : Any> stored(value: T?, what: String): T = value ?: throw StoredDataException("unreadable $what")

// Reading a row's columns by name. sqlite gives no error for a NULL read as a number, so the
// non-null readers check it.

internal fun Cursor.string(column: String): String = stringOrNull(column) ?: throw StoredDataException("$column is null")

internal fun Cursor.stringOrNull(column: String): String? =
    getColumnIndexOrThrow(column).let { if (isNull(it)) null else getString(it) }

internal fun Cursor.long(column: String): Long = longOrNull(column) ?: throw StoredDataException("$column is null")

internal fun Cursor.longOrNull(column: String): Long? =
    getColumnIndexOrThrow(column).let { if (isNull(it)) null else getLong(it) }

internal fun Cursor.int(column: String): Int = intOrNull(column) ?: throw StoredDataException("$column is null")

internal fun Cursor.intOrNull(column: String): Int? =
    getColumnIndexOrThrow(column).let { if (isNull(it)) null else getInt(it) }

internal fun Cursor.boolean(column: String): Boolean = int(column) != 0

/**
 * Lists of ids in a part's row are joined by commas: a random id never holds one, and the
 * list stays readable in the table. An empty list is the empty text.
 */
internal object IdList {
    fun join(ids: List<String>): String {
        ids.forEach { require(it.isNotEmpty() && ',' !in it) { "an id in a list is not empty and has no comma: '$it'" } }
        return ids.joinToString(",")
    }

    fun split(text: String): List<String> = if (text.isEmpty()) emptyList() else text.split(',')
}

// Reading stored JSON, each kind checked.

internal fun JsonValue.asString(): String = (this as? JsonString)?.value ?: throw StoredDataException("not a string: $this")

internal fun JsonValue.asStringOrNull(): String? = if (this == JsonNull) null else asString()

internal fun JsonValue.asBoolean(): Boolean = (this as? JsonBoolean)?.value ?: throw StoredDataException("not a boolean: $this")

internal fun JsonValue.asLong(): Long = (this as? JsonInteger)?.value ?: throw StoredDataException("not a whole number: $this")

internal fun JsonValue.asInt(): Int {
    val value = asLong()
    if (value !in Int.MIN_VALUE..Int.MAX_VALUE) throw StoredDataException("too large: $value")
    return value.toInt()
}

internal fun JsonValue.asArray(): List<JsonValue> = (this as? JsonArray)?.items ?: throw StoredDataException("not a list: $this")

internal fun JsonValue.asObject(): JsonObject = this as? JsonObject ?: throw StoredDataException("not an object: $this")

internal fun JsonObject.required(key: String): JsonValue = this[key] ?: throw StoredDataException("no '$key' in $this")

internal fun String?.toJson(): JsonValue = if (this == null) JsonNull else JsonString(this)

/** Runs [work] in one transaction, which may sit inside another: if it throws, none of its writes are kept. */
internal fun <R> SQLiteDatabase.inTransaction(work: () -> R): R {
    beginTransaction()
    try {
        return work().also { setTransactionSuccessful() }
    } finally {
        endTransaction()
    }
}
