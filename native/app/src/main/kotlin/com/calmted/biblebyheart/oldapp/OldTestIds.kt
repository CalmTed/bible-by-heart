package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.data.HistoryEntry

/**
 * The ids of tests moved from the old app, made from what they hold rather than at random: "old-",
 * when the test finished, "-" and its level, and "-n" for the n-th earlier test of the list that
 * shares both. So one old history moved on two phones gives the same ids, and its tests never
 * count twice once the phones sync. The database's migration gives tests moved before the same.
 */
object OldTestIds {
    fun of(history: List<HistoryEntry>): List<HistoryEntry> {
        val seen = HashMap<String, Int>()
        return history.map { entry ->
            val base = "old-${entry.createdAt}-${entry.level.code}"
            val earlier = seen.getOrDefault(base, 0)
            seen[base] = earlier + 1
            entry.copy(id = if (earlier == 0) base else "$base-$earlier")
        }
    }
}
