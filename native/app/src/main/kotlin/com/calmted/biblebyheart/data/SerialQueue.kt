package com.calmted.biblebyheart.data

/**
 * Runs work one piece at a time, in the order it was added. Each piece gets the callback to call
 * once it is done, and the next piece starts then. [add] is called on the main thread.
 */
class SerialQueue {
    /** The work waiting its turn, each calling back once it is done. */
    private val waiting = ArrayDeque<(onDone: () -> Unit) -> Unit>()
    private var working = false

    /** Runs [work] once the work added before it is done. */
    fun add(work: (onDone: () -> Unit) -> Unit) {
        waiting.addLast(work)
        if (!working) next()
    }

    private fun next() {
        val work = waiting.removeFirstOrNull()
        working = work != null
        if (work != null) work { next() }
    }
}
