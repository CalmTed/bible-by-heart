package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.SerialQueue
import com.calmted.biblebyheart.data.Storage

/** What a training session stores as it goes: each finished test, a step back, and its end. */
sealed interface TrainingResults {
    /** A test answered right, with every error made on the way, as [entry]. */
    data class Done(val entry: HistoryEntry) : TrainingResults

    /** A test left for the level below, as [entry], its passage now [passage]. */
    data class SteppedBack(val entry: HistoryEntry, val passage: Passage) : TrainingResults

    /** The session over, finished or left, having trained the passages [passageIds]. */
    data class Ended(val passageIds: Set<String>) : TrainingResults

    companion object {
        /** The log tag a [result] is kept under: its history entries under the history, a session's end under training. */
        fun logTag(result: TrainingResults): String = when (result) {
            is Done, is SteppedBack -> Storage.HISTORY_TAG
            is Ended -> Storage.TRAINING_TAG
        }

        /** The device-log event kept once [result] is stored. */
        fun logMessage(result: TrainingResults): String = when (result) {
            is Done -> "test kept"
            is SteppedBack -> "step back kept"
            is Ended -> "session ended"
        }

        /**
         * Stores [result] at [now]: a test into the history, a step back with the passage's new
         * levels, and at the end the levels each trained passage has earned. Disk work: run it
         * through [Storage].
         */
        fun store(parts: Storage.Parts, result: TrainingResults, now: Long) {
            when (result) {
                is Done -> parts.history.append(result.entry)
                is SteppedBack -> parts.inTransaction {
                    parts.history.append(result.entry)
                    val saved = parts.passages.get(result.passage.id) ?: return@inTransaction
                    parts.passages.save(SessionLevels.stepBack(saved, result.passage.level))
                }
                is Ended -> {
                    val autoLevelUp = parts.settings.read().autoLevelUp
                    val history = parts.history.all()
                    parts.inTransaction {
                        for (id in result.passageIds) {
                            val saved = parts.passages.get(id) ?: continue
                            val after = SessionLevels.afterSession(saved, history, autoLevelUp, now)
                            if (after != saved) parts.passages.save(after)
                        }
                    }
                }
            }
        }
    }

    /**
     * Stores results one after another, in the order they come, so a session's end sees every
     * test stored before it. [store] runs one off the main thread and calls back on it once done.
     */
    class Queue(private val store: (TrainingResults, onStored: () -> Unit) -> Unit) {
        private val serial = SerialQueue()

        /** Stores [result] once the results before it are stored. Called on the main thread. */
        fun add(result: TrainingResults) = serial.add { onDone -> store(result, onDone) }

        /**
         * Runs [then] once every result added before it is stored, such as a summary read after a
         * session's end. Called on the main thread; [then] runs on it too.
         */
        fun whenStored(then: () -> Unit) = serial.add { onDone ->
            then()
            onDone()
        }
    }
}
