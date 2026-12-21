package com.calmted.biblebyheart.data

/**
 * Counts the records written on this phone that a sync sends: passages, tags, train modes and
 * settings. Tests are not counted: they sync after the training, never during it. What a sync
 * itself writes is not counted, as it goes through other calls.
 */
class LocalWrites {
    @Volatile
    var count: Long = 0
        private set

    fun add() {
        count++
    }
}
