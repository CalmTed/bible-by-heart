package com.calmted.biblebyheart.sync

/** A change a phone sends; [mark] is a random id made when it is sent. */
data class SyncChange(val mark: String, val record: SyncRecord)

/** A change as the server numbered it. */
data class SyncNumbered(val number: Long, val change: SyncChange)

/** One ask of the sync call: the changes of one log, after the last number the phone has seen. */
data class SyncAsk(val log: SyncLog, val after: Long, val sum: String?, val changes: List<SyncChange>)

sealed interface SyncAnswer {
    /** Nothing was newer than the ask's number: every change went in, numbered up to [upTo]. */
    data class Taken(val upTo: Long) : SyncAnswer

    /** Something was newer, so nothing was taken: a page of it and how many [left]; the last page carries the [sum]. */
    data class Newer(val upTo: Long, val left: Long, val changes: List<SyncNumbered>, val sum: String?) : SyncAnswer

    /** The phone and the server know different things: forget the number and the copies, ask from 0. */
    data object StartOver : SyncAnswer
}
