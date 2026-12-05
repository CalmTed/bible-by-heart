package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.address.Address

/**
 * Passage text this device has fetched, by translation and address, never synced. A cache: the
 * text of a person's own passage lives in the passage itself, except an ESV passage's, whose text
 * lives only here, within the ESV limit, or is fetched again. Disk work: run it on the
 * [TaskExecutor], through [Storage].
 */
class PassageTextStore internal constructor(private val db: SQLiteDatabase, private val clock: () -> Long) {
    /** The kept text of [address] in [translationId], or null when it was never fetched. */
    fun get(translationId: String, address: Address): String? =
        // Arguments are bound as text. A column compares them as its own INTEGER type, but an
        // IFNULL expression has no type, so its argument is cast to compare as a number.
        db.rawQuery(
            "SELECT text FROM passage_texts WHERE translation_id = ? AND book = ? AND start_chapter = ? " +
                "AND start_verse = ? AND IFNULL(end_chapter, 0) = CAST(? AS INTEGER) " +
                "AND IFNULL(end_verse, 0) = CAST(? AS INTEGER)",
            arrayOf(
                translationId,
                address.book.toString(),
                address.startChapter.toString(),
                address.startVerse.toString(),
                (address.endChapter ?: 0).toString(),
                (address.endVerse ?: 0).toString(),
            ),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.string("text") else null }

    /** The addresses whose text is kept in [translationId], the earliest fetched first. */
    fun kept(translationId: String): List<Address> =
        db.rawQuery(
            "SELECT book, start_chapter, start_verse, end_chapter, end_verse FROM passage_texts " +
                "WHERE translation_id = ? ORDER BY fetched_at, rowid",
            arrayOf(translationId),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        Address(
                            book = cursor.int("book"),
                            startChapter = cursor.int("start_chapter"),
                            startVerse = cursor.int("start_verse"),
                            endChapter = cursor.intOrNull("end_chapter"),
                            endVerse = cursor.intOrNull("end_verse"),
                        ),
                    )
                }
            }
        }

    /** Drops the kept text of [address] in [translationId], if any. */
    fun drop(translationId: String, address: Address) {
        db.delete(
            "passage_texts",
            "translation_id = ? AND book = ? AND start_chapter = ? AND start_verse = ? " +
                "AND IFNULL(end_chapter, 0) = CAST(? AS INTEGER) AND IFNULL(end_verse, 0) = CAST(? AS INTEGER)",
            arrayOf(
                translationId,
                address.book.toString(),
                address.startChapter.toString(),
                address.startVerse.toString(),
                (address.endChapter ?: 0).toString(),
                (address.endVerse ?: 0).toString(),
            ),
        )
    }

    /** Keeps [text] as the text of [address] in [translationId], over any text kept before. */
    fun keep(translationId: String, address: Address, text: String) {
        val values = ContentValues().apply {
            put("translation_id", translationId)
            put("book", address.book)
            put("start_chapter", address.startChapter)
            put("start_verse", address.startVerse)
            put("end_chapter", address.endChapter)
            put("end_verse", address.endVerse)
            put("text", text)
            put("fetched_at", clock())
        }
        db.insertWithOnConflict("passage_texts", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
}
