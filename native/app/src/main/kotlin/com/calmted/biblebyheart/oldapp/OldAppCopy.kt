package com.calmted.biblebyheart.oldapp

/**
 * The old app's rolling daily copy of its state. It was written at the first change a day or
 * more after the copy before, so anything the person did after the copy and lost with the
 * newer data happened within a day of it. A move from the copy keeps the day streak by
 * counting that time as trained.
 */
object OldAppCopy {
    const val DAY_MS = 24L * 60 * 60 * 1000

    /** The time a streak counts as trained after a move from the copy: up to a day after the copy, never past the move. */
    fun keptSpan(copiedAt: Long, movedAt: Long): LongRange =
        copiedAt..minOf(copiedAt + DAY_MS, maxOf(copiedAt, movedAt))
}
