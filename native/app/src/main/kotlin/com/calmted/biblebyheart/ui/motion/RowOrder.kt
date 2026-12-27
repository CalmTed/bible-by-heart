package com.calmted.biblebyheart.ui.motion

/** The order a list stands in while the rows that left it are still on their way out. */
object RowOrder {
    /**
     * [now] with every id of [before] that is not in it kept behind the one it stood behind, so a
     * row leaves from the place it had.
     */
    fun leaving(before: List<String>, now: List<String>): List<String> {
        val order = now.toMutableList()
        before.forEachIndexed { i, id ->
            if (id !in now) order.add(if (i == 0) 0 else order.indexOf(before[i - 1]) + 1, id)
        }
        return order
    }
}
