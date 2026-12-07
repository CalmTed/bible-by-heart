package com.calmted.biblebyheart.training

import org.junit.Assert.assertEquals
import org.junit.Test

class TrainingResultsQueueTest {
    @Test
    fun storesOneResultAtATimeInTheOrderTheyCame() {
        val started = mutableListOf<TrainingResults>()
        val waiting = mutableListOf<() -> Unit>()
        val queue = TrainingResults.Queue { result, onStored ->
            started += result
            waiting += onStored
        }
        val first = TrainingResults.Ended(setOf("a"))
        val second = TrainingResults.Ended(setOf("b"))
        val third = TrainingResults.Ended(setOf("c"))
        queue.add(first)
        queue.add(second)
        queue.add(third)
        assertEquals(listOf(first), started)
        waiting.removeAt(0)()
        assertEquals(listOf(first, second), started)
        waiting.removeAt(0)()
        waiting.removeAt(0)()
        assertEquals(listOf(first, second, third), started)
        queue.add(first)
        assertEquals(listOf(first, second, third, first), started)
    }

    @Test
    fun whatWaitsForTheResultsRunsOnlyOnceTheResultsBeforeItAreStored() {
        val waiting = mutableListOf<() -> Unit>()
        val queue = TrainingResults.Queue { _, onStored -> waiting += onStored }
        val ran = mutableListOf<String>()
        queue.add(TrainingResults.Ended(setOf("a")))
        queue.whenStored { ran += "summary" }
        assertEquals(emptyList<String>(), ran)
        waiting.removeAt(0)()
        assertEquals(listOf("summary"), ran)
        queue.whenStored { ran += "at once" }
        assertEquals(listOf("summary", "at once"), ran)
    }
}
