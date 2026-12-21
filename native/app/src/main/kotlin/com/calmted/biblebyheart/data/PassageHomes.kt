package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.sync.SyncTwins

/**
 * Where each passage's tests count: a passage a sync joined into its twin counts them in the
 * passage it became ([SyncTwins.home]), so stats, levels, repeats and reminders find them there.
 * [into] holds each joined passage's id and the id it was joined into.
 */
class PassageHomes(private val into: Map<String, String>) {
    /** The passage [passageId]'s tests count in. */
    fun of(passageId: String): String = if (into.isEmpty()) passageId else SyncTwins.home(passageId) { into[it] }

    /** [passageIds] with every passage whose tests count in one of them, each once. */
    fun members(passageIds: Collection<String>): List<String> {
        if (into.isEmpty()) return passageIds.distinct()
        val wanted = passageIds.toSet()
        return (passageIds + into.keys.filter { of(it) in wanted }).distinct()
    }

    /** The passages whose tests count in another, by the passage they count in, that one first. */
    fun groups(): Map<String, List<String>> =
        into.keys.groupBy(::of).mapValues { (home, joined) -> listOf(home) + joined.filter { it != home } }

    companion object {
        /** The joins kept in [db]'s passages. */
        internal fun read(db: SQLiteDatabase): PassageHomes =
            db.rawQuery("SELECT id, joined_into FROM passages WHERE joined_into IS NOT NULL", null).use { cursor ->
                PassageHomes(buildMap { while (cursor.moveToNext()) put(cursor.getString(0), cursor.getString(1)) })
            }
    }
}
