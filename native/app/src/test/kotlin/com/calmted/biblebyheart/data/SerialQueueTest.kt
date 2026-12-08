package com.calmted.biblebyheart.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SerialQueueTest {
    @Test
    fun aPieceStartsOnlyAfterTheEarlierPieceCallsBack() {
        val queue = SerialQueue()
        val done = mutableListOf<() -> Unit>()
        val started = mutableListOf<String>()
        queue.add { onDone -> started += "first"; done += onDone }
        queue.add { onDone -> started += "second"; done += onDone }
        assertEquals(listOf("first"), started)
        done.removeAt(0)()
        assertEquals(listOf("first", "second"), started)
    }

    @Test
    fun piecesRunInTheOrderTheyWereAddedEvenWhenTheyCallBackAtOnce() {
        val queue = SerialQueue()
        val started = mutableListOf<Int>()
        for (i in 1..4) queue.add { onDone -> started += i; onDone() }
        assertEquals(listOf(1, 2, 3, 4), started)
    }
}
